package no.nordicsemi.android.nrfmesh.network

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import no.nordicsemi.android.nrfmesh.core.common.Failed
import no.nordicsemi.android.nrfmesh.core.common.MessageState
import no.nordicsemi.android.nrfmesh.core.common.NotStarted
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.android.nrfmesh.core.data.storage.MeshSecurePropertiesStorage
import no.nordicsemi.android.nrfmesh.network.util.ImportState
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigAppKeyAdd
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelAppBind
import no.nordicsemi.kotlin.mesh.core.messages.health.HealthAttentionSetUnacknowledged
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.SigModelId
import javax.inject.Inject
import kotlin.uuid.Uuid

@HiltViewModel
class NetworkViewModel @Inject constructor(
    private val repository: CoreDataRepository,
    private val storage: MeshSecurePropertiesStorage,
    private val presetStore: NodePresetStore,
) : ViewModel() {
    private lateinit var meshNetwork: MeshNetwork
    private var provisionerPromptedFor: Uuid? = null
    internal val uiState: StateFlow<NetworkScreenUiState>
        field = MutableStateFlow(value = NetworkScreenUiState())

    init {
        observeNetworkChanges()
        loadNetwork()
    }

    override fun onCleared() {
        super.onCleared()
        repository.disconnect()
    }

    // Observes the mesh network for any changes i.e. network reset etc.
    private fun observeNetworkChanges() {
        repository.networkEvents
            .mapNotNull {
                if (repository.meshNetwork == null) {
                    uiState.update { state ->
                        state.copy(networkState = MeshNetworkState.NoNetwork)
                    }
                }
                repository.meshNetwork
            }
            .onEach {
                meshNetwork = it
                uiState.update { state ->
                    state.copy(
                        networkState = MeshNetworkState.Success(network = it),
                        id = state.id + 1
                    )
                }
                promptProvisionerSelection(meshNetwork = it)
            }.launchIn(scope = viewModelScope)
    }

    internal fun loadNetwork() {
        viewModelScope.launch {
            // Check if a network can be loaded and if not update the state
            if (!repository.load()) {
                uiState.update { state ->
                    state.copy(networkState = MeshNetworkState.NoNetwork)
                }
            } else {
                repository.onBluetoothEnabled()
            }
        }
    }

    /**
     * Imports a network from a given Uri.
     *
     * @param uri                  URI of the file.
     * @param contentResolver      Content resolver.
     */
    internal fun importNetwork(uri: Uri, contentResolver: ContentResolver) {
        // An imported network must prompt for the provisioner, even if it has the same UUID.
        provisionerPromptedFor = null
        viewModelScope.launch {
            runCatching {
                uiState.update { it.copy(importState = ImportState.Importing) }
                repository.importNetwork(uri = uri, contentResolver = contentResolver)
                uiState.update { it.copy(importState = ImportState.Completed()) }
            }.onFailure {
                uiState.update { state ->
                    state.copy(importState = ImportState.Completed(error = Error(it)))
                }
            }
        }
    }

    private suspend fun promptProvisionerSelection(meshNetwork: MeshNetwork) {
        if (!meshNetwork.restoreLocalProvisioner(storage = storage)) {
            meshNetwork
                .takeIf { it.provisioners.size > 1 }
                // The selection is requested once per network, not on every network update.
                ?.let {
                    if (provisionerPromptedFor != it.uuid) {
                        provisionerPromptedFor = it.uuid
                        uiState.update { it.copy(shouldSelectProvisioner = true) }
                    }
                }
                ?: run {
                    storage.storeLocalProvisioner(
                        uuid = meshNetwork.uuid,
                        localProvisionerUuid = meshNetwork.provisioners.first().uuid
                    )
                }
        }
    }

    /**
     * Invoked once the provisioner selection has been shown, so it is not shown again.
     */
    internal fun onProvisionerSelectionPrompted() {
        uiState.update { it.copy(shouldSelectProvisioner = false) }
    }

    internal fun resetNetwork() {
        viewModelScope.launch { repository.resetNetwork() }
    }

    internal fun resetMeshNetworkUiState() {
        uiState.update {
            it.copy(networkState = MeshNetworkState.Loading)
        }
    }

    internal fun resetMessageState() {
        uiState.update { it.copy(messageState = NotStarted) }
    }

    internal fun onImportErrorAcknowledged() {
        uiState.update { it.copy(importState = ImportState.Unknown) }
    }

    /** Saves the configuration of the [node] as a preset and returns the name it was saved with. */
    internal fun savePreset(node: Node, name: String): String =
        presetStore.save(node = node, name = name.trim().ifBlank { node.name }).name

    /**
     * This method sends a [HealthAttentionSetUnacknowledged] message to the health server model
     * of the given node to start the attention timer for 3 seconds.
     *
     * If the model is not bound to any App Key, a first found on that node will be bound to it.
     *
     * If the node does not have any App Keys, a key with Key Index 4095 will be created
     * (if such does not exist) and bound to the node.
     *
     * This new key ensures that no unintended key will be sent to this device just to make it blink.
     *
     * @param node The target node.
     */
    internal fun startAttentionTimer(node: Node) {
        node.primaryElement
            .model(SigModelId(Model.HEALTH_SERVER_MODEL_ID))
            ?.let { healthServerModel ->
                viewModelScope.launch {
                    try {
                        // Is there any App Key bound to the Health Server model?
                        if (healthServerModel.boundApplicationKeys.isEmpty()) {
                            // Does the node know any App Key?
                            var firstAppKey = node.applicationKeys.firstOrNull()
                            if (firstAppKey == null) {
                                // Usually, the keys are numbered from 0, so it's unlikely that 4095 exists.
                                val keyIndex = 4095.toUShort()
                                // Is there already a key with index 4095?
                                firstAppKey = meshNetwork
                                    .applicationKeys
                                    .firstOrNull { it.index == keyIndex }
                                if (firstAppKey == null) {
                                    // Create such key.
                                    firstAppKey = meshNetwork.add(
                                        "Node Identification Key",
                                        index = keyIndex,
                                        boundNetworkKey = node.networkKeys.first()
                                    )
                                }
                                // Send it to the node before binding.
                                val _ = repository.send(node, ConfigAppKeyAdd(firstAppKey))
                            }
                            // Bind the key. Here it is guaranteed, that the key is known to the node.
                            val _ = repository.send(
                                node, ConfigModelAppBind(
                                    healthServerModel, firstAppKey
                                )
                            )
                        }
                        // Finally, start the attention timer for 3 seconds.
                        repository.send(
                            healthServerModel,
                            HealthAttentionSetUnacknowledged(attentionTimer = 3u)
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Sending can fail, e.g. when no proxy is connected or another transfer is
                        // in progress. Let the user know instead of crashing the app.
                        uiState.update { it.copy(messageState = Failed(message = null, error = e)) }
                    }
                }
            }
    }
}

internal sealed interface MeshNetworkState {
    data object Loading : MeshNetworkState
    data class Success(val network: MeshNetwork) : MeshNetworkState
    data object NoNetwork : MeshNetworkState
}

internal data class NetworkScreenUiState(
    val networkState: MeshNetworkState = MeshNetworkState.Loading,
    val shouldSelectProvisioner: Boolean = false,
    internal val id: Int = 0,
    val importState: ImportState = ImportState.Unknown,
    val messageState: MessageState = NotStarted,
)