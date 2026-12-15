package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import no.nordicsemi.android.nrfmesh.core.data.configurator.bindTasks
import no.nordicsemi.android.nrfmesh.core.data.configurator.subscribeTasks
import no.nordicsemi.android.nrfmesh.core.data.configurator.publishTasks
import no.nordicsemi.android.nrfmesh.core.data.configurator.describe
import androidx.lifecycle.ViewModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import no.nordicsemi.android.nrfmesh.core.common.di.IoDispatcher
import no.nordicsemi.android.nrfmesh.core.common.fixedGroupAddressesForSubscriptions
import no.nordicsemi.android.nrfmesh.core.data.CoreDataRepository
import no.nordicsemi.android.nrfmesh.core.data.configurator.MeshTask
import no.nordicsemi.android.nrfmesh.core.data.configurator.compositionDataTask
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetGroups
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetWarning
import no.nordicsemi.android.nrfmesh.core.data.preset.createApplicationKeys
import no.nordicsemi.android.nrfmesh.core.data.preset.createGroups
import no.nordicsemi.android.nrfmesh.core.data.preset.groups
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import no.nordicsemi.android.nrfmesh.core.data.preset.plan
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.Credentials
import no.nordicsemi.kotlin.mesh.core.model.FixedGroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MasterSecurity
import no.nordicsemi.kotlin.mesh.core.model.PublicationAddress
import no.nordicsemi.kotlin.mesh.core.model.PublishPeriod
import no.nordicsemi.kotlin.mesh.core.model.Retransmit
import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.SubscriptionAddress
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.uuid.Uuid

/** TTL 255 makes the node use its Default TTL. */
private const val DEFAULT_TTL = 255

/** The kind of configuration the user wants to perform. */
internal enum class QuickConfigurationMode { Preset, Bind, Subscribe, Publish }

/**
 * The nodes whose configuration can be applied to the [target] node: all the other nodes of the
 * network that have been read, as there is nothing to apply from a node with no models.
 */
internal fun MeshNetwork.presetSourceNodes(target: Uuid): List<Node> =
    nodes.filter { it.uuid != target && it.isCompositionDataReceived }

/** Where the configuration applied in the [QuickConfigurationMode.Preset] mode comes from. */
internal enum class PresetSource { Saved, Nodes }

