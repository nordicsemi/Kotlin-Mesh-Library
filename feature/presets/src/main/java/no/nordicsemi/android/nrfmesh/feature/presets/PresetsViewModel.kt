package no.nordicsemi.android.nrfmesh.feature.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import javax.inject.Inject

@HiltViewModel
class PresetsViewModel internal constructor(
    private val presetStore: NodePresetStore,
    private val network: () -> MeshNetwork?,
) : ViewModel() {

    @Inject
    internal constructor(
        presetStore: NodePresetStore,
        repository: CoreDataRepository,
    ) : this(presetStore = presetStore, network = { repository.meshNetwork })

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
}
