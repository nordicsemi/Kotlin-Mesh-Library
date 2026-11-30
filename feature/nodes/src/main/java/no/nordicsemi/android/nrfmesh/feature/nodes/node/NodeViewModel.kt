package no.nordicsemi.android.nrfmesh.feature.nodes.node

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.Timer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import no.nordicsemi.android.nrfmesh.core.common.Completed
import no.nordicsemi.android.nrfmesh.core.common.Failed
import no.nordicsemi.android.nrfmesh.core.common.MessageState
import no.nordicsemi.android.nrfmesh.core.common.NodeIdentityStatus
import no.nordicsemi.android.nrfmesh.core.common.NotStarted
import no.nordicsemi.android.nrfmesh.core.common.Sending
import no.nordicsemi.android.nrfmesh.core.common.di.IoDispatcher
import no.nordicsemi.android.nrfmesh.core.common.unknownApplicationKeys
import no.nordicsemi.android.nrfmesh.core.common.unknownNetworkKeys
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.NetworkConnectionState
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.android.nrfmesh.core.data.configurator.MeshTask
import no.nordicsemi.android.nrfmesh.core.data.configurator.enqueueReconfiguration
import no.nordicsemi.kotlin.mesh.core.messages.AcknowledgedConfigMessage
import no.nordicsemi.kotlin.mesh.core.messages.ConfigResponse
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigCompositionDataGet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigDefaultTtlGet
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.NetworkKey
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

