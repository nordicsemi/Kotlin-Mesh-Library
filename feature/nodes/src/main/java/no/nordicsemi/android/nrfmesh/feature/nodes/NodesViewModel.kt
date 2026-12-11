package no.nordicsemi.android.nrfmesh.feature.nodes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.kotlin.mesh.core.model.Node
import java.io.File
import javax.inject.Inject

@HiltViewModel
internal class NodesViewModel @Inject internal constructor(
    private val repository: CoreDataRepository,
    private val presetStore: NodePresetStore,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(value = NodesScreenUiState())
    val uiState: StateFlow<NodesScreenUiState> = _uiState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NodesScreenUiState()
    )

    init {
        observerNetworkChanges()
    }

    internal fun observerNetworkChanges() {
        repository.networkEvents
            .mapNotNull { repository.meshNetwork }
            .onEach { network ->
                _uiState.update { NodesScreenUiState(
                    // The local node is pinned to the top of the list.
                    nodes = network.nodes.sortedByDescending { it.isLocalProvisioner }
                ) }
            }
            .launchIn(scope = viewModelScope)
    }

    /**
     * Saves the current configuration of each of the [nodes] as a preset. A single node is saved
     * with the given [name], while several nodes are saved with their own names.
     *
     * @return the names the presets were saved with.
     */
    internal fun onSavePresets(nodes: List<Node>, name: String): List<String> = nodes.map { node ->
        presetStore.save(
            node = node,
            name = name.trim().takeIf { nodes.size == 1 }.orEmpty().ifBlank { node.name }
        ).name
    }

    /**
     * Writes the configuration of each of the [nodes] to a file that can be shared. The files do
     * not hold the device keys.
     */
    internal fun onShare(nodes: List<Node>): List<File> {
        val directory = File(context.cacheDir, "shared").apply {
            deleteRecursively()
            mkdirs()
        }
        return nodes.mapIndexed { index, node ->
            val name = node.name.map { if (it.isLetterOrDigit() || it in " -_()") it else '_' }
                .joinToString("").trim().ifBlank { "Node" }
            // The index keeps the files of the nodes with the same name apart.
            File(directory, "$name ${index + 1}.json").apply { writeText(presetStore.export(node)) }
        }
    }

    /** Removes the [nodes] from the network. */
    internal fun onRemove(nodes: List<Node>) {
        val network = repository.meshNetwork ?: return
        nodes.forEach { network.remove(node = it) }
        repository.save()
    }
}

internal data class NodesScreenUiState(val nodes: List<Node> = listOf())
