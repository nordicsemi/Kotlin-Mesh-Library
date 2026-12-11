package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.GroupRange
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How the groups of a preset are placed for the group range of the local provisioner. */
class PresetGroupsTest {

    private val network: MeshNetwork = testNetwork()
    private val preset = NodePreset(
        id = "Mesh Light",
        node = NodeConfiguration.decode(DefaultPresets.json(name = DefaultPresets.LIGHT, group = GroupAddress(0xC000)))
    )
    private val group = GroupAddress(0xC000)

    /** Replaces the group ranges of the local provisioner with the given one, or none. */
    private fun allocate(range: GroupRange?) {
        val provisioner = checkNotNull(network.localProvisioner)
        network.provisioners.forEach { other ->
            other.allocatedGroupRanges.toList().forEach { other.remove(it) }
        }
        range?.let { provisioner.allocate(it) }
    }

    private fun range(low: Int, high: Int) = GroupRange(GroupAddress(low), GroupAddress(high))

    @Test
    fun groupInsideTheRangeIsCreatedWithTheAddressOfThePreset() {
        allocate(range(0xC000, 0xC0FF))
        val groups = preset.groups(network)
        val placed = groups.groups.single()
        assertEquals(PresetGroupAction.Create, placed.action)
        assertEquals(group, placed.address)
        assertFalse(placed.outsideRange)
        assertNull(groups.suggestedRange)
    }

    @Test
    fun groupOutsideTheRangeIsCreatedWithTheAddressOfThePresetAndFlagged() {
        allocate(range(0xC100, 0xC1FF))
        val groups = preset.groups(network)
        val placed = groups.groups.single()
        assertEquals(PresetGroupAction.Create, placed.action)
        assertEquals(group, placed.address)
        assertTrue(placed.outsideRange)
        assertTrue(groups.hasRange)
        assertNull(groups.suggestedRange)
    }

    @Test
    fun existingGroupIsUsedAsItIs() {
        allocate(range(0xC100, 0xC1FF))
        network.add(Group(_name = "Existing", address = group))
        val groups = preset.groups(network)
        assertEquals(PresetGroupAction.Existing, groups.groups.single().action)
        assertFalse(groups.groups.single().outsideRange)
        assertNull(groups.suggestedRange)
    }

    @Test
    fun noRangeCreatesTheGroupAndSuggestsOne() {
        allocate(null)
        val groups = preset.groups(network)
        assertFalse(groups.hasRange)
        assertEquals(PresetGroupAction.Create, groups.groups.single().action)
        val suggested = assertNotNull(groups.suggestedRange)
        assertEquals(SUGGESTED_GROUP_RANGE_SIZE, suggested.high.toInt() - suggested.low.toInt() + 1)
    }

    @Test
    fun noRangeSuggestsNothingWhenTheGroupExists() {
        allocate(null)
        network.add(Group(_name = "Existing", address = group))
        assertNull(preset.groups(network).suggestedRange)
    }

    @Test
    fun planningDoesNotChangeTheNetworkAndCreatesTheGroupAtTheAddressOfThePreset() {
        allocate(range(0xC100, 0xC1FF))
        val node = network.nodes.first()
        val plan = preset.plan(node)
        assertTrue(network.groups.none { it.address == group })
        assertEquals(listOf("C000"), plan.createdGroups.map { it.name })
        assertTrue(plan.createGroups(network).isEmpty())
        assertTrue(network.groups.any { it.address == group })
    }
}
