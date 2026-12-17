package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.configurator.Messenger
import no.nordicsemi.android.nrfmesh.core.data.configurator.compositionDataTask
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetPlan
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetWarning
import no.nordicsemi.android.nrfmesh.core.data.preset.createApplicationKeys
import no.nordicsemi.android.nrfmesh.core.data.preset.createGroups
import no.nordicsemi.android.nrfmesh.core.data.preset.plan
import no.nordicsemi.kotlin.mesh.core.model.Node

/**
 * What was prepared in the network before the tasks of a preset were run.
 *
 * @property plan                The plan of the preset for the node.
 * @property createdKeys         Application Keys that the network did not have and were created.
 * @property createdGroups       Whether groups were created in the network.
 * @property groupFailures       Groups that could not be created.
 */
internal data class PresetApplication(
    val plan: NodePresetPlan,
    val createdKeys: Boolean,
    val createdGroups: Boolean,
    val groupFailures: List<PresetWarning>,
)

/**
 * Applies a [NodePreset] to a node using the given [messenger]. It is shared by the Quick
 * Configuration of a single node and by applying a preset to several nodes.
 */
internal class PresetApplier(
    private val repository: CoreDataRepository,
    private val messenger: Messenger,
) {

    /**
     * Applies the [preset] to the [node].
     *
     * A node whose composition data is unknown has no elements, so it is read first and the preset
     * is planned once the node has them. Returns `null` if the node could not be read, otherwise the
     * [PresetApplication] after the tasks have been executed. [onPlanned] is invoked once the plan
     * is known and before the tasks run.
     */
    suspend fun apply(
        node: Node,
        preset: NodePreset,
        onPlanned: (PresetApplication) -> Unit = {},
    ): PresetApplication? {
        messenger.clear()
        if (!node.isCompositionDataReceived) {
            messenger.enqueueTask(compositionDataTask(node = node))
            messenger.execute()
            // The node could not be read, so the preset cannot be planned.
            if (!node.isCompositionDataReceived) return null
            messenger.clear()
        }
        val network = node.network
        // The keys of the preset that the network does not have are created, like the groups.
        val createdKeys = network?.let { preset.createApplicationKeys(network = it) }.orEmpty()
        if (createdKeys.isNotEmpty()) repository.save()
        val plan = preset.plan(node = node)
        // The groups that the preset needs are created in the network before the tasks run.
        val failures = network?.let { plan.createGroups(network = it) }.orEmpty()
        if (plan.createdGroups.isNotEmpty()) repository.save()
        plan.tasks.forEach(messenger::enqueueTask)
        val application = PresetApplication(
            plan = plan,
            createdKeys = createdKeys.isNotEmpty(),
            createdGroups = plan.createdGroups.isNotEmpty(),
            groupFailures = failures
        )
        onPlanned(application)
        messenger.execute()
        return application
    }
}
