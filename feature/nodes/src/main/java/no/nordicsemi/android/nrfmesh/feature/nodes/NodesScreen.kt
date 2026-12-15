@file:Suppress("UNUSED_PARAMETER")

package no.nordicsemi.android.nrfmesh.feature.nodes

import no.nordicsemi.android.nrfmesh.core.ui.BottomInsetSpacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.OutlinedTextField
import no.nordicsemi.android.nrfmesh.core.ui.MeshAlertDialog
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import no.nordicsemi.android.common.theme.nordicSun
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.stringResource
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import no.nordicsemi.android.common.ui.view.CircularIcon
import no.nordicsemi.android.nrfmesh.core.navigation.NodeSelectionAction
import no.nordicsemi.android.nrfmesh.core.ui.MeshItem
import no.nordicsemi.android.nrfmesh.core.ui.MeshNoItemsAvailable
import no.nordicsemi.android.nrfmesh.core.ui.isCompactWidth
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.uuid.Uuid

@Composable
internal fun NodesScreen(
    uiState: NodesScreenUiState,
    navigateToNode: (Uuid) -> Unit,
    identify: (Node) -> Unit,
    selectedIds: List<String>,
    onSelectedIdsChange: (List<String>) -> Unit,
    selectionAction: NodeSelectionAction?,
    onSelectionActionHandled: () -> Unit,
    onSavePresets: (List<Node>, String) -> List<String>,
    onShare: (List<Node>) -> List<File>,
    onRemove: (List<Node>) -> Unit,
    addNode: () -> Unit,
) {
    // Nodes selected with a long press, which are kept by their UUIDs.
    val selected = uiState.nodes.filter { it.uuid.toString() in selectedIds }
    val onToggle: (Node) -> Unit = { node ->
        val id = node.uuid.toString()
        onSelectedIdsChange(if (id in selectedIds) selectedIds - id else selectedIds + id)
    }
    var showPresetDialog by rememberSaveable { mutableStateOf(false) }
    var showRemoveDialog by rememberSaveable { mutableStateOf(false) }
    // The actions are in the app bar, which asks for them to be carried out on the selection.
    val context = LocalContext.current
    LaunchedEffect(selectionAction) {
        when (selectionAction) {
            NodeSelectionAction.Share -> if (selected.isNotEmpty()) share(context, onShare(selected))
            NodeSelectionAction.SavePreset -> if (selected.isNotEmpty()) showPresetDialog = true
            NodeSelectionAction.Remove -> if (selected.isNotEmpty()) showRemoveDialog = true
            null -> return@LaunchedEffect
        }
        onSelectionActionHandled()
    }
    BackHandler(enabled = selectedIds.isNotEmpty()) { onSelectedIdsChange(emptyList()) }
    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState.nodes.isEmpty()) {
            true -> MeshNoItemsAvailable(
                modifier = Modifier.fillMaxSize(),
                imageVector = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.no_nodes_currently_added)
            )

            false -> NodesList(
                nodes = uiState.nodes,
                navigateToNode = navigateToNode,
                identify = identify,
                selectedIds = selectedIds,
                onToggle = onToggle
            )
        }
        if (selected.isEmpty()) ExtendedFloatingActionButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(16.dp)
                .defaultMinSize(minWidth = 150.dp),
            text = { Text(text = stringResource(R.string.label_add_node)) },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null
                )
            },
            onClick = dropUnlessResumed { addNode() },
            expanded = true
        )
    }
    if (showRemoveDialog) {
        MeshAlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            icon = Icons.Outlined.DeleteForever,
            iconColor = Color.Red,
            title = stringResource(R.string.label_remove_node),
            text = selected.singleOrNull()
                ?.let { stringResource(R.string.label_remove_node_rationale) }
                ?: stringResource(R.string.label_remove_nodes_rationale, selected.size),
            onDismissClick = { showRemoveDialog = false },
            onConfirmClick = {
                showRemoveDialog = false
                onRemove(selected)
                onSelectedIdsChange(emptyList())
            }
        )
    }
    if (showPresetDialog) {
        SavePresetDialogs(
            // A name is only asked for when a single node is saved, otherwise the nodes' names are used.
            nodeName = selected.singleOrNull()?.name,
            count = selected.size,
            onDismiss = {
                showPresetDialog = false
                onSelectedIdsChange(emptyList())
            },
            onSave = { onSavePresets(selected, it) }
        )
    }
}

@Composable
private fun NodesList(
    nodes: List<Node>,
    navigateToNode: (Uuid) -> Unit,
    identify: (Node) -> Unit,
    selectedIds: List<String>,
    onToggle: (Node) -> Unit,
) {
    if (isCompactWidth()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(all = 16.dp),
            content = {
                items(items = nodes, key = { it.uuid }) { node ->
                    SwipeToIdentifyNode(
                        modifier = Modifier.fillMaxWidth(),
                        itemModifier = Modifier.fillMaxWidth(),
                        node = node,
                        navigateToNode = navigateToNode,
                        identify = identify,
                        selectedIds = selectedIds,
                        onToggle = onToggle
                    )
                }
                item { BottomInsetSpacer(spacing = 8.dp) }
            }
        )
    } else {
        FlowRow(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .verticalScroll(state = rememberScrollState()),
            maxItemsInEachRow = 5,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Spacer(
                modifier = Modifier
                    .height(height = 8.dp)
                    .fillMaxWidth()
            )
            nodes.forEach { node ->
                SwipeToIdentifyNode(
                    node = node,
                    navigateToNode = navigateToNode,
                    identify = identify,
                    selectedIds = selectedIds,
                    onToggle = onToggle
                )
            }
            Spacer(
                modifier = Modifier
                    .height(height = 8.dp)
                    .fillMaxWidth()
            )
            BottomInsetSpacer(modifier = Modifier.fillMaxWidth(), spacing = 16.dp)
        }
    }
}


