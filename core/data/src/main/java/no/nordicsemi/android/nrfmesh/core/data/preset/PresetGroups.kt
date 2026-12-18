package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.GroupRange
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Provisioner

/** What happens to a group address of a preset when the preset is applied. */
enum class PresetGroupAction {
    /** The network already has the group, so it is used as it is. */
    Existing,

    /** The group is created with the address of the preset. */
    Create,
}

/**
 * A group address of a preset and what happens to it.
 *
 * @property address        Address used by the preset, which is the address of the group.
 * @property action         What happens to the group.
 * @property outsideRange   True if the group does not exist and its address is not in the group range
 *                          of the provisioner. The network accepts such a group, but the address may
 *                          be given to another provisioner.
 */
data class PresetGroup(
    val address: GroupAddress,
    val action: PresetGroupAction,
    val outsideRange: Boolean,
)

/**
 * The groups a preset uses and how they are placed in the network when the preset is applied.
 *
 * @property groups          Groups of the preset, in the order they are used.
 * @property provisioner     Provisioner whose group range is checked, which is the local one.
 * @property hasRange        True if the provisioner has a group range allocated.
 * @property suggestedRange  Range that can be allocated to the provisioner, if there is none and
 *                           the preset needs to create groups.
 */
data class PresetGroups(
    val groups: List<PresetGroup>,
    val provisioner: Provisioner?,
    val hasRange: Boolean,
    val suggestedRange: GroupRange?,
)

/** Number of addresses of the range that is suggested to the provisioner. */
const val SUGGESTED_GROUP_RANGE_SIZE = 256

/**
 * Tells how the groups of this preset are placed in the [network].
 *
 * A group that exists is used as it is. A group that doesn't is created with the address of the
 * preset, also when the address is not in the group range of the provisioner, as the network does not
 * require it. Nothing is changed in the network.
 */
fun NodePreset.groups(network: MeshNetwork): PresetGroups {
    val provisioner = network.localProvisioner
    val ranges = provisioner?.allocatedGroupRanges.orEmpty()
    val groups = node.elements.flatMap { it.models }
        .flatMap { model ->
            model.subscribe + listOfNotNull(model.publish?.takeUnless { it.isCanceled }?.address)
        }
        .filterIsInstance<GroupAddress>()
        .distinct()
        .map { address ->
            val exists = network.group(address.address) != null
            PresetGroup(
                address = address,
                action = if (exists) PresetGroupAction.Existing else PresetGroupAction.Create,
                outsideRange = !exists && ranges.none { it.contains(address.address) }
            )
        }
    return PresetGroups(
        groups = groups,
        provisioner = provisioner,
        hasRange = ranges.isNotEmpty(),
        // A range is suggested when there is none and groups are created.
        suggestedRange = network.takeIf { ranges.isEmpty() && groups.any { it.action == PresetGroupAction.Create } }
            ?.nextAvailableGroupAddressRange(rangeSize = SUGGESTED_GROUP_RANGE_SIZE)
    )
}
