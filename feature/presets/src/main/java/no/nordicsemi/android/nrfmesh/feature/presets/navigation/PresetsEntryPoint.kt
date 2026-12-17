package no.nordicsemi.android.nrfmesh.feature.presets.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import no.nordicsemi.android.nrfmesh.core.navigation.AppState
import no.nordicsemi.android.nrfmesh.core.navigation.SettingsListDetailSceneKey
import no.nordicsemi.android.nrfmesh.feature.presets.PresetsScreen
import no.nordicsemi.android.nrfmesh.feature.presets.PresetsViewModel

@Serializable
data object PresetsContentKey : NavKey

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.presetsEntry(appState: AppState) {
    entry<PresetsContentKey>(
        metadata = ListDetailSceneStrategy.detailPane(
            sceneKey = SettingsListDetailSceneKey
        )
    ) {
        val viewModel = hiltViewModel<PresetsViewModel>()
        val presets by viewModel.presets.collectAsStateWithLifecycle()
        val defaults by viewModel.defaults.collectAsStateWithLifecycle()
        val incoming by viewModel.incoming.collectAsStateWithLifecycle()
        PresetsScreen(
            presets = presets,
            defaults = defaults,
            snackbarHostState = appState.snackbarHostState,
            refresh = viewModel::refresh,
            onDelete = viewModel::delete,
            onShare = viewModel::export,
            onParse = viewModel::parse,
            onImport = viewModel::import,
            incoming = incoming,
            onIncomingHandled = viewModel::onIncomingHandled
        )
    }
}
