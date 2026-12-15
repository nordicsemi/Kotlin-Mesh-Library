package no.nordicsemi.android.nrfmesh.core.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Actions of the app bar that apply to the nodes selected in the list of nodes. */
enum class NodeSelectionAction { Share, SavePreset, Remove }

/**
 * AppState is a class that holds the current state of the application.
 *
 * @property snackbarHostState   [SnackbarHostState] that will be used to show snackbars.
 * @property navigationState     [NavigationState] that will be used to navigate between screens.
 * @property selectedNodeIds     UUIDs of the nodes selected in the list of nodes.
 *
 */
@Stable
abstract class AppState(
    val navigationState: NavigationState,
    val snackbarHostState: SnackbarHostState,
) {
    /** UUIDs of the nodes selected in the list of nodes, shown by the app bar. */
    var selectedNodeIds by mutableStateOf(listOf<String>())

    /** An action requested from the app bar, which the list of nodes carries out and clears. */
    var selectionAction by mutableStateOf<NodeSelectionAction?>(null)
}