/**
 * A node item that starts identifying the node when swiped to the left. The item can only be
 * swiped far enough to reveal the identify icon and snaps back once released.
 */
@Composable
private fun SwipeToIdentifyNode(
    modifier: Modifier = Modifier,
    itemModifier: Modifier = Modifier,
    node: Node,
    navigateToNode: (Uuid) -> Unit,
    identify: (Node) -> Unit,
    selectedIds: List<String>,
    onToggle: (Node) -> Unit,
) {
    if (node.isLocalProvisioner) {
        // The local node is this phone, so there's nothing to identify.
        val selected = node.uuid.toString() in selectedIds
        MeshItem(
            modifier = modifier.then(itemModifier),
            icon = {
                CircularIcon(
                    imageVector = if (selected) Icons.Outlined.Check else Icons.Outlined.PhoneAndroid
                )
            },
            title = node.name,
            subtitle = stringResource(R.string.label_this_phone) + " · " +
                    node.primaryUnicastAddress.address.toHexString(
                        format = HexFormat {
                            number.prefix = "0x"
                            upperCase = true
                        }
                    ),
            onClick = {
                if (selectedIds.isNotEmpty()) onToggle(node) else navigateToNode(node.uuid)
            },
            onLongClick = { onToggle(node) },
            isSelected = selected,
        )
        return
    }
    val currentIdentify by rememberUpdatedState(identify)
    // Maximum distance the item can be swiped, just enough to reveal the icon.
    val maxOffset = with(LocalDensity.current) { RevealWidth.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    val selectionMode = selectedIds.isNotEmpty()
    val isSelected = node.uuid.toString() in selectedIds
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(color = nordicSun, shape = CardDefaults.elevatedShape)
                .padding(end = 16.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = stringResource(R.string.label_identify),
                tint = Color.White
            )
        }
        MeshItem(
            modifier = itemModifier
                // draggable must come before offset, otherwise the touch target moves with the
                // item and the drag deltas are measured against a moving frame.
                .draggable(
                    enabled = !selectionMode,
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        offset = (offset + delta).coerceIn(-maxOffset, 0f)
                    },
                    onDragStopped = {
                        // Identify once the icon has been (almost) fully revealed.
                        if (offset <= -maxOffset * 0.8f) currentIdentify(node)
                        // Snap the item back to its original position.
                        animate(initialValue = offset, targetValue = 0f) { value, _ ->
                            offset = value
                        }
                    }
                )
                .offset { IntOffset(x = offset.roundToInt(), y = 0) },
            icon = {
                if (isSelected) CircularIcon(imageVector = Icons.Outlined.Check)
                else CircularIcon(painter = painterResource(R.drawable.ic_mesh))
            },
            title = node.name,
            subtitle = node.primaryUnicastAddress.address.toHexString(
                format = HexFormat {
                    number.prefix = "Address: 0x"
                    upperCase = true
                }
            ),
            onClick = { if (selectionMode) onToggle(node) else navigateToNode(node.uuid) },
            onLongClick = { onToggle(node) },
            isSelected = isSelected,
        )
    }
}

/** Shares the [files] with the app picked in the Android Sharesheet. */
private fun share(context: Context, files: List<File>) {
    val uris = ArrayList(files.map {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
    })
    val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE)
        .setType("application/json")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (uris.size == 1) intent.putExtra(Intent.EXTRA_STREAM, uris.first())
    else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    context.startActivity(Intent.createChooser(intent, null))
}

/** Asks for the name of the preset and confirms once it has been saved. */
@Composable
fun SavePresetDialogs(
    nodeName: String?,
    count: Int,
    onDismiss: () -> Unit,
    onSave: (String) -> List<String>,
) {
    var name by rememberSaveable(nodeName) { mutableStateOf(nodeName.orEmpty()) }
    var saved by rememberSaveable { mutableStateOf<List<String>?>(null) }
    if (saved == null && nodeName == null) {
        // Several nodes: each is saved under its own name.
        MeshAlertDialog(
            onDismissRequest = onDismiss,
            icon = Icons.Outlined.BookmarkBorder,
            iconColor = AlertDialogDefaults.iconContentColor,
            title = stringResource(R.string.label_save_as_preset),
            text = stringResource(R.string.label_save_presets_summary, count),
            confirmButtonText = stringResource(R.string.label_save),
            onDismissClick = onDismiss,
            onConfirmClick = { saved = onSave("") }
        )
    } else if (saved == null) {
        MeshAlertDialog(
            onDismissRequest = onDismiss,
            icon = Icons.Outlined.BookmarkBorder,
            iconColor = AlertDialogDefaults.iconContentColor,
            title = stringResource(R.string.label_save_as_preset),
            confirmButtonText = stringResource(R.string.label_save),
            error = name.isBlank(),
            onDismissClick = onDismiss,
            onConfirmClick = { saved = onSave(name) }
        ) {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = name,
                onValueChange = { name = it },
                label = { Text(text = stringResource(R.string.label_preset_name)) },
                singleLine = true
            )
        }
    } else {
        MeshAlertDialog(
            onDismissRequest = onDismiss,
            icon = Icons.Outlined.BookmarkBorder,
            iconColor = AlertDialogDefaults.iconContentColor,
            title = stringResource(R.string.label_save_as_preset),
            text = saved?.singleOrNull()?.let { stringResource(R.string.label_preset_saved, it) }
                ?: stringResource(R.string.label_presets_saved, saved.orEmpty().size),
            dismissButtonText = null,
            onConfirmClick = onDismiss
        )
    }
}

/** Width revealed behind a node item when it is swiped, enough to show the identify icon. */
private val RevealWidth = 58.dp