internal data class QuickConfigurationUiState(
    val node: Node? = null,
    val applicationKeys: List<ApplicationKey> = emptyList(),
    val groups: List<Group> = emptyList(),
    val mode: QuickConfigurationMode = QuickConfigurationMode.Bind,
    val selectedKeys: Set<ApplicationKey> = emptySet(),
    val selectedGroups: Set<Group> = emptySet(),
    /** Fixed groups a model can subscribe to. */
    val fixedGroups: List<FixedGroupAddress> = fixedGroupAddressesForSubscriptions,
    val selectedFixedGroups: Set<FixedGroupAddress> = emptySet(),
    val publishKey: ApplicationKey? = null,
    val destination: PublicationAddress? = null,
    val ttl: Int = DEFAULT_TTL,
    val period: PublishPeriod = PublishPeriod.disabled,
    val credentials: Credentials = MasterSecurity,
    val retransmit: Retransmit = Retransmit.disabled,
    val selectedModels: Set<Model> = emptySet(),
    /** Presets that can be applied to the node. */
    val presets: List<NodePreset> = emptyList(),
    /** Presets that come with the app. */
    val defaultPresets: List<NodePreset> = emptyList(),
    val selectedPreset: NodePreset? = null,
    val presetSource: PresetSource = PresetSource.Saved,
    /** Other nodes of the network whose configuration can be applied to the node. */
    val sourceNodes: List<Node> = emptyList(),
    /** How the groups of the selected preset are placed in the network. */
    val presetGroups: PresetGroups? = null,
    /** Parts of the selected preset that cannot be applied to the node. */
    val presetWarnings: List<PresetWarning> = emptyList(),
    val tasks: List<MeshTask> = emptyList(),
    val isExecuting: Boolean = false,
    /** The selection is already configured on the node, so there are no tasks to run. */
    val nothingToConfigure: Boolean = false,
    val alreadyConfigured: List<AlreadyConfigured> = emptyList(),
    /** Set when the node could not be reached, in which case the remaining tasks are skipped. */
    val failure: Throwable? = null,
) {
    /** The same state with another [mode], for which no models are selected yet. */
    fun withMode(mode: QuickConfigurationMode) = copy(mode = mode, selectedModels = emptySet())

    /** The same state with presets from another [source], which clears the selected preset. */
    fun withPresetSource(source: PresetSource) =
        if (presetSource == source) this else copy(presetSource = source, selectedPreset = null, presetGroups = null)

    /** Models of the node that support the operation of the current [mode]. */
    val models: List<Model>
        get() = node?.elements.orEmpty().flatMap { it.models }.filter {
            when (mode) {
                QuickConfigurationMode.Bind -> it.supportsApplicationKeyBinding
                QuickConfigurationMode.Subscribe -> it.supportsModelSubscription
                QuickConfigurationMode.Publish -> it.supportsModelPublication
                // A preset is applied to the whole node, so no models are selected.
                QuickConfigurationMode.Preset -> false
            }
        }

    /** Whether the [model] already has everything that is selected for the current [mode]. */
    fun isConfigured(model: Model): Boolean = when (mode) {
        QuickConfigurationMode.Bind ->
            selectedKeys.isNotEmpty() && selectedKeys.all { it.isBoundTo(model) }
        QuickConfigurationMode.Subscribe ->
            (selectedGroups.isNotEmpty() || selectedFixedGroups.isNotEmpty()) &&
                    selectedGroups.all { model.isSubscribedTo(it) } &&
                    selectedFixedGroups.all { model.isSubscribedTo(it as SubscriptionAddress) }
        else -> false
    }

    /** Models that can still be selected, as they are not configured yet. */
    val selectableModels: List<Model> get() = models.filterNot { isConfigured(it) }

    /** Whether all the models of the node are already bound to the [key]. */
    fun isConfigured(key: ApplicationKey) = models.isNotEmpty() && models.all { key.isBoundTo(it) }

    /** Whether all the models of the node are already subscribed to the [group]. */
    fun isConfigured(group: Group) = models.isNotEmpty() && models.all { it.isSubscribedTo(group) }

    /** Whether all the models of the node are already subscribed to the fixed [group]. */
    fun isConfigured(group: FixedGroupAddress) =
        models.isNotEmpty() && models.all { it.isSubscribedTo(group as SubscriptionAddress) }

    /** Whether the keys or groups required by the current [mode] have been selected. */
    val hasSelection: Boolean
        get() = when (mode) {
            QuickConfigurationMode.Bind -> selectedKeys.isNotEmpty()
            QuickConfigurationMode.Subscribe ->
                selectedGroups.isNotEmpty() || selectedFixedGroups.isNotEmpty()
            QuickConfigurationMode.Publish -> publishKey != null && destination != null
            QuickConfigurationMode.Preset -> selectedPreset != null
        }
}

/**
 * Builds configuration tasks for a node and runs them using a detached [no.nordicsemi.android.nrfmesh.core.data.configurator.Messenger],
 * so they don't interfere with the messenger of the node screen.
 */
