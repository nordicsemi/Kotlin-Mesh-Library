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
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import javax.inject.Inject

@HiltViewModel
class PresetsViewModel @Inject internal constructor(
    private val presetStore: NodePresetStore,
) : ViewModel() {

    private val _presets = MutableStateFlow<List<NodePreset>>(emptyList())

    /** The saved presets, the most recently saved first. */
    val presets: StateFlow<List<NodePreset>> = _presets.asStateFlow()

    init {
        refresh()
    }

    /** Reads the presets again, as they may have been saved since. */
    fun refresh() {
        viewModelScope.launch {
            _presets.value = withContext(Dispatchers.IO) { presetStore.presets() }
        }
    }

    /** Deletes all the presets. */
    fun clear() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presetStore.clear() }
            refresh()
        }
    }
}
