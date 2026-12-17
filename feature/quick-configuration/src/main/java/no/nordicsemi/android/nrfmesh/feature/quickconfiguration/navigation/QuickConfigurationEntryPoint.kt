package no.nordicsemi.android.nrfmesh.feature.quickconfiguration.navigation

import androidx.compose.runtime.getValue
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import kotlinx.serialization.Serializable
import no.nordicsemi.android.nrfmesh.feature.quickconfiguration.QuickConfigurationScreen
import no.nordicsemi.android.nrfmesh.feature.quickconfiguration.QuickConfigurationViewModel

/** Navigation key of the Quick Configuration screen of the nodes with the given [nodeUuids]. */
@Serializable
data class QuickConfigurationKey(val nodeUuids: List<String>) : NavKey {
    constructor(nodeUuid: String) : this(nodeUuids = listOf(nodeUuid))
}

fun EntryProviderScope<NavKey>.quickConfigurationEntry(onFinished: () -> Unit) {
    entry<QuickConfigurationKey>(
        metadata = DialogSceneStrategy.dialog(
            dialogProperties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        )
    ) { key ->
        val viewModel = hiltViewModel<QuickConfigurationViewModel, QuickConfigurationViewModel.Factory>(
            key = key.nodeUuids.joinToString()
        ) { it.create(uuids = key.nodeUuids) }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        QuickConfigurationScreen(
            uiState = uiState,
            onModeSelected = viewModel::onModeSelected,
            onPresetSelected = viewModel::onPresetSelected,
            onPresetSourceChanged = viewModel::onPresetSourceChanged,
            onSourceNodeSelected = viewModel::onSourceNodeSelected,
            onKeyToggled = viewModel::onKeyToggled,
            onGroupToggled = viewModel::onGroupToggled,
            onFixedGroupToggled = viewModel::onFixedGroupToggled,
            onAllFixedGroupsToggled = viewModel::onAllFixedGroupsToggled,
            onTtlChanged = viewModel::onTtlChanged,
            onPeriodChanged = viewModel::onPeriodChanged,
            onCredentialsChanged = viewModel::onCredentialsChanged,
            onRetransmitChanged = viewModel::onRetransmitChanged,
            onPublishKeySelected = viewModel::onPublishKeySelected,
            onDestinationSelected = viewModel::onDestinationSelected,
            onModelToggled = viewModel::onModelGroupToggled,
            onAllModelsToggled = viewModel::onAllModelsToggled,
            onAllKeysToggled = viewModel::onAllKeysToggled,
            onAllGroupsToggled = viewModel::onAllGroupsToggled,
            onAddKeyClicked = viewModel::onAddKeyClicked,
            onAddGroupClicked = viewModel::onAddGroupClicked,
            onAllocateRangeClicked = viewModel::onAllocateRangeClicked,
            onApplyPressed = viewModel::onApplyPressed,
            onRetryPressed = viewModel::onRetryPressed,
            onFailureDismissed = viewModel::onFailureDismissed,
            onClose = {
                viewModel.onTasksClosed()
                onFinished()
            }
        )
    }
}
