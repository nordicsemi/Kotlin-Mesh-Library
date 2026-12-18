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
import no.nordicsemi.android.nrfmesh.core.navigation.Navigator
import no.nordicsemi.android.nrfmesh.core.ui.isCompactWidth
import no.nordicsemi.android.nrfmesh.feature.presets.PresetScreen
import no.nordicsemi.android.nrfmesh.feature.presets.PresetViewModel
import no.nordicsemi.android.nrfmesh.core.navigation.SettingsListDetailSceneKey
import no.nordicsemi.android.nrfmesh.feature.presets.PresetsScreen
import no.nordicsemi.android.nrfmesh.feature.presets.PresetsViewModel

@Serializable
data object PresetsContentKey : NavKey

/** The preset with the given [id], shown next to the presets. */
@Serializable
data class PresetContentKey(val id: String, val name: String) : NavKey

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.presetsEntry(appState: AppState, navigator: Navigator) {
    entry<PresetsContentKey>(
        metadata = ListDetailSceneStrategy.detailPane(
            sceneKey = SettingsListDetailSceneKey
        )
    ) {
        val viewModel = hiltViewModel<PresetsViewModel>()
        val presets by viewModel.presets.collectAsStateWithLifecycle()
        val defaults by viewModel.defaults.collectAsStateWithLifecycle()
        val incoming by viewModel.incoming.collectAsStateWithLifecycle()
        val openedId = (appState.navigationState.currentKey as? PresetContentKey)?.id
        PresetsScreen(
            presets = presets,
            defaults = defaults,
            snackbarHostState = appState.snackbarHostState,
            refresh = viewModel::refresh,
            onDelete = { preset ->
                // The preset is not shown once it is deleted.
                if (preset.id == openedId) navigator.goBack()
                viewModel.delete(preset)
            },
            onShare = viewModel::export,
            onParse = viewModel::parse,
            onImport = viewModel::import,
            incoming = incoming,
            onIncomingHandled = viewModel::onIncomingHandled,
            openedId = openedId.takeIf { !isCompactWidth() },
            onOpen = { navigator.navigate(key = PresetContentKey(id = it.id, name = it.name)) }
        )
    }
    entry<PresetContentKey>(
        metadata = ListDetailSceneStrategy.extraPane(sceneKey = SettingsListDetailSceneKey)
    ) { key ->
        val viewModel = hiltViewModel<PresetViewModel, PresetViewModel.Factory> { factory ->
            factory.create(id = key.id)
        }
        val preset by viewModel.preset.collectAsStateWithLifecycle()
        PresetScreen(preset = preset)
    }
}
