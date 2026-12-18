package no.nordicsemi.android.nrfmesh.feature.presets

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The files that other apps opened or shared with this app, waiting to be imported as presets.
 *
 * The activity [offer]s the intent it was started with, the Presets screen shows what is in the
 * files, and clears them once they have been read.
 */
@Singleton
class IncomingPresets @Inject constructor() {
    private val _files = MutableStateFlow<List<Uri>>(emptyList())

    /** The files that have not been read yet. */
    val files: StateFlow<List<Uri>> = _files.asStateFlow()

    /** Takes the files of an opened or shared [intent], if it has any. */
    fun offer(intent: Intent?) {
        intent ?: return
        // The stream is a single file or a list, depending on the action. Reading it as the other
        // makes the Bundle log a ClassCastException, so only the matching one is read.
        val files = incomingFiles(
            action = intent.action,
            data = intent.data,
            stream = if (intent.action == Intent.ACTION_SEND) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            } else null,
            streams = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            } else null,
            clip = intent.clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }
        )
        if (files.isNotEmpty()) _files.value = files
    }

    /** Forgets the files, once they have been read. */
    fun clear() {
        _files.value = emptyList()
    }
}

/**
 * The files of an intent with the given [action]: the [data] of a view, the [stream] of a share,
 * the [streams] of several shared files. Some apps only fill the [clip], so it is used last.
 */
internal fun <T : Any> incomingFiles(
    action: String?,
    data: T?,
    stream: T?,
    streams: List<T>?,
    clip: List<T>? = null,
): List<T> = when (action) {
    Intent.ACTION_VIEW -> listOfNotNull(data)
    Intent.ACTION_SEND -> listOfNotNull(stream).ifEmpty { clip.orEmpty() }
    Intent.ACTION_SEND_MULTIPLE -> streams.orEmpty().ifEmpty { clip.orEmpty() }
    else -> emptyList()
}

/** Tells the app when files are waiting to be imported, so it can open the Presets screen. */
@HiltViewModel
class IncomingPresetsViewModel @Inject constructor(
    incoming: IncomingPresets,
) : ViewModel() {
    val files: StateFlow<List<Uri>> = incoming.files
}
