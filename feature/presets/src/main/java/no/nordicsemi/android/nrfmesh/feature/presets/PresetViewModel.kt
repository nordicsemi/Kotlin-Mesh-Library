package no.nordicsemi.android.nrfmesh.feature.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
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

/** Reads the preset with the given [id], which is either one the user saved or one of the app. */
@dagger.hilt.android.lifecycle.HiltViewModel(assistedFactory = PresetViewModel.Factory::class)
class PresetViewModel internal constructor(
    private val id: String,
    private val presetStore: NodePresetStore,
    private val network: () -> MeshNetwork?,
) : ViewModel() {

    @AssistedInject
    internal constructor(
        @Assisted id: String,
        presetStore: NodePresetStore,
        repository: CoreDataRepository,
    ) : this(id = id, presetStore = presetStore, network = { repository.meshNetwork })

    private val _preset = MutableStateFlow<NodePreset?>(null)

    /** The preset, or null while it is read or if it does not exist anymore. */
    val preset: StateFlow<NodePreset?> = _preset.asStateFlow()

    init {
        viewModelScope.launch {
            _preset.value = withContext(Dispatchers.IO) { presetStore.find(id = id, network = network()) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(id: String): PresetViewModel
    }
}
