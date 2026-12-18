package no.nordicsemi.android.nrfmesh.network

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdd
import no.nordicsemi.android.nrfmesh.core.navigation.NodeSelectionAction
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material.icons.outlined.Close
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.rememberPaneExpansionState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import no.nordicsemi.android.nrfmesh.feature.presets.IncomingPresetsViewModel
import no.nordicsemi.android.nrfmesh.feature.presets.navigation.PresetsContentKey
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.launch
import no.nordicsemi.android.common.theme.nordicSun
import no.nordicsemi.android.common.ui.view.NordicAppBar
import no.nordicsemi.android.nrfmesh.MeshAppState
import no.nordicsemi.android.nrfmesh.R
import no.nordicsemi.android.nrfmesh.core.common.Failed
import no.nordicsemi.android.nrfmesh.core.common.MessageState
import no.nordicsemi.android.nrfmesh.core.common.Utils.describe
import no.nordicsemi.android.nrfmesh.core.navigation.FirmwareUpdateKey
import no.nordicsemi.android.nrfmesh.core.navigation.MESH_TOP_LEVEL_NAV_ITEMS
import no.nordicsemi.android.nrfmesh.core.navigation.Navigator
import no.nordicsemi.android.nrfmesh.core.navigation.NodeKey
import no.nordicsemi.android.nrfmesh.core.navigation.NodesKey
import no.nordicsemi.android.nrfmesh.core.navigation.SettingsKey
import no.nordicsemi.android.nrfmesh.core.navigation.toEntries
import no.nordicsemi.android.nrfmesh.core.ui.BottomSheetSceneStrategy
import no.nordicsemi.android.nrfmesh.core.ui.MeshAlertDialog
import no.nordicsemi.android.nrfmesh.core.ui.MeshMessageStatusDialog
import no.nordicsemi.android.nrfmesh.core.ui.isCompactWidth
import no.nordicsemi.android.nrfmesh.feature.dfu.navigation.firmwareUpdateEntry
import no.nordicsemi.android.nrfmesh.feature.export.navigation.ExportKey
import no.nordicsemi.android.nrfmesh.feature.export.navigation.exportEntry
import no.nordicsemi.android.nrfmesh.feature.groups.navigation.groupsEntry
import no.nordicsemi.android.nrfmesh.feature.localnode.navigation.localNodeEntry
import no.nordicsemi.android.nrfmesh.feature.nodes.SavePresetDialogs
import no.nordicsemi.android.nrfmesh.feature.nodes.R as NodesR
import no.nordicsemi.android.nrfmesh.feature.nodes.navigation.nodesEntry
import no.nordicsemi.android.nrfmesh.feature.provisioning.navigation.provisioningEntry
import no.nordicsemi.android.nrfmesh.feature.proxy.navigation.proxyEntry
import no.nordicsemi.android.nrfmesh.feature.quickconfiguration.navigation.QuickConfigurationKey
import no.nordicsemi.android.nrfmesh.feature.scanner.navigation.scannerEntry
import no.nordicsemi.android.nrfmesh.feature.settings.navigation.settingsEntry
import no.nordicsemi.android.nrfmesh.network.provisioner.navigation.ProvisionerSelectorKey
import no.nordicsemi.android.nrfmesh.network.provisioner.navigation.provisionerSelectorEntry
import no.nordicsemi.android.nrfmesh.network.util.ImportState
import no.nordicsemi.android.nrfmesh.network.util.createKeysForAppTitles
import no.nordicsemi.android.nrfmesh.network.util.title
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.uuid.Uuid

// The narrowest a pane can be resized to, which leaves enough room for text fields.
private val MinPaneWidth = 320.dp

