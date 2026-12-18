package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonPrimitive
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigAppKeyAdd
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelAppBind
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelPublicationSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelSubscriptionAdd
import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.GroupRange
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Applies the presets that come with the app to a node that has nothing configured, in a network
 * that has Application Key 1.
 */
class DefaultPresetsPlanTest {

    // The fixture has the key of the presets, which has the index 0.
    private val network: MeshNetwork = testNetwork()
    private val group = 0xC000.toUShort()

    private fun source(name: String) = DefaultPresets.json(name = name, group = GroupAddress(group.toInt()))

    private fun preset(name: String) =
        NodePreset(id = name, node = NodeConfiguration.decode(source(name)))

    /** A node of the network that has the models of the preset, but none of its configuration. */
    private var nodes = 0

    private fun blankNode(name: String): Node {
        val index = ++nodes
        val json = Json.parseToJsonElement(source(name)).jsonObject
        fun JsonObject.cleared() = JsonObject(
            this + ("bind" to JsonArray(emptyList())) + ("subscribe" to JsonArray(emptyList()))
                    - "publish"
        )
        val elements = json["elements"]!!.jsonArray.map { element ->
            JsonObject(
                element.jsonObject + ("models" to JsonArray(
                    element.jsonObject["models"]!!.jsonArray.map { it.jsonObject.cleared() }
                ))
            )
        }
        val blank = JsonObject(
            json + ("elements" to JsonArray(elements)) +
                    ("UUID" to JsonPrimitive("1B2C3D4E-0000-4000-8000-00000000000$index")) +
                    ("unicastAddress" to JsonPrimitive("%04X".format(0x0300 + index * 0x10))) +
                    ("appKeys" to JsonArray(emptyList()))
        )
        return NodeConfiguration.decode(blank.toString()).also { network.add(it) }
    }

    private fun tasks(name: String): Pair<NodePresetPlan, List<ConfigTask>> {
        val plan = preset(name).plan(blankNode(name))
        return plan to plan.tasks.filterIsInstance<ConfigTask>()
    }

    @Test
    fun lightControlPublishesEachClientToTheGroupWithKeyZero() {
        val (plan, tasks) = tasks("Mesh Control")
        assertTrue(plan.warnings.isEmpty(), plan.warnings.toString())
        // The node does not know the key, so it is sent once before it is bound.
        assertEquals(1, tasks.count { it.message is ConfigAppKeyAdd })
        assertEquals(5, tasks.count { it.message is ConfigModelAppBind })
        assertTrue(tasks.map { it.message }.filterIsInstance<ConfigModelAppBind>()
            .all { it.applicationKeyIndex.toInt() == 0 })
        val publications = tasks.map { it.message }.filterIsInstance<ConfigModelPublicationSet>()
        // Every model but the Configuration Server publishes to the group.
        assertEquals(5, publications.size)
        assertTrue(publications.all { it.publish.address.address == group && it.publish.index.toInt() == 0 })
        // The group did not exist in the network, so it was created.
        assertEquals(listOf("C000"), plan.createdGroups.map { it.name })
    }

    @Test
    fun lightFixtureBindsItsModelsAndSubscribesToTheGroup() {
        val (plan, tasks) = tasks("Mesh Light")
        assertTrue(plan.warnings.isEmpty(), plan.warnings.toString())
        val expectedBinds = preset("Mesh Light").node.elements.flatMap { it.models }
            .count { it.bind.isNotEmpty() }
        assertEquals(expectedBinds, tasks.count { it.message is ConfigModelAppBind })
        val subscriptions = tasks.filter { it.message is ConfigModelSubscriptionAdd }
        assertTrue(subscriptions.isNotEmpty())
        assertTrue(subscriptions.all { (it.message as ConfigModelSubscriptionAdd).address == group })
        // The light only listens to the group.
        assertTrue(tasks.none { it.message is ConfigModelPublicationSet })
        // Every model but the Configuration Server is subscribed.
        assertEquals(5, subscriptions.count { it.alreadyApplied == null })
        assertEquals(listOf("C000"), plan.createdGroups.map { it.name })
    }

    @Test
    fun applyingThePresetsTwiceCreatesTheGroupOnlyOnce() {
        val first = preset("Mesh Control").plan(blankNode("Mesh Control"))
        assertEquals(1, first.createdGroups.size)
        assertTrue(first.createGroups(network).isEmpty())
        val second = preset("Mesh Light").plan(blankNode("Mesh Light"))
        assertTrue(second.createdGroups.isEmpty(), second.createdGroups.toString())
    }

    @Test
    fun groupOutsideTheRangeOfTheProvisionerIsUsedAsItIs() {
        val provisioner = checkNotNull(network.localProvisioner)
        network.provisioners.forEach { other ->
            other.allocatedGroupRanges.toList().forEach { other.remove(it) }
        }
        provisioner.allocate(GroupRange(GroupAddress(0xC100), GroupAddress(0xC1FF)))
        val light = preset("Mesh Light").plan(blankNode("Mesh Light"))
        assertEquals(listOf("C000"), light.createdGroups.map { it.name })
        val subscriptions = light.tasks.filterIsInstance<ConfigTask>()
            .map { it.message }.filterIsInstance<ConfigModelSubscriptionAdd>()
        assertEquals(5, subscriptions.size)
        assertTrue(subscriptions.all { it.address == group })
        assertTrue(light.createGroups(network).isEmpty())
        // The control preset publishes to the same group, so it uses the group that was created.
        val control = preset("Mesh Control").plan(blankNode("Mesh Control"))
        assertTrue(control.createdGroups.isEmpty(), control.createdGroups.toString())
        val publications = control.tasks.filterIsInstance<ConfigTask>()
            .map { it.message }.filterIsInstance<ConfigModelPublicationSet>()
        assertEquals(5, publications.size)
        assertTrue(publications.all { it.publish.address.address == group })
    }
}