@HiltViewModel(assistedFactory = QuickConfigurationViewModel.Factory::class)
internal class QuickConfigurationViewModel @AssistedInject constructor(
    private val repository: CoreDataRepository,
    private val presetStore: NodePresetStore,
    @param:IoDispatcher ioDispatcher: CoroutineDispatcher,
    @Assisted uuid: String,
) : ViewModel() {
    private val scope = CoroutineScope(context = SupervisorJob() + ioDispatcher)
    private val messenger = repository.messengers.createDetached()
    private var job: Job? = null

    val uiState: StateFlow<QuickConfigurationUiState>
        field = MutableStateFlow(QuickConfigurationUiState())

    init {
        val network = repository.meshNetwork
        uiState.update {
            it.copy(
                node = network?.node(uuid = Uuid.parse(uuidString = uuid)),
                applicationKeys = network?.applicationKeys.orEmpty(),
                publishKey = null,
                groups = network?.groups.orEmpty(),
                presets = presetStore.presets(),
                defaultPresets = presetStore.defaultPresets(network = network),
                sourceNodes = network?.presetSourceNodes(target = Uuid.parse(uuidString = uuid)).orEmpty()
            )
        }
        messenger.meshTaskFlow
            .onEach { tasks -> uiState.update { it.copy(tasks = tasks) } }
            .launchIn(scope = scope)
        messenger.failure
            .onEach { failure -> uiState.update { it.copy(failure = failure) } }
            .launchIn(scope = scope)
    }

    override fun onCleared() {
        scope.cancel()
        messenger.clear()
    }

    fun onModeSelected(mode: QuickConfigurationMode) = uiState.update { it.withMode(mode) }

    fun onPresetSelected(preset: NodePreset) = selectPreset(preset)

    /** Selects the [preset] and works out how its groups are placed in the network. */
    private fun selectPreset(preset: NodePreset) = uiState.update {
        it.copy(
            selectedPreset = preset,
            presetGroups = repository.meshNetwork?.let { network -> preset.groups(network = network) }
        )
    }

    /** Allocates the suggested group range to the local provisioner and checks the groups again. */
    fun onAllocateRangeClicked() {
        val network = repository.meshNetwork ?: return
        val provisioner = network.localProvisioner ?: return
        val range = uiState.value.presetGroups?.suggestedRange ?: return
        runCatching { provisioner.allocate(range = range) }.onSuccess {
            repository.save()
            uiState.update { state ->
                state.copy(presetGroups = state.selectedPreset?.groups(network = network))
            }
        }
    }

    /** Switches between the saved presets and the nodes, which clears what was selected. */
    fun onPresetSourceChanged(source: PresetSource) = uiState.update { it.withPresetSource(source) }

    /** Selects the configuration of another [node] to be applied. */
    fun onSourceNodeSelected(node: Node) = selectPreset(presetStore.presetOf(node))

    fun onKeyToggled(key: ApplicationKey) = uiState.update {
        if (it.isConfigured(key)) return@update it
        it.copy(selectedKeys = it.selectedKeys.toggle(key))
    }

    fun onGroupToggled(group: Group) = uiState.update {
        if (it.isConfigured(group)) return@update it
        it.copy(selectedGroups = it.selectedGroups.toggle(group))
    }

    fun onFixedGroupToggled(address: FixedGroupAddress) = uiState.update {
        if (it.isConfigured(address)) return@update it
        it.copy(selectedFixedGroups = it.selectedFixedGroups.toggle(address))
    }

    fun onAllFixedGroupsToggled() = uiState.update {
        val all = it.fixedGroups.filterNot { group -> it.isConfigured(group) }.toSet()
        it.copy(selectedFixedGroups = if (it.selectedFixedGroups == all) emptySet() else all)
    }

    fun onAllKeysToggled() = uiState.update {
        val all = it.applicationKeys.filterNot { key -> it.isConfigured(key) }.toSet()
        it.copy(selectedKeys = if (it.selectedKeys == all) emptySet() else all)
    }

    fun onAllGroupsToggled() = uiState.update {
        val all = it.groups.filterNot { group -> it.isConfigured(group) }.toSet()
        it.copy(selectedGroups = if (it.selectedGroups == all) emptySet() else all)
    }

    /** Creates a new Application Key bound to the first Network Key. */
    fun onAddKeyClicked() {
        val network = repository.meshNetwork ?: return
        val netKey = network.networkKeys.firstOrNull() ?: return
        runCatching { repository.addApplicationKey(boundNetworkKey = netKey) }
            .onSuccess {
                uiState.update { it.copy(applicationKeys = network.applicationKeys) }
            }
    }

    /** Creates a new Group with the next available address. */
    fun onAddGroupClicked() {
        val network = repository.meshNetwork ?: return
        runCatching {
            val provisioner = network.provisioners.first()
            val address = network.nextAvailableGroup(provisioner = provisioner)
                ?: error("No available group address")
            Group(_name = "Group ${network.groups.size + 1}", address = address)
                .also { network.add(group = it) }
        }.onSuccess {
            repository.save()
            uiState.update {
                it.copy(groups = network.groups)
            }
        }
    }

    fun onPublishKeySelected(key: ApplicationKey) = uiState.update { it.copy(publishKey = key) }

    fun onDestinationSelected(address: PublicationAddress) =
        uiState.update { it.copy(destination = address) }

    fun onTtlChanged(ttl: Int) = uiState.update { it.copy(ttl = ttl.coerceIn(0, 255)) }

    fun onPeriodChanged(period: PublishPeriod) = uiState.update { it.copy(period = period) }

    fun onCredentialsChanged(credentials: Credentials) =
        uiState.update { it.copy(credentials = credentials) }

    fun onRetransmitChanged(retransmit: Retransmit) =
        uiState.update { it.copy(retransmit = retransmit) }

    fun onModelToggled(model: Model) = uiState.update {
        if (it.isConfigured(model)) return@update it
        it.copy(selectedModels = it.selectedModels.toggle(model))
    }

    fun onAllModelsToggled() = uiState.update {
        val all = it.selectableModels.toSet()
        it.copy(selectedModels = if (it.selectedModels == all) emptySet() else all)
    }

    /** Enqueues the tasks for the current selection and executes them. */
    fun onApplyPressed() {
        val state = uiState.value
        val node = state.node ?: return
        if (state.mode == QuickConfigurationMode.Preset) {
            applyPreset(node = node, preset = state.selectedPreset ?: return)
            return
        }
        val models = state.models.filter { it in state.selectedModels }
        val tasks = when (state.mode) {
            QuickConfigurationMode.Bind -> bindTasks(
                node = node,
                keys = state.applicationKeys.filter { it in state.selectedKeys },
                models = models
            )

            QuickConfigurationMode.Subscribe -> subscribeTasks(
                node = node,
                groups = state.groups.filter { it in state.selectedGroups },
                fixedGroups = state.fixedGroups.filter { it in state.selectedFixedGroups },
                models = models
            )

            QuickConfigurationMode.Publish -> publishTasks(
                node = node,
                key = state.publishKey ?: return,
                destination = state.destination ?: return,
                destinationName = describe(state.destination, node.network),
                ttl = state.ttl.toUByte(),
                period = state.period,
                credentials = state.credentials,
                retransmit = state.retransmit,
                models = models
            )

            QuickConfigurationMode.Preset -> return
        }
        val alreadyConfigured = when (state.mode) {
            QuickConfigurationMode.Bind -> alreadyBound(
                keys = state.applicationKeys.filter { it in state.selectedKeys },
                models = models
            )

            QuickConfigurationMode.Subscribe -> alreadySubscribed(
                groups = state.groups.filter { it in state.selectedGroups },
                fixedGroups = state.fixedGroups.filter { it in state.selectedFixedGroups },
                models = models
            )

            QuickConfigurationMode.Publish, QuickConfigurationMode.Preset -> emptyList()
        }
        messenger.clear()
        tasks.forEach(messenger::enqueueTask)
        uiState.update {
            it.copy(
                isExecuting = true,
                nothingToConfigure = tasks.isEmpty(),
                alreadyConfigured = if (tasks.isEmpty()) alreadyConfigured else emptyList()
            )
        }
        run()
    }

    /**
     * Applies the [preset] to the [node].
     *
     * A node whose composition data is unknown has no elements, so it is read first and the preset
     * is planned once the node has them.
     */
    private fun applyPreset(node: Node, preset: NodePreset) {
        job?.cancel()
        job = scope.launch {
            messenger.clear()
            uiState.update {
                it.copy(
                    isExecuting = true,
                    nothingToConfigure = false,
                    alreadyConfigured = emptyList(),
                    presetWarnings = emptyList()
                )
            }
            if (!node.isCompositionDataReceived) {
                messenger.enqueueTask(compositionDataTask(node = node))
                messenger.execute()
                // The node could not be read, so the preset cannot be planned. Retry starts over.
                if (!node.isCompositionDataReceived) return@launch
                messenger.clear()
            }
            // The keys of the preset that the network does not have are created, like the groups.
            val createdKeys = node.network?.let { preset.createApplicationKeys(network = it) }.orEmpty()
            if (createdKeys.isNotEmpty()) {
                uiState.update { it.copy(applicationKeys = node.network?.applicationKeys.orEmpty()) }
                repository.save()
            }
            val plan = preset.plan(node = node)
            // The groups that the preset needs are created in the network before the tasks run.
            val failures = node.network?.let { plan.createGroups(network = it) }.orEmpty()
            if (plan.createdGroups.isNotEmpty()) {
                uiState.update { it.copy(groups = node.network?.groups.orEmpty()) }
                repository.save()
            }
            plan.tasks.forEach(messenger::enqueueTask)
            uiState.update {
                it.copy(
                    nothingToConfigure = plan.tasks.isEmpty(),
                    // What is skipped is shown by the review, so only the failures are left.
                    presetWarnings = failures
                )
            }
            messenger.execute()
        }
    }

    fun onRetryPressed() {
        val state = uiState.value
        val node = state.node
        val preset = state.selectedPreset
        // Until the preset is planned, there is nothing to retry but the whole process.
        if (state.mode == QuickConfigurationMode.Preset && node != null && preset != null &&
            !node.isCompositionDataReceived
        ) applyPreset(node = node, preset = preset)
        else run(retry = true)
    }

    /** Called when the user has acknowledged the failure dialog. */
    fun onFailureDismissed() = uiState.update { it.copy(failure = null) }

    /** Called when the tasks sheet is closed, either completed or cancelled. */
    fun onTasksClosed() {
        job?.cancel()
        messenger.clear()
        uiState.update { it.copy(
                isExecuting = false,
                selectedModels = emptySet(),
                nothingToConfigure = false,
                alreadyConfigured = emptyList(),
                presetWarnings = emptyList()
            ) }
    }

    private fun run(retry: Boolean = false) {
        job?.cancel()
        job = scope.launch { if (retry) messenger.retry() else messenger.execute() }
    }

    private fun <T> Set<T>.toggle(item: T) = if (item in this) this - item else this + item

    @AssistedFactory
    interface Factory {
        fun create(uuid: String): QuickConfigurationViewModel
    }
}