@HiltViewModel(assistedFactory = NodeViewModel.Factory::class)
internal class NodeViewModel @AssistedInject internal constructor(
    private val repository: CoreDataRepository,
    @param:IoDispatcher ioDispatcher: CoroutineDispatcher,
    @Assisted uuid: String,
) : ViewModel() {
    // The configuration is executed in its own scope, so that it does not run on the main thread.
    private val configurationScope = CoroutineScope(context = SupervisorJob() + ioDispatcher)
    private lateinit var meshNetwork: MeshNetwork
    private lateinit var selectedNode: Node
    private val nodeUuid = Uuid.parse(uuidString = uuid)
    private val messenger = repository.messengers.messenger(uuid = nodeUuid)
        ?: repository.messengers.create(uuid = nodeUuid)
    private var configurationJob: Job? = null

    val uiState: StateFlow<NodeScreenUiState>
        field = MutableStateFlow(NodeScreenUiState())

    init {
        observeNetworkChanges()
        observeMessenger()
        executeTasks()
    }

    override fun onCleared() {
        configurationScope.cancel()
        messenger.clear()
    }

    private fun observeNetworkChanges() {
        // The network events are not replayed, so the node is set here to be available when the
        // proxy is already connected, as is the case when the screen is opened.
        repository.meshNetwork?.let { network ->
            meshNetwork = network
            network.node(uuid = nodeUuid)?.let { selectedNode = it }
        }
        repository.networkEvents
            .mapNotNull { repository.meshNetwork }
            .onEach {
                val nodeState = it.node(uuid = nodeUuid)?.let { node ->
                    this@NodeViewModel.selectedNode = node
                    NodeState.Success(
                        node = node,
                        nodeInfoListData = NodeInfoListData(node = node)
                    )
                } ?: NodeState.Error(Throwable("Node not found"))
                uiState.update { state ->
                    // The node is not found when it was removed or the network was reset, in which
                    // case selectedNode might not have been initialized.
                    (nodeState as? NodeState.Success)?.node?.let { node ->
                        state.copy(
                            nodeState = nodeState,
                            availableNetworkKeys = node.unknownNetworkKeys(),
                            availableAppKeys = node.unknownApplicationKeys()
                        )
                    } ?: state.copy(nodeState = nodeState)
                }
                meshNetwork = it // update the local network instance
            }
            .launchIn(scope = viewModelScope)
    }

    /**
     * Observes messenger to handle incoming messages from the repository.
     */
    private fun observeMessenger() {
        messenger.meshTaskFlow
            .onEach { tasks -> uiState.update { it.copy(tasks = tasks.toList()) } }
            .launchIn(scope = viewModelScope)
    }

    /**
     * Requests the composition data and the default TTL of the selected node, if they are missing,
     * as iOS does.
     *
     * The messages to the local node do not need a proxy connection, so they are sent right away.
     * For any other node the proxy has to be connected.
     */
    private fun executeTasks() {
        if (::selectedNode.isInitialized && selectedNode.isLocalProvisioner) {
            discover()
        } else {
            repository.proxyConnectionStateFlow
                .onEach {
                    if (it.connectionState is NetworkConnectionState.Connected) discover()
                }
                .launchIn(scope = configurationScope)
        }
    }

    /**
     * Enqueues the tasks to read the missing composition data and default TTL of the selected node
     * and executes them along with the previously enqueued tasks.
     */
    private fun discover() {
        if (!::selectedNode.isInitialized) return
        val node = selectedNode
        // Config messages can only be sent if the device key is known.
        if (node.deviceKey == null) return
        if (node.isCompositionDataReceived && node.defaultTTL != null) return
        if (configurationJob?.isActive == true) return
        configurationJob = configurationScope.launch {
            // A node that was not provisioned by this app, e.g. the node of another provisioner
            // that was added via settings, has no enqueued tasks, so the missing data is requested
            // here. The tasks are shown in the configuration tasks sheet.
            if (uiState.value.tasks.isEmpty()) {
                if (!node.isCompositionDataReceived) {
                    messenger.enqueueTask(
                        task = ConfigTask(
                            icon = Icons.Outlined.DeviceHub,
                            label = "Reading composition data",
                            message = ConfigCompositionDataGet(page = 0x00u),
                            target = node
                        )
                    )
                }
                if (node.defaultTTL == null) {
                    messenger.enqueueTask(
                        task = ConfigTask(
                            icon = Icons.Outlined.Timer,
                            label = "Reading default TTL",
                            message = ConfigDefaultTtlGet(),
                            target = node
                        )
                    )
                }
            }
            // Add a small delay to ensure proxy filter is set up before sending the message.
            // The delay is placed here so that the UI gets populated before sending. The local
            // node does not use the proxy, so there is nothing to wait for.
            if (!node.isLocalProvisioner) delay(duration = 1.seconds)
            // Execute the enqueued tasks
            messenger.execute()
            // Enqueue reconfiguration tasks in the node view model
            repository.nodeToReconfigure?.let { originalNode ->
                enqueueReconfiguration(
                    messenger = messenger,
                    originalNode = originalNode,
                    meshNetwork = meshNetwork,
                    target = node
                )
                messenger.execute()
            }
        }
    }

    internal fun onReconfigCompletePressed() {
        configurationJob?.cancel()
        messenger.clear()
        repository.resetNodeForReconfiguration()
    }

    internal fun onCancelPressed() {
        configurationJob?.cancel()
        messenger.clear()
        repository.resetNodeForReconfiguration()
    }

    internal fun onRetryPressed() {
        configurationJob?.cancel()
        configurationJob = configurationScope.launch { messenger.retry() }
    }

    /**
     * Called when the user pulls down to refresh the node details.
     */
    internal fun onRefresh() {
        uiState.update { it.copy(isRefreshing = true) }
        send(message = ConfigCompositionDataGet(page = 0x00u))
    }

    /**
     * Called when the user clicks on the excluded elements.
     *
     * @param exclude True to exclude the node, false to not exclude from the network.
     */
    internal fun onExcluded(exclude: Boolean) {
        selectedNode.excluded = exclude
        repository.save()
    }

    /**
     * Called when the user toggles whether the node configuration is complete.
     *
     * @param complete True if the node is fully configured.
     */
    internal fun onConfigCompleteChanged(complete: Boolean) {
        selectedNode.configComplete = complete
        repository.save()
    }

    internal fun onItemSelected(item: ClickableNodeInfoItem) {
        uiState.update { it.copy(selectedNodeInfoItem = item) }
    }

    internal fun send(message: AcknowledgedConfigMessage) {
        uiState.update { it.copy(messageState = Sending(message = message)) }
        viewModelScope.launch {
            try {
                repository.send(selectedNode, message)?.let { response ->
                    uiState.update {
                        it.copy(
                            messageState = Completed(
                                message = message,
                                response = response as ConfigResponse
                            ),
                            isRefreshing = false
                        )
                    }
                } ?: run {
                    uiState.update {
                        it.copy(
                            messageState = Failed(
                                message = message,
                                error = IllegalStateException("No response received")
                            ),
                            isRefreshing = false
                        )
                    }
                }
            } catch (e: Exception) {
                uiState.update {
                    it.copy(
                        messageState = Failed(message = message, error = e),
                        isRefreshing = false
                    )
                }
            }
        }
    }

    internal fun removeNode() {
        meshNetwork.remove(node = selectedNode)
        save()
    }

    fun save() {
        repository.save()
    }

    @AssistedFactory
    interface Factory {
        fun create(uuid: String): NodeViewModel
    }
}

internal sealed interface NodeState {

    data object Loading : NodeState

    data class Success(
        val node: Node,
        val nodeInfoListData: NodeInfoListData,
    ) : NodeState

    data class Error(val throwable: Throwable) : NodeState
}

internal data class NodeScreenUiState(
    val nodeState: NodeState = NodeState.Loading,
    val isRefreshing: Boolean = false,
    val messageState: MessageState = NotStarted,
    val selectedNodeInfoItem: ClickableNodeInfoItem? = null,
    val nodeIdentityStates: List<NodeIdentityStatus> = emptyList(),
    val availableNetworkKeys: List<NetworkKey> = emptyList(),
    val availableAppKeys: List<ApplicationKey> = emptyList(),
    val tasks: List<MeshTask> = emptyList(),
    val wasNetworkRemoved: Boolean = false,
)