@Composable
internal fun NetworkScreen(
    appState: MeshAppState,
    uiState: NetworkScreenUiState,
    shouldSelectProvisioner: Boolean,
    importNetwork: (uri: Uri, contentResolver: ContentResolver) -> Unit,
    onImportErrorAcknowledged: () -> Unit,
    onProvisionerSelectionPrompted: () -> Unit,
    resetNetwork: () -> Unit,
    navigateToWizard: () -> Unit,
    isCompactWidth: Boolean = isCompactWidth(),
    resetMeshNetworkUiState: () -> Unit,
    startAttentionTimer: (Node) -> Unit,
    savePreset: (Node, String) -> String,
    resetMessageState: () -> Unit,
) {
    when (uiState.networkState) {
        MeshNetworkState.Loading -> {

        }

        is MeshNetworkState.Success -> {
            val resources = LocalResources.current
            val topAppBarTitle by remember(
                key1 = appState.navigationState.currentKey,
                key2 = uiState.networkState.network.createKeysForAppTitles()
            ) {
                derivedStateOf {
                    title(
                        resources = resources,
                        network = uiState.networkState.network,
                        navigationState = appState.navigationState,
                        isCompactWidth = isCompactWidth
                    )
                }
            }
            NetworkContent(
                appState = appState,
                network = uiState.networkState.network,
                networkVersion = uiState.id,
                shouldSelectProvisioner = shouldSelectProvisioner,
                importState = uiState.importState,
                importNetwork = importNetwork,
                resetNetwork = resetNetwork,
                navigateToWizard = navigateToWizard,
                topAppBarTitle = topAppBarTitle,
                onImportErrorAcknowledged = onImportErrorAcknowledged,
                onProvisionerSelectionPrompted = onProvisionerSelectionPrompted,
                startAttentionTimer = startAttentionTimer,
                savePreset = savePreset,
                messageState = uiState.messageState,
                resetMessageState = resetMessageState,
            )
        }

        MeshNetworkState.NoNetwork -> {
            LaunchedEffect(Unit) {
                appState.run {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = "This Network has been reset. Returning to the onboarding wizard.",
                        duration = SnackbarDuration.Indefinite
                    )
                }
            }
            navigateToWizard()
            resetMeshNetworkUiState()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun NetworkContent(
    appState: MeshAppState,
    network: MeshNetwork,
    // Changes whenever the network is updated, as the network instance itself stays the same.
    networkVersion: Int,
    shouldSelectProvisioner: Boolean,
    importState: ImportState,
    importNetwork: (uri: Uri, contentResolver: ContentResolver) -> Unit,
    onImportErrorAcknowledged: () -> Unit,
    onProvisionerSelectionPrompted: () -> Unit,
    resetNetwork: () -> Unit,
    topAppBarTitle: String,
    navigateToWizard: () -> Unit,
    startAttentionTimer: (Node) -> Unit,
    savePreset: (Node, String) -> String,
    messageState: MessageState,
    resetMessageState: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var showResetNetworkDialog by rememberSaveable { mutableStateOf(false) }
    var presetNodeUuid by rememberSaveable { mutableStateOf<String?>(null) }
    var autoConfigurationHealthServerNode by remember { mutableStateOf<Node?>(null) }
    val identify: (Node) -> Unit = { node ->
        val healthServerModel = node.primaryElement.models.firstOrNull { it.isHealthServer }
        if (healthServerModel != null) {
            if (healthServerModel.boundApplicationKeys.isNotEmpty()) {
                startAttentionTimer(node)
            } else {
                autoConfigurationHealthServerNode = node
            }
        }
    }
    val navigator = remember { Navigator(appState.navigationState) }
    // Presets that other apps opened or shared with this app are imported from the Presets screen.
    val incomingPresets by hiltViewModel<IncomingPresetsViewModel>().files.collectAsStateWithLifecycle()
    LaunchedEffect(incomingPresets.isNotEmpty()) {
        if (incomingPresets.isEmpty() || appState.navigationState.currentKey is PresetsContentKey) {
            return@LaunchedEffect
        }
        val settings = MESH_TOP_LEVEL_NAV_ITEMS.keys.filterIsInstance<SettingsKey>().first()
        navigator.navigate(key = settings)
        navigator.navigateFrom(parent = settings, key = PresetsContentKey)
    }
    NavigationSuiteScaffold(
        navigationItemVerticalArrangement = Arrangement.Center,
        navigationItems = {
            MESH_TOP_LEVEL_NAV_ITEMS.forEach { (navKey, navItem) ->
                val selected = navKey == appState.navigationState.currentTopLevelKey
                NavigationSuiteItem(
                    selected = selected,
                    onClick = { if (!selected) navigator.navigate(key = navKey) },
                    icon = {
                        Icon(
                            imageVector = when (selected) {
                                true -> navItem.selectedIcon
                                false -> navItem.unselectedIcon
                            },
                            contentDescription = null
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(navItem.iconTextId),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                )
            }
        }
    ) {
        val dialogStrategy = remember { DialogSceneStrategy<NavKey>() }
        val bottomSheetStrategy = remember { BottomSheetSceneStrategy<NavKey>() }
        // The handle to resize panes is only available when two panes are shown, so at most two
        // panes are shown at a time. The list makes room for the extra pane when it is opened.
        val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfo())
            .copy(maxHorizontalPartitions = 2)
        // Bounds of the panes in the window, used to stop resizing at the minimum width of a pane.
        var panesBounds by remember { mutableStateOf(Rect.Zero) }
        val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(
            directive = directive,
            paneExpansionState = rememberPaneExpansionState(),
            paneExpansionDragHandle = { state ->
                val density = LocalDensity.current
                val interactionSource = remember { MutableInteractionSource() }
                var handleCenter by remember { mutableFloatStateOf(0f) }
                // Width of the first pane while dragging, as the handle is placed a frame later.
                var firstPaneWidth by remember { mutableFloatStateOf(Float.NaN) }
                val draggableState = rememberDraggableState { delta ->
                    val spacer = with(density) { directive.horizontalPartitionSpacerSize.toPx() }
                    val minWidth = with(density) { MinPaneWidth.toPx() }
                    val maxFirstPaneWidth = panesBounds.width - spacer - minWidth
                    if (maxFirstPaneWidth >= minWidth) {
                        if (firstPaneWidth.isNaN()) {
                            firstPaneWidth = handleCenter - panesBounds.left - spacer / 2
                        }
                        firstPaneWidth = (firstPaneWidth + delta).coerceIn(minWidth, maxFirstPaneWidth)
                        state.setFirstPaneWidth(firstPaneWidth.roundToInt())
                    }
                }
                // The outer box takes the handle's place in the layout. The drag is handled by the
                // inner box, which stops at the minimum width of the panes.
                Box(
                    modifier = Modifier.paneExpansionDraggable(
                        state = state,
                        minTouchTargetSize = LocalMinimumInteractiveComponentSize.current,
                        interactionSource = interactionSource
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned {
                                handleCenter = it.positionInWindow().x + it.size.width / 2f
                            }
                            .draggable(
                                state = draggableState,
                                orientation = Orientation.Horizontal,
                                interactionSource = interactionSource,
                                onDragStarted = { firstPaneWidth = Float.NaN }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        VerticalDragHandle(interactionSource = interactionSource)
                    }
                }
            }
        )
        val entryProvider = entryProvider {
            localNodeEntry(navigator = navigator)
            nodesEntry(
                appState = appState,
                navigator = navigator,
                identify = identify,
                navigateToWizard = {
                    resetNetwork()
                    navigateToWizard()
                }
            )
            provisioningEntry(appState = appState, navigator = navigator)
            groupsEntry(appState = appState, navigator = navigator)
            proxyEntry(navigator = navigator)
            settingsEntry(appState = appState, navigator = navigator)
            exportEntry(appState = appState, navigator = navigator)
            provisionerSelectorEntry(navigator = navigator)
            firmwareUpdateEntry(navigator = navigator)
            scannerEntry(navigator = navigator )
        }
        val entries = appState.navigationState.toEntries(entryProvider = entryProvider)
        val sceneStrategies = listOf(listDetailStrategy, bottomSheetStrategy, dialogStrategy)
        val sceneState = rememberSceneState(
            entries = entries, sceneStrategies = sceneStrategies, onBack = navigator::goBack
        )
        val scene = sceneState.currentScene
        Scaffold(
            // Content is drawn edge to edge; scrollables pad themselves for the bottom inset.
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            ),
            // The content is edge to edge, so the snackbar keeps clear of the navigation bar or
            // the taskbar, and of the keyboard.
            snackbarHost = {
                SnackbarHost(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                    ),
                    hostState = appState.snackbarHostState
                )
            },
            topBar = {
                // While nodes are selected the app bar shows how many, and an X to clear them.
                val selectedCount = appState.selectedNodeIds.size
                val selecting = selectedCount > 0 && appState.navigationState.currentKey is NodesKey
                NordicAppBar(
                    title = {
                        Text(
                            text = if (selecting) {
                                stringResource(R.string.label_nodes_selected, selectedCount)
                            } else topAppBarTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    backButtonIcon = if (selecting) Icons.Outlined.Close
                    else Icons.AutoMirrored.Outlined.ArrowBack,
                    showBackButton = selecting || appState.showBackButton,
                    onNavigationButtonClick = {
                        if (selecting) {
                            appState.selectedNodeIds = emptyList()
                            return@NordicAppBar
                        }
                        // TODO to be clarified as of now uses the back button behaviour from tbe
                        //  NavDisplay's NavigationBackHandler
                        // If `enabled` becomes stale (e.g., it was set to false but a gesture was
                        // dispatched in the same frame), this may result in no entries being popped
                        // due to entries.size being smaller than scene.previousEntries.size
                        // but that's preferable to crashing with an IndexOutOfBoundsException
                        repeat(entries.size - scene.previousEntries.size) { navigator.goBack() }
                    },
                    actions = {
                        if (selecting) {
                            IconButton(onClick = { appState.selectionAction = NodeSelectionAction.SavePreset }) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = stringResource(NodesR.string.label_save_preset)
                                )
                            }
                            IconButton(
                                onClick = {
                                    navigator.navigate(
                                        key = QuickConfigurationKey(nodeUuids = appState.selectedNodeIds)
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = stringResource(R.string.label_quick_configuration)
                                )
                            }
                            // The local provisioner node cannot be removed.
                            IconButton(
                                enabled = remember(networkVersion, selectedCount) {
                                    network.nodes.none {
                                        it.isLocalProvisioner && it.uuid.toString() in appState.selectedNodeIds
                                    }
                                },
                                onClick = { appState.selectionAction = NodeSelectionAction.Remove }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteForever,
                                    contentDescription = stringResource(NodesR.string.label_remove)
                                )
                            }
                        }
                        if (appState.navigationState.currentKey is NodesKey && !selecting) {
                            TextButton(
                                onClick = dropUnlessResumed {
                                    navigator.navigate(key = FirmwareUpdateKey)
                                },
                                // Same color as the other actions of the app bar.
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = LocalContentColor.current
                                )
                            ) {
                                Text(text = stringResource(R.string.label_update))
                            }
                        }
                        // We have to consider two conditions when displaying the dropdown in the settings screen
                        // 1. Current key destination is settings key
                        // 2. For non-compact width devices the dropdown must be displayed irrespective of where you
                        //    are in the settings screen
                        if (appState.navigationState.currentKey is SettingsKey ||
                            appState.navigationState.currentTopLevelKey is SettingsKey && !isCompactWidth()
                        ) {
                            var menuExpanded by remember { mutableStateOf(false) }
                            DisplayDropdown(
                                menuExpanded = menuExpanded,
                                onExpandPressed = { menuExpanded = true },
                                onDismissRequest = { menuExpanded = false },
                                importNetwork = { uri, contentResolver ->
                                    importNetwork(uri, contentResolver)
                                },
                                navigateToExport = {
                                    menuExpanded = false
                                    navigator.navigate(key = ExportKey)
                                },
                                onResetNetworkClicked = {
                                    menuExpanded = false
                                    showResetNetworkDialog = true
                                }
                            )
                        }
                        // On Node screen, show items for Identify and Configure.
                        val nodeUuid =
                            (appState.navigationState.currentKey as? NodeKey)?.nodeUuid
                                ?: appState.navigationState.currentSubStack
                                    .firstNotNullOfOrNull { (it as? NodeKey)?.nodeUuid }
                                    ?.takeIf { !isCompactWidth() }
                        val node = nodeUuid?.let { network.node(Uuid.parse(it)) }
                        if (node != null) {
                            IconButton(
                                onClick = { identify(node) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null
                                )
                            }
                            // The models of the node are known only after getting its composition data.
                            IconButton(
                                enabled = remember(networkVersion, node) {
                                    node.isCompositionDataReceived
                                },
                                onClick = { presetNodeUuid = nodeUuid }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkAdd,
                                    contentDescription = stringResource(NodesR.string.label_save_as_preset)
                                )
                            }
                            IconButton(
                                enabled = remember(networkVersion, node) {
                                    node.isCompositionDataReceived
                                },
                                onClick = {
                                    navigator.navigate(key = QuickConfigurationKey(nodeUuid = nodeUuid))
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoFixHigh,
                                    contentDescription = stringResource(R.string.label_quick_configuration)
                                )
                            }
                        }
                    }
                )
            }
        ) { padding ->
            NavDisplay(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues = padding)
                    .onGloballyPositioned { panesBounds = it.boundsInWindow() },
                entries = entries,
                sceneStrategies = sceneStrategies,
                onBack = navigator::goBack
            )
        }
        presetNodeUuid?.let { uuid ->
            val presetNode = network.node(Uuid.parse(uuid))
            if (presetNode == null) presetNodeUuid = null
            else SavePresetDialogs(
                nodeName = presetNode.name,
                count = 1,
                onDismiss = { presetNodeUuid = null },
                onSave = { listOf(savePreset(presetNode, it)) }
            )
        }
        if (showResetNetworkDialog) {
            MeshAlertDialog(
                icon = Icons.Outlined.RestartAlt,
                iconColor = Color.Red,
                title = stringResource(R.string.label_reset_network),
                text = stringResource(R.string.label_reset_network_rationale),
                onConfirmClick = {
                    scope.launch {
                        showResetNetworkDialog = false
                    }.invokeOnCompletion {
                        resetNetwork()
                        navigateToWizard()
                    }
                },
                onDismissClick = { showResetNetworkDialog = false },
                onDismissRequest = { showResetNetworkDialog = false })
        }
        if (importState is ImportState.Completed && importState.error == null) {
            // The screens opened from the previous network, e.g. a node, are no longer valid.
            LaunchedEffect(importState) { navigator.clearAllSubStacks() }
            MeshAlertDialog(
                icon = Icons.Outlined.Download,
                iconColor = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.label_import),
                text = stringResource(R.string.label_import_success),
                confirmButtonText = stringResource(android.R.string.ok),
                onConfirmClick = onImportErrorAcknowledged,
                dismissButtonText = null,
                onDismissRequest = onImportErrorAcknowledged
            )
        }
        if (importState is ImportState.Completed && importState.error != null) {
            MeshAlertDialog(
                icon = Icons.Outlined.Download,
                iconColor = Color.Red,
                title = stringResource(R.string.label_import),
                text = importState.error.message?.let {
                    stringResource(R.string.label_error_while_importing_a_network, it)
                } ?: stringResource(R.string.label_unknown_error_while_importing),
                confirmButtonText = stringResource(android.R.string.ok),
                onConfirmClick = onImportErrorAcknowledged,
                dismissButtonText = null,
                onDismissRequest = onImportErrorAcknowledged
            )
        }
        (messageState as? Failed)?.let {
            MeshMessageStatusDialog(
                text = it.error.describe(),
                showDismissButton = false,
                onDismissRequest = resetMessageState
            )
        }
        autoConfigurationHealthServerNode?.let { node ->
            MeshAlertDialog(
                icon = Icons.Outlined.NotificationsActive,
                iconColor = nordicSun,
                title = stringResource(R.string.label_identify),
                text = stringResource(R.string.label_identify_rationale),
                onConfirmClick = {
                    autoConfigurationHealthServerNode = null
                    startAttentionTimer(node)
                },
                onDismissClick = { autoConfigurationHealthServerNode = null },
                onDismissRequest = { autoConfigurationHealthServerNode = null }
            )
        }
        // After an import, the provisioner is selected only once the success dialog is dismissed.
        LaunchedEffect(shouldSelectProvisioner, importState) {
            if (shouldSelectProvisioner && importState is ImportState.Unknown) {
                navigator.navigate(key = ProvisionerSelectorKey)
                onProvisionerSelectionPrompted()
            }
        }
    }
}

@Composable
private fun DisplayDropdown(
    menuExpanded: Boolean,
    onExpandPressed: () -> Unit,
    onDismissRequest: () -> Unit,
    importNetwork: (uri: Uri, contentResolver: ContentResolver) -> Unit,
    onResetNetworkClicked: () -> Unit,
    navigateToExport: () -> Unit,
) {
    val context = LocalContext.current
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            importNetwork(uri, context.contentResolver)
        }
    }
    IconButton(onClick = onExpandPressed) {
        Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = null
        )
    }
    DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = onDismissRequest
    ) {
        DropdownMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null
                )
            },
            text = { Text(text = stringResource(R.string.label_import)) },
            onClick = dropUnlessResumed {
                fileLauncher.launch("application/json")
                onDismissRequest()
            }
        )
        DropdownMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Upload,
                    contentDescription = null
                )
            },
            text = { Text(text = stringResource(R.string.label_export)) },
            onClick = dropUnlessResumed { navigateToExport() }
        )
        HorizontalDivider()
        DropdownMenuItem(
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null
                )
            },
            text = { Text(text = stringResource(R.string.label_reset_network)) },
            onClick = dropUnlessResumed { onResetNetworkClicked() }
        )
    }
}