package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.SecurePropertiesStorage
import no.nordicsemi.kotlin.mesh.core.Storage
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
}
