package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class QuickConfigurationPresetsTest {

    private val network: MeshNetwork = runBlocking {
        MeshNetworkManager(
            storage = NoStorage,
            secureProperties = NoSecureProperties,
            ioDispatcher = Dispatchers.Unconfined
        ).import(
            checkNotNull(javaClass.classLoader?.getResourceAsStream("cdb_json.json")).readBytes()
        )
    }
    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val store = NodePresetStore(directory = directory)

    @kotlin.test.AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    private fun state() = QuickConfigurationUiState(nodes = listOf(network.nodes.first()))

    @Test
    fun otherNodesThatHaveBeenReadCanBeUsedAsASource() {
        val target = network.nodes.first()
        val sources = network.presetSourceNodes(target = target.uuid)
        assertTrue(sources.none { it.uuid == target.uuid })
        assertEquals(
            network.nodes.filter { it.uuid != target.uuid && it.isCompositionDataReceived }.map { it.uuid },
            sources.map { it.uuid }
        )
        assertTrue(sources.isNotEmpty())
    }

    @Test
    fun aNodeBecomesAPresetThatIsNotSaved() {
        val node = network.nodes.last()
        val preset = store.presetOf(node)
        assertEquals(node.uuid.toString(), preset.id)
        assertEquals(node.name, preset.name)
        assertEquals(node.elements.size, preset.elementCount)
        assertEquals(node.elements.sumOf { it.models.size }, preset.modelCount)
        assertTrue(store.presets().isEmpty())
    }

    @Test
    fun selectingAPresetEnablesTheNextStepOnlyInThePresetMode() {
        val preset = store.presetOf(network.nodes.last())
        val selected = state().copy(selectedPreset = preset)
        assertFalse(state().copy(mode = QuickConfigurationMode.Preset).hasSelection)
        assertTrue(selected.copy(mode = QuickConfigurationMode.Preset).hasSelection)
        // A preset selected before the mode was changed does not count for the other modes.
        assertFalse(selected.copy(mode = QuickConfigurationMode.Bind).hasSelection)
    }

    @Test
    fun switchingTheSourceOfThePresetsClearsTheSelectedPreset() {
        val selected = state().copy(
            mode = QuickConfigurationMode.Preset,
            selectedPreset = store.presetOf(network.nodes.last())
        )
        val switched = selected.withPresetSource(PresetSource.Nodes)
        assertEquals(PresetSource.Nodes, switched.presetSource)
        assertNull(switched.selectedPreset)
        assertFalse(switched.hasSelection)
    }

    @Test
    fun choosingTheSameSourceAgainKeepsTheSelectedPreset() {
        val selected = state().copy(
            mode = QuickConfigurationMode.Preset,
            selectedPreset = store.presetOf(network.nodes.last())
        )
        assertSame(selected, selected.withPresetSource(PresetSource.Saved))
    }

    @Test
    fun choosingAnotherTypeClearsTheSelectedModels() {
        val model = network.nodes.first().elements.first().models.first()
        val state = state().copy(selectedModels = setOf(model))
        val bound = state.withMode(QuickConfigurationMode.Subscribe)
        assertEquals(QuickConfigurationMode.Subscribe, bound.mode)
        assertTrue(bound.selectedModels.isEmpty())
        assertNotEquals(state.mode, bound.mode)
    }
}
