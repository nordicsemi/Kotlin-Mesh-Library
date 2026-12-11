package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.SecurePropertiesStorage
import no.nordicsemi.kotlin.mesh.core.Storage
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigHeartbeatPublicationSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigHeartbeatSubscriptionSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelAppBind
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelSubscriptionAdd
import no.nordicsemi.kotlin.mesh.core.model.IvIndex
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class NodePresetTest {

    private fun preset(node: Node) = NodePreset(id = "p", node = NodeConfiguration.decode(NodeConfiguration.encode(node)))

    private fun preset(json: JsonObject) = NodePreset(id = "p", node = NodeConfiguration.decode(json.toString()))

    private val network: MeshNetwork = testNetwork()

    /**
     * The node with the most bindings, among those that only bind keys they know and have each
     * model once per element, as a real node does.
     */
    private val configured: Node
        get() = network.nodes
            .filter { node ->
                val known = node.appKeys.map { it.index }
                node.elements.all { e ->
                    e.models.map { it.modelId.id }.distinct().size == e.models.size &&
                            e.models.all { m -> known.containsAll(m.bind) }
                }
            }
            .maxBy { node -> node.elements.sumOf { e -> e.models.count { it.bind.isNotEmpty() } } }

    @Test
    fun presetHoldsNoDeviceKey() {
        val node = configured
        val json = NodeConfiguration.encode(node)
        assertTrue(!json.contains("deviceKey"))
        assertEquals(null, NodeConfiguration.decode(json).deviceKey)
        assertEquals(node.uuid, NodeConfiguration.decode(json).uuid)
    }

    @Test
    fun presetKeepsTheConfigurationOfTheModels() {
        val node = configured
        val saved = preset(node)
        fun List<no.nordicsemi.kotlin.mesh.core.model.Element>.config() =
            map { e -> e.models.map { Triple(it.modelId, it.bind, it.subscribe) } }
        assertEquals(node.elements.config(), saved.node.elements.config())
        assertEquals(node.elements.flatMap { it.models }.map { it.publish },
            saved.node.elements.flatMap { it.models }.map { it.publish })
    }

    @Test
    fun applyingAPresetToItsOwnNodeConfiguresNothingInTheModels() {
        val node = configured
        val plan = preset(node).plan(node)
        val modelTasks = plan.tasks.filterIsInstance<ConfigTask>().filter {
            it.message is ConfigModelAppBind || it.message is ConfigModelSubscriptionAdd
        }
        assertTrue(modelTasks.isEmpty(), "Unexpected tasks: ${modelTasks.map { it.label }}")
        assertTrue(plan.createdGroups.isEmpty())
    }

    @Test
    fun presetIsAppliedToAnotherNodeWithTheSameModels() {
        val target = network.nodes.first { it != configured }
        val plan = preset(configured).plan(target)
        // Warnings only mention what the target does not have, never a missing key.
        assertTrue(plan.warnings.none {
            it.subject == PresetWarningSubject.ApplicationKey ||
                    it.subject == PresetWarningSubject.NetworkKey
        }, plan.warnings.toString())
    }

    @Test
    fun missingGroupIsCreatedWithItsAddressAsName() {
        val address = "C0DE"
        assertTrue(network.groups.none { it.address.address == 0xC0DE.toUShort() })
        val node = configured
        val element = node.elements.indexOfFirst { e -> e.models.any { it.supportsModelSubscription } }
        val model = node.elements[element].models.indexOfFirst { it.supportsModelSubscription }
        val json = Json.parseToJsonElement(NodeConfiguration.encode(node)).jsonObject
        val elements = json["elements"]!!.jsonArray.toMutableList()
        val models = elements[element].jsonObject["models"]!!.jsonArray.toMutableList()
        models[model] = JsonObject(models[model].jsonObject + ("subscribe" to JsonArray(listOf(JsonPrimitive(address)))))
        elements[element] = JsonObject(elements[element].jsonObject + ("models" to JsonArray(models)))
        val plan = preset(JsonObject(json + ("elements" to JsonArray(elements)))).plan(node)
        assertEquals(listOf(address), plan.createdGroups.map { it.name })
        assertTrue(plan.tasks.any { it is ConfigTask && it.message is ConfigModelSubscriptionAdd })
        // Planning changes nothing, the group is added when the plan is applied.
        assertTrue(network.groups.none { it.address.address == 0xC0DE.toUShort() })
        assertTrue(plan.createGroups(network).isEmpty())
        assertTrue(network.groups.any { it.address.address == 0xC0DE.toUShort() })
    }

    @Test
    fun unknownKeyAndMissingElementAreReportedAndSkipped() {
        val node = configured
        val json = Json.parseToJsonElement(NodeConfiguration.encode(node)).jsonObject
        val elements = json["elements"]!!.jsonArray.toMutableList()
        val configuredElement = elements.first { e ->
            e.jsonObject["models"]!!.jsonArray.any { it.jsonObject["bind"] != null }
        }
        repeat(node.elements.size + 1) { elements += configuredElement }
        val appKeys = json["appKeys"]!!.jsonArray + buildJsonObject {
            put("index", 999)
            put("updated", false)
        }
        val edited = JsonObject(json + ("elements" to JsonArray(elements)) + ("appKeys" to JsonArray(appKeys)))
        val plan = preset(edited).plan(node)
        assertEquals(
            setOf(PresetWarningSubject.Element, PresetWarningSubject.ApplicationKey),
            plan.warnings.map { it.subject }.toSet(),
            plan.warnings.toString()
        )
    }

    @Test
    fun heartbeatPublicationAndSubscriptionAreApplied() {
        val node = configured
        val key = node.netKeys.first().index.toInt()
        val json = Json.parseToJsonElement(NodeConfiguration.encode(node)).jsonObject
        val edited = JsonObject(
            json + ("heartbeatPub" to buildJsonObject {
                put("address", "C001")
                put("period", 16)
                put("ttl", 5)
                put("index", key)
                put("features", JsonArray(emptyList()))
            }) + ("heartbeatSub" to buildJsonObject {
                put("source", "0005")
                put("destination", "C002")
            })
        )
        val messages = preset(edited).plan(node).tasks.filterIsInstance<ConfigTask>().map { it.message }
        assertTrue(messages.any { it is ConfigHeartbeatPublicationSet }, messages.toString())
        assertTrue(messages.any { it is ConfigHeartbeatSubscriptionSet }, messages.toString())
    }

    @Test
    fun subscriptionInheritedFromARelatedModelIsNotSent() {
        val target = network.nodes.firstOrNull { node ->
            node.elements.any { e -> e.models.any { it.supportsModelSubscription && it.relatedModels.isNotEmpty() } }
        } ?: error("The fixture has no node with related models that support subscription")
        val element = target.elements.indexOfFirst { e ->
            e.models.any { it.supportsModelSubscription && it.relatedModels.any { r -> r.supportsModelSubscription } }
        }
        val first = target.elements[element].models.first {
            it.supportsModelSubscription && it.relatedModels.any { r -> r.supportsModelSubscription }
        }
        val second = first.relatedModels.first { it.supportsModelSubscription }
        val address = "C0DF"
        val json = Json.parseToJsonElement(NodeConfiguration.encode(target)).jsonObject
        val elements = json["elements"]!!.jsonArray.mapIndexed { i, e ->
            val models = e.jsonObject["models"]!!.jsonArray.map { m ->
                val id = m.jsonObject["modelId"]!!.toString()
                val hit = target.elements[i].models.any {
                    (it === first || it === second) && "\"${it.modelId.id.toHexString(HexFormat.UpperCase).takeLast(4)}\"" == id
                }
                if (hit) JsonObject(m.jsonObject + ("subscribe" to JsonArray(listOf(JsonPrimitive(address))))) else m
            }
            JsonObject(e.jsonObject + ("models" to JsonArray(models)))
        }
        val plan = preset(JsonObject(json + ("elements" to JsonArray(elements)))).plan(target)
        val tasks = plan.tasks.filterIsInstance<ConfigTask>().filter { it.message is ConfigModelSubscriptionAdd }
        assertTrue(tasks.size > 1, tasks.map { it.label }.toString())
        assertTrue(tasks.any { it.alreadyApplied != null }, tasks.map { it.label }.toString())
    }

    // Settings and features

    private fun Node.withSettings(vararg changes: Pair<String, kotlinx.serialization.json.JsonElement?>): JsonObject {
        val json = Json.parseToJsonElement(NodeConfiguration.encode(this)).jsonObject
        val features = (json["features"]?.jsonObject ?: JsonObject(emptyMap())).toMutableMap()
        val result = json.toMutableMap()
        changes.forEach { (key, value) ->
            when {
                key.startsWith("features.") -> features[key.removePrefix("features.")] = value!!
                value == null -> result.remove(key)
                else -> result[key] = value
            }
        }
        result["features"] = JsonObject(features)
        return JsonObject(result)
    }

    private fun relayState(node: Node) = node.features.relay?.state

    private fun nodeWithRelay(state: no.nordicsemi.kotlin.mesh.core.model.FeatureState) =
        network.nodes.first { relayState(it) == state }

    private fun Node.settingTasks(json: JsonObject) = preset(json).plan(this).tasks
        .filterIsInstance<ConfigTask>()

    private fun retransmit(count: Int, interval: Int) = buildJsonObject {
        put("count", count)
        put("interval", interval)
    }

    @Test
    fun relayEnabledWithoutRetransmitIsNeverTurnedOff() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Disabled)
        val tasks = target.settingTasks(
            target.withSettings("features.relay" to JsonPrimitive(1), "relayRetransmit" to null)
        ).filter { it.message is no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigRelaySet }
        assertTrue(tasks.none { it.label == "Disable relay" }, tasks.map { it.label }.toString())
    }

    @Test
    fun relayEnabledInThePresetIsAppliedWithItsRetransmit() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Disabled)
        val tasks = target.settingTasks(
            target.withSettings("features.relay" to JsonPrimitive(1), "relayRetransmit" to retransmit(2, 30))
        )
        assertTrue(tasks.any { it.label == "Enable relay with 2 x 30 ms" }, tasks.map { it.label }.toString())
    }

    @Test
    fun relayDisabledInThePresetIsApplied() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Enabled)
        val tasks = target.settingTasks(target.withSettings("features.relay" to JsonPrimitive(0)))
        assertTrue(tasks.any { it.label == "Disable relay" }, tasks.map { it.label }.toString())
    }

    @Test
    fun relayAlreadyInTheRequestedStateIsNotSent() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Disabled)
        val tasks = target.settingTasks(target.withSettings("features.relay" to JsonPrimitive(0)))
        assertTrue(tasks.none { it.label.contains("relay", ignoreCase = true) }, tasks.map { it.label }.toString())
    }

    @Test
    fun unsupportedFeaturesInThePresetAreIgnored() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Enabled)
        val tasks = target.settingTasks(
            target.withSettings(
                "features.relay" to JsonPrimitive(2),
                "features.proxy" to JsonPrimitive(2),
                "features.friend" to JsonPrimitive(2)
            )
        )
        assertTrue(
            tasks.none { it.label.contains("relay", true) || it.label.contains("proxy", true) || it.label.contains("friend", true) },
            tasks.map { it.label }.toString()
        )
    }

    @Test
    fun featuresTheTargetDoesNotSupportAreIgnored() {
        val target = nodeWithRelay(no.nordicsemi.kotlin.mesh.core.model.FeatureState.Unsupported)
        val tasks = target.settingTasks(
            target.withSettings(
                "features.relay" to JsonPrimitive(1),
                "relayRetransmit" to retransmit(2, 30),
                "features.proxy" to JsonPrimitive(1),
                "features.friend" to JsonPrimitive(1)
            )
        )
        assertTrue(
            tasks.none { it.label.contains("relay", true) || it.label.contains("proxy", true) || it.label.contains("friend", true) },
            tasks.map { it.label }.toString()
        )
    }

    @Test
    fun networkTransmitIsAppliedOnlyWhenItDiffers() {
        val target = network.nodes.first { it.networkTransmit != null }
        val same = target.settingTasks(target.withSettings())
        assertTrue(same.none { it.label.startsWith("Set network transmit") }, same.map { it.label }.toString())
        val other = target.settingTasks(target.withSettings("networkTransmit" to retransmit(7, 320)))
        assertTrue(other.any { it.label == "Set network transmit to 7 x 320 ms" }, other.map { it.label }.toString())
        val missing = target.settingTasks(target.withSettings("networkTransmit" to null))
        assertTrue(missing.none { it.label.startsWith("Set network transmit") })
    }

    @Test
    fun missingSettingsAreNotQueued() {
        val target = configured
        val tasks = target.settingTasks(
            target.withSettings(
                "defaultTTL" to null, "secureNetworkBeacon" to null, "networkTransmit" to null,
                "relayRetransmit" to null, "heartbeatPub" to null, "heartbeatSub" to null
            )
        )
        assertTrue(
            tasks.none { it.label.startsWith("Set default TTL") || it.label.contains("Beacon") ||
                    it.label.startsWith("Set network transmit") || it.label.contains("heartbeat", true) },
            tasks.map { it.label }.toString()
        )
    }

    @Test
    fun disabledHeartbeatPublicationIsNotQueued() {
        val target = configured
        val key = target.netKeys.first().index.toInt()
        val edited = target.withSettings(
            "heartbeatPub" to buildJsonObject {
                put("address", "0000")
                put("period", 0)
                put("ttl", 5)
                put("index", key)
                put("features", JsonArray(emptyList()))
            }
        )
        assertTrue(target.settingTasks(edited).none { it is ConfigTask && it.message is ConfigHeartbeatPublicationSet })
    }

    @Test
    fun presetCountsItsElementsAndModels() {
        val node = configured
        val saved = preset(node)
        assertEquals(node.elements.size, saved.elementCount)
        assertEquals(node.elements.sumOf { it.models.size }, saved.modelCount)
    }
}
