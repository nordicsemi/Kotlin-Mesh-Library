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
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetImport
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresetsViewModelTest {

    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val user = File(directory, "user")
    private val store = NodePresetStore(storage = DirectoryPresetStorage(user))

    /** The presets of the app, which are also used as the nodes of the saved presets. */
    private val light get() = store.defaultPresets().first { it.name == "Mesh Light" }
    private val control get() = store.defaultPresets().first { it.name == "Mesh Control" }

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        user.mkdirs()
        store.save(node = light.node, name = "Fixture")
        store.save(node = control.node, name = "Control")
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        directory.deleteRecursively()
    }

    private fun viewModel() = PresetsViewModel(
        presetStore = store,
        network = { null },
        exportDirectory = File(directory, "shared")
    )

    /** The presets are read on another thread, so wait until the list has the expected size. */
    private fun PresetsViewModel.waitForPresets(count: Int): List<NodePreset> = runBlocking {
        withTimeout(5_000) { presets.first { it.size == count } }
    }

    @Test
    fun savedAndDefaultPresetsAreListedApart() {
        val viewModel = viewModel()
        assertEquals(setOf("Fixture", "Control"), viewModel.waitForPresets(2).map { it.id }.toSet())
        assertEquals(2, runBlocking { withTimeout(5_000) { viewModel.defaults.first { it.isNotEmpty() } } }.size)
        assertTrue(viewModel.defaults.value.all { it.isDefault })
        assertTrue(viewModel.presets.value.none { it.isDefault })
    }

    @Test
    fun deletedPresetIsRemovedFromTheListAndFromTheStorage() {
        val viewModel = viewModel()
        val fixture = viewModel.waitForPresets(2).first { it.id == "Fixture" }
        viewModel.delete(fixture)
        assertEquals(listOf("Control"), viewModel.waitForPresets(1).map { it.id })
        assertFalse(File(user, "Fixture.json").exists())
        assertTrue(File(user, "Control.json").exists())
    }

    @Test
    fun deletingASavedPresetDoesNotTouchThePresetsOfTheApp() {
        val viewModel = viewModel()
        viewModel.waitForPresets(2).forEach { viewModel.delete(it) }
        viewModel.waitForPresets(0)
        assertEquals(2, viewModel.defaults.value.size)
    }

    @Test
    fun refreshPicksUpPresetsSavedAfterwards() {
        val viewModel = viewModel()
        viewModel.waitForPresets(2)
        store.save(node = light.node, name = "Another")
        viewModel.refresh()
        assertTrue(viewModel.waitForPresets(3).any { it.id == "Another" })
    }

    @Test
    fun exportWritesOneFilePerPreset() {
        val viewModel = viewModel()
        val presets = viewModel.waitForPresets(count = 2)
        val files = viewModel.export(presets)
        assertEquals(presets.size, files.size)
        assertEquals(files.size, files.map { it.name }.toSet().size)
        files.forEach { assertTrue(it.extension == "json" && it.readText().isNotBlank()) }
    }

    @Test
    fun exportedPresetsCanBeImportedBack() {
        val viewModel = viewModel()
        val presets = viewModel.waitForPresets(count = 2)
        val imported = viewModel.export(presets).map { viewModel.parse(it.readText()) }
        assertTrue(imported.all { it is PresetImport.Valid })
        assertEquals(
            presets.map { it.modelCount }.sorted(),
            imported.filterIsInstance<PresetImport.Valid>().map { it.preset.modelCount }.sorted()
        )
    }

    @Test
    fun importedPresetsAreListedAndNeverReplaceTheExistingOnes() {
        val viewModel = viewModel()
        val fixture = viewModel.waitForPresets(count = 2).first { it.id == "Fixture" }
        val valid = viewModel.parse(viewModel.export(listOf(fixture)).single().readText())
        viewModel.import(listOf(valid as PresetImport.Valid, valid))
        val presets = viewModel.waitForPresets(count = 4)
        assertEquals(4, presets.map { it.id }.toSet().size)
        assertTrue(File(user, "Fixture.json").exists())
    }

    @Test
    fun aNetworkOrAnEmptyFileIsNotImported() {
        val viewModel = viewModel()
        viewModel.waitForPresets(count = 2)
        assertEquals(PresetImport.Network, viewModel.parse("""{"meshUUID":"A","nodes":[]}"""))
        assertEquals(PresetImport.NotAPreset, viewModel.parse(""))
        viewModel.import(emptyList())
        assertEquals(2, viewModel.presets.value.size)
    }
}
