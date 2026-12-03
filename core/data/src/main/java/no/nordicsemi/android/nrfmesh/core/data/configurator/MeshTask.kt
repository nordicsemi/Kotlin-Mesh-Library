package no.nordicsemi.android.nrfmesh.core.data.configurator

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import no.nordicsemi.android.nrfmesh.core.ui.errorColor
import no.nordicsemi.android.nrfmesh.core.ui.successColor
import no.nordicsemi.android.nrfmesh.core.ui.warningColor
import no.nordicsemi.kotlin.mesh.core.messages.AcknowledgedConfigMessage
import no.nordicsemi.kotlin.mesh.core.messages.ApplicationMessage
import no.nordicsemi.kotlin.mesh.core.messages.MeshMessage
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node

/**
 * Represents a mesh messaging task.
 */
sealed class MeshTask(
    open val icon: ImageVector,
    open val label: String,
    open val applicationKey: ApplicationKey? = null,
    open val message: MeshMessage,
    open val status: TaskStatus = TaskStatus.Idle,
)

/**
 * Represents a config message task.
 */
data class ConfigTask(
    override val icon: ImageVector,
    override val label: String,
    override val message: AcknowledgedConfigMessage,
    override val status: TaskStatus = TaskStatus.Idle,
    val target : Node,
    /**
     * Set when the node already has what the message sets, for example a subscription it inherits
     * from a related model. The message is not sent and the task is shown with this note.
     */
    val alreadyApplied: String? = null,
) : MeshTask(
    icon = icon,
    label = label,
    message = message,
    status = status,
)

/**
 * Represents an application message task.
 */
data class AppTask(
    override val icon: ImageVector,
    override val label: String,
    override val message: ApplicationMessage,
    override val applicationKey: ApplicationKey,
    override val status: TaskStatus = TaskStatus.Idle,
    val model: Model,
) : MeshTask(
    icon = icon,
    label = label,
    applicationKey = applicationKey,
    message = message,
    status = status
)

/**
 * Represents a task status.
 */
sealed class TaskStatus {

    /** Description of the status to be displayed to the user. */
    abstract fun description(): String

    /** Color of the status to be displayed to the user. */
    @Composable
    abstract fun color(): Color

    /**
     * The task is idle.
     */
    object Idle : TaskStatus() {
        override fun description() = "Waiting..."
        @Composable
        override fun color() = Color.Gray
    }

    /**
     * The task is in progress.
     */
    object InProgress : TaskStatus() {
        override fun description() = "In progress"
        @Composable
        override fun color() = MaterialTheme.colorScheme.primary
    }

    /**
     * The task has been skipped.
     */
    object Skipped : TaskStatus() {
        override fun description() = "Skipped"
        @Composable
        override fun color() = warningColor
    }

    /**
     * The node already has what the task sets, so nothing was sent.
     */
    data class AlreadyApplied(val note: String) : TaskStatus() {
        override fun description() = note
        @Composable
        override fun color() = successColor
    }

    /**
     * The task has been completed.
     */
    object Completed : TaskStatus() {
        override fun description() = "Success"
        @Composable
        override fun color() = successColor
    }

    /**
     * The task has failed.
     */
    data class Error(val error: String) : TaskStatus() {
        override fun description() = error
        @Composable
        override fun color() = errorColor
    }
}
