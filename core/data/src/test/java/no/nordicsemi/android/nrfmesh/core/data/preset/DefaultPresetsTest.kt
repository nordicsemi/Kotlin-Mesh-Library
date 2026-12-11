package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.GroupRange
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The presets that come with the app use the group range of the provisioner. */
class DefaultPresetsTest {

    private val network: MeshNetwork = testNetwork()
    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val store = NodePresetStore(storage = DirectoryPresetStorage(File(directory, "presets")))

    private fun allocate(range: GroupRange?) {
        network.provisioners.forEach { other ->
            other.allocatedGroupRanges.toList().forEach { other.remove(it) }
        }
        range?.let { checkNotNull(network.localProvisioner).allocate(it) }
    }

    private fun groupsOf(name: String) = store.defaultPresets(network).first { it.name == name }.groups(network)

    @Test
    fun presetsUseTheFirstAddressOfTheGroupRangeOfTheProvisioner() {
        allocate(GroupRange(GroupAddress(0xC200), GroupAddress(0xC2FF)))
        listOf("Mesh Light", "Mesh Control").forEach { name ->
            val groups = groupsOf(name)
            assertEquals(GroupAddress(0xC200), groups.groups.single().address, name)
            assertEquals(PresetGroupAction.Create, groups.groups.single().action, name)
            assertTrue(!groups.groups.single().outsideRange, name)
            assertNull(groups.suggestedRange, name)
        }
    }

    @Test
    fun presetsUseTheFirstGroupAddressWhenTheProvisionerHasNoRange() {
        allocate(null)
        val groups = groupsOf("Mesh Light")
        assertEquals(GroupAddress(0xC000), groups.groups.single().address)
        assertTrue(groups.suggestedRange != null)
    }

    @Test
    fun presetsAreMarkedAsDefaultAndHaveStableIds() {
        val presets = store.defaultPresets(network)
        assertEquals(listOf("default:Mesh Control", "default:Mesh Light"), presets.map { it.id })
        assertTrue(presets.all { it.isDefault })
    }

    @Test
    fun lightAndControlShareTheGroup() {
        allocate(GroupRange(GroupAddress(0xC300), GroupAddress(0xC3FF)))
        val light = store.defaultPresets(network).first { it.name == "Mesh Light" }.node.elements
            .flatMap { it.models }.flatMap { it.subscribe }.map { it.address }.toSet()
        val control = store.defaultPresets(network).first { it.name == "Mesh Control" }.node.elements
            .flatMap { it.models }.mapNotNull { it.publish?.address?.address }.toSet()
        assertEquals(setOf(0xC300.toUShort()), control)
        assertTrue(0xC300.toUShort() in light)
    }
}
