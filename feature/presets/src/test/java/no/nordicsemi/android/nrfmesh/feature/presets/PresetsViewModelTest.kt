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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresetsViewModelTest {

    /** The presets of the app are used as the files of the saved presets as well. */
    private val assets = File("../../core/data/src/main/assets/presets")
    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val user = File(directory, "user")
    private val store = NodePresetStore(
        storage = DirectoryPresetStorage(user),
        defaults = DirectoryPresetStorage(assets)
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        user.mkdirs()
        File(assets, "Mesh Light Fixture.json").copyTo(File(user, "Fixture.json"))
        File(assets, "Mesh Light Control.json").copyTo(File(user, "Control.json"))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        directory.deleteRecursively()
    }

    private fun viewModel() = PresetsViewModel(presetStore = store)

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
        assertTrue(File(assets, "Mesh Light Fixture.json").exists())
        assertTrue(File(assets, "Mesh Light Control.json").exists())
    }

    @Test
    fun refreshPicksUpPresetsSavedAfterwards() {
        val viewModel = viewModel()
        viewModel.waitForPresets(2)
        File(assets, "Mesh Light Fixture.json").copyTo(File(user, "Another.json"))
        viewModel.refresh()
        assertTrue(viewModel.waitForPresets(3).any { it.id == "Another" })
    }
}
