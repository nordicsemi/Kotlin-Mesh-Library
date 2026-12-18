package no.nordicsemi.android.nrfmesh.core.data.configurator

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import no.nordicsemi.android.nrfmesh.core.data.preset.testManager
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigBeaconSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotEquals

class MessengerAlreadyAppliedTest {

    private val manager = testManager()
    private val node = checkNotNull(manager.network).nodes.first()

    private fun task(note: String?) = ConfigTask(
        icon = Icons.Outlined.Settings,
        label = "Task",
        message = ConfigBeaconSet(enable = true),
        target = node,
        alreadyApplied = note
    )

    private fun statuses(messenger: Messenger) = runBlocking { messenger.meshTaskFlow.first() }
        .map { it.status }

    @Test
    fun tasksTheNodeAlreadyHasAreNotSentAndShowTheirNote() = runBlocking {
        val messenger = Messenger(meshNetworkManager = manager)
        messenger.enqueueTask(task(note = "Already subscribed through Light Lightness Server"))
        messenger.enqueueTask(task(note = "Already subscribed through Generic OnOff Server"))
        // There is no bearer, so sending anything would fail instead of completing the tasks.
        messenger.execute()
        assertEquals(
            listOf(
                TaskStatus.AlreadyApplied("Already subscribed through Light Lightness Server"),
                TaskStatus.AlreadyApplied("Already subscribed through Generic OnOff Server")
            ),
            statuses(messenger)
        )
        assertNull(messenger.failure.value)
    }

    @Test
    fun tasksTheNodeAlreadyHasStayAppliedWhenRetried() = runBlocking {
        val messenger = Messenger(meshNetworkManager = manager)
        messenger.enqueueTask(task(note = "Already subscribed through Light Lightness Server"))
        messenger.execute()
        messenger.retry()
        assertEquals(
            listOf(TaskStatus.AlreadyApplied("Already subscribed through Light Lightness Server")),
            statuses(messenger)
        )
        assertNull(messenger.failure.value)
    }

    @Test
    fun alreadyAppliedStatusShowsTheNoteInsteadOfASkip() {
        val status = TaskStatus.AlreadyApplied("Already subscribed through Generic OnOff Server")
        assertEquals("Already subscribed through Generic OnOff Server", status.description())
        assertNotEquals<TaskStatus>(TaskStatus.Skipped, status)
        assertNotEquals<TaskStatus>(TaskStatus.Completed, status)
    }
}
