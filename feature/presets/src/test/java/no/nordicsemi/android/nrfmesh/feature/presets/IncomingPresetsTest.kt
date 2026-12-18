package no.nordicsemi.android.nrfmesh.feature.presets

import android.content.Intent
import kotlin.test.Test
import kotlin.test.assertEquals

class IncomingPresetsTest {

    private fun files(
        action: String?,
        data: String? = null,
        stream: String? = null,
        streams: List<String>? = null,
        clip: List<String>? = null,
    ) = incomingFiles(action = action, data = data, stream = stream, streams = streams, clip = clip)

    @Test
    fun aViewedFileIsTheDataOfTheIntent() =
        assertEquals(listOf("a"), files(Intent.ACTION_VIEW, data = "a", stream = "b"))

    @Test
    fun aSharedFileIsTheStreamOfTheIntent() =
        assertEquals(listOf("b"), files(Intent.ACTION_SEND, data = "a", stream = "b"))

    @Test
    fun severalSharedFilesAreAllTaken() =
        assertEquals(listOf("b", "c"), files(Intent.ACTION_SEND_MULTIPLE, streams = listOf("b", "c")))

    @Test
    fun theClipIsUsedWhenTheAppDidNotFillTheStream() {
        assertEquals(listOf("c"), files(Intent.ACTION_SEND, clip = listOf("c")))
        assertEquals(listOf("c", "d"), files(Intent.ACTION_SEND_MULTIPLE, clip = listOf("c", "d")))
    }

    @Test
    fun otherIntentsHaveNoFiles() {
        assertEquals(emptyList(), files(Intent.ACTION_MAIN, data = "a", stream = "b"))
        assertEquals(emptyList(), files(null, data = "a"))
        assertEquals(emptyList(), files(Intent.ACTION_VIEW))
    }
}
