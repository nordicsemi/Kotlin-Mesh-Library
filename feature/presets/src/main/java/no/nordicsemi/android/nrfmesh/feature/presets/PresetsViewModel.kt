package no.nordicsemi.android.nrfmesh.feature.presets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetImport
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PresetsViewModel internal constructor(
    private val presetStore: NodePresetStore,
    private val network: () -> MeshNetwork?,
    private val exportDirectory: File,
    private val incomingPresets: IncomingPresets = IncomingPresets(),
) : ViewModel() {

    @Inject
    internal constructor(
        presetStore: NodePresetStore,
        repository: CoreDataRepository,
        @ApplicationContext context: Context,
        incomingPresets: IncomingPresets,
    ) : this(
        presetStore = presetStore,
        network = { repository.meshNetwork },
        exportDirectory = File(context.cacheDir, "shared"),
        incomingPresets = incomingPresets
    )

    private val _presets = MutableStateFlow<List<NodePreset>>(emptyList())

    /** The saved presets, the most recently saved first. */
    val presets: StateFlow<List<NodePreset>> = _presets.asStateFlow()

    private val _defaults = MutableStateFlow<List<NodePreset>>(emptyList())

    /** The presets that come with the app. */
    val defaults: StateFlow<List<NodePreset>> = _defaults.asStateFlow()

    init {
        refresh()
    }

    /** Reads the presets again, as they may have been saved since. */
    fun refresh() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presetStore.defaultPresets(network = network()) to presetStore.presets() }
                .let { (defaults, presets) ->
                    _defaults.value = defaults
                    _presets.value = presets
                }
        }
    }

    /** Deletes the [preset] and reads the presets again. */
    fun delete(preset: NodePreset) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presetStore.delete(preset.id) }
            refresh()
        }
    }

    /**
     * Writes each of the [presets] to a file that can be shared. The files do not hold the device
     * keys.
     */
    fun export(presets: List<NodePreset>): List<File> {
        exportDirectory.deleteRecursively()
        exportDirectory.mkdirs()
        return presets.mapIndexed { index, preset ->
            val name = preset.name.map { if (it.isLetterOrDigit() || it in " -_()") it else '_' }
                .joinToString("").trim().ifBlank { "Preset" }
            // The index keeps the files of the presets with the same name apart.
            File(exportDirectory, "$name ${index + 1}.json")
                .apply { writeText(presetStore.export(preset.node)) }
        }
    }

    /** Tells whether the [text] of a file can be imported as a preset. */
    fun parse(text: String): PresetImport = presetStore.parse(text)

    /** Saves the [presets] that were [parse]d and reads the presets again. */
    fun import(presets: List<PresetImport.Valid>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presets.forEach { presetStore.import(it) } }
            refresh()
        }
    }

    /** The files that other apps opened or shared with this app, waiting to be imported. */
    val incoming = incomingPresets.files

    /** Forgets the incoming files once they have been read. */
    fun onIncomingHandled() = incomingPresets.clear()
}
