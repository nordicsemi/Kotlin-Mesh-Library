package no.nordicsemi.android.nrfmesh.feature.presets

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import no.nordicsemi.android.nrfmesh.core.data.preset.DirectoryPresetStorage
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PresetViewModelTest {

    private val directory = File.createTempFile("preset", "").apply { delete() }
    private val store = NodePresetStore(storage = DirectoryPresetStorage(File(directory, "user")))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        File(directory, "user").mkdirs()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        directory.deleteRecursively()
    }

    private fun preset(id: String): NodePreset? = runBlocking {
        val viewModel = PresetViewModel(id = id, presetStore = store, network = { null })
        withTimeout(5_000) { viewModel.preset.first { it != null } }
    }

    @Test
    fun readsPresetOfTheApp() {
        val default = store.defaultPresets().first()
        assertEquals(default.id, preset(default.id)?.id)
    }

    @Test
    fun readsSavedPreset() {
        val saved = store.save(node = store.defaultPresets().first().node, name = "Mine")
        assertEquals("Mine", preset(saved.id)?.name)
    }

    @Test
    fun missingPresetIsNull() {
        assertNull(store.find(id = "nothing"))
    }
}
