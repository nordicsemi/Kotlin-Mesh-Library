package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import no.nordicsemi.android.nrfmesh.core.data.configurator.MeshTask
import no.nordicsemi.kotlin.mesh.core.model.Node

/** Where a node is when the same configuration is applied to several nodes. */
internal enum class NodeApplyStatus {
    Waiting, Configuring, Completed, NothingToDo,

    /** Some tasks failed or were skipped, as the node could not be reached. */
    Failed,

    /** The composition data of the node could not be read, so the preset could not be planned. */
    Unreadable
}

/**
 * A node that is being configured together with other nodes and how it is going.
 *
 * @property completedTasks Tasks that have completed while the node is being configured.
 * @property totalTasks     Tasks that are run on the node.
 * @property tasks          The tasks of the node and how each one went.
 */
internal data class NodeApplyState(
    val node: Node,
    val status: NodeApplyStatus = NodeApplyStatus.Waiting,
    val completedTasks: Int = 0,
    val totalTasks: Int = 0,
    val tasks: List<MeshTask> = emptyList(),
) {
    /** Whether the node can be tried again. */
    val canRetry: Boolean
        get() = status == NodeApplyStatus.Failed || status == NodeApplyStatus.Unreadable
}

/** Every node has been tried, whether it succeeded or not. */
internal val List<NodeApplyState>.isFinished: Boolean
    get() = isNotEmpty() && none {
        it.status == NodeApplyStatus.Waiting || it.status == NodeApplyStatus.Configuring
    }
