package no.nordicsemi.android.nrfmesh.feature.presets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetImport
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.sortedBy
import no.nordicsemi.android.nrfmesh.core.ui.BottomInsetSpacer
import no.nordicsemi.android.nrfmesh.core.ui.ElevatedCardItem
import no.nordicsemi.android.nrfmesh.core.ui.MeshAlertDialog
import no.nordicsemi.android.nrfmesh.core.ui.MeshSingleLineListItem
import no.nordicsemi.android.nrfmesh.core.ui.SwipeToDeleteBackground
import no.nordicsemi.android.nrfmesh.core.ui.MeshNoItemsAvailable
import no.nordicsemi.android.nrfmesh.core.ui.ListSort
import no.nordicsemi.android.nrfmesh.core.ui.SectionTitle
import no.nordicsemi.android.nrfmesh.core.ui.SortableSectionTitle
import java.text.DateFormat
import java.util.Date

@Composable
fun PresetsScreen(
    presets: List<NodePreset>,
    defaults: List<NodePreset>,
    snackbarHostState: SnackbarHostState,
    refresh: () -> Unit,
    onDelete: (NodePreset) -> Unit,
    onShare: (List<NodePreset>) -> List<File>,
    onParse: (String) -> PresetImport,
    onImport: (List<PresetImport.Valid>) -> Unit,
    incoming: List<Uri>,
    onIncomingHandled: () -> Unit,
    openedId: String? = null,
    onOpen: (NodePreset) -> Unit = {},
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Presets that were swiped away. They are deleted when the snackbar is dismissed, unless the
    // user undoes it.
    var swiped by remember { mutableStateOf(setOf<String>()) }
    var sort by rememberSaveable { mutableStateOf(ListSort.Modified) }
    // The user presets that were selected with a long press, kept by their ids.
    var selectedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    val selected = presets.filter { it.id in selectedIds && it.id !in swiped }
    val onToggle: (NodePreset) -> Unit = { preset ->
        selectedIds = if (preset.id in selectedIds) selectedIds - preset.id else selectedIds + preset.id
    }
    BackHandler(enabled = selected.isNotEmpty()) { selectedIds = emptyList() }
    // The presets in the files that were picked, which are saved once the user confirms.
    var toImport by remember { mutableStateOf(listOf<PresetImport.Valid>()) }
    // Reads the files, shows the ones that can be imported and tells about the others.
    suspend fun readFiles(uris: List<Uri>) {
        val results = withContext(Dispatchers.IO) {
            uris.map { uri ->
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()?.let(onParse) ?: PresetImport.NotAPreset
            }
        }
        toImport = results.filterIsInstance<PresetImport.Valid>()
        val failed = results.filterNot { it is PresetImport.Valid }
        if (failed.isNotEmpty()) {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = if (failed.size == 1) resources.getString(
                    when (failed.single()) {
                        PresetImport.Network -> R.string.label_preset_import_network
                        PresetImport.NoModels -> R.string.label_preset_import_no_models
                        else -> R.string.label_preset_import_invalid
                    }
                ) else resources.getQuantityString(
                    R.plurals.label_preset_import_invalid_many, failed.size, failed.size
                ),
                duration = SnackbarDuration.Long
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch { readFiles(uris) }
    }
    // Files that other apps opened or shared with this app are read the same way.
    LaunchedEffect(incoming) {
        if (incoming.isEmpty()) return@LaunchedEffect
        val files = incoming
        // Clearing them changes the key of this effect, so they are read in the scope of the screen.
        onIncomingHandled()
        scope.launch { readFiles(files) }
    }
    if (toImport.isNotEmpty()) {
        ImportPresetsDialog(
            presets = toImport.map { it.preset },
            onConfirm = {
                onImport(toImport)
                toImport = emptyList()
            },
            onDismiss = { toImport = emptyList() }
        )
    }
    // The list may have changed since the screen was last shown.
    LaunchedEffect(Unit) { refresh() }
    if (presets.isEmpty() && defaults.isEmpty()) {
        MeshNoItemsAvailable(
            modifier = Modifier.fillMaxSize(),
            imageVector = Icons.Outlined.BookmarkBorder,
            title = stringResource(R.string.label_no_presets),
            rationale = stringResource(R.string.label_no_presets_rationale)
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(top = 8.dp)
    ) {
        // The sections are named only when there are presets that come with the app. The space
        // between the items is padding, so a swiped item doesn't leave a gap.
        if (defaults.isNotEmpty()) {
            SectionTitle(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                title = stringResource(R.string.label_presets_default)
            )
            defaults.forEach {
                PresetItem(preset = it, isOpened = it.id == openedId, onClick = { onOpen(it) })
            }
            SortableSectionTitle(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                title = stringResource(R.string.label_presets_user),
                sort = sort,
                onSortChanged = { sort = it },
                // The presets are not reordered while they are selected.
                showSort = selected.isEmpty(),
                actions = {
                    // Once presets are selected, the title offers to share or to clear them.
                    if (selected.isEmpty()) {
                        IconButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("application/json", "application/octet-stream", "text/plain")
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileOpen,
                                contentDescription = stringResource(R.string.label_preset_import)
                            )
                        }
                    } else {
                        IconButton(onClick = { selectedIds = emptyList() }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.label_clear_selection)
                            )
                        }
                        IconButton(onClick = { share(context = context, files = onShare(selected)) }) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.label_share)
                            )
                        }
                    }
                }
            )
            if (presets.all { it.id in swiped }) {
                ElevatedCardItem(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    imageVector = Icons.Outlined.BookmarkBorder,
                    title = stringResource(R.string.label_no_presets),
                    subtitle = stringResource(R.string.label_no_user_presets_hint),
                    subtitlesMaxLines = 4
                )
            }
        }
        presets.sortedBy(sort).forEach { preset ->
            key(preset.id) {
                val dismissState = rememberSwipeToDismissBoxState()
                AnimatedVisibility(visible = preset.id !in swiped) {
                    SwipeToDismissBox(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp),
                        state = dismissState,
                        backgroundContent = { SwipeToDeleteBackground(dismissState = dismissState) },
                        onDismiss = {
                            if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                swiped += preset.id
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = resources.getString(
                                            R.string.label_preset_deleted,
                                            preset.name
                                        ),
                                        actionLabel = resources.getString(R.string.action_preset_undo),
                                        withDismissAction = true,
                                        duration = SnackbarDuration.Short
                                    )
                                    when (result) {
                                        SnackbarResult.ActionPerformed -> {
                                            // Reset the offset before showing the item again.
                                            dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                                            swiped -= preset.id
                                        }

                                        SnackbarResult.Dismissed -> onDelete(preset)
                                    }
                                }
                            }
                        }
                    ) {
                        PresetItem(
                            preset = preset,
                            padded = false,
                            isSelected = preset.id in selectedIds,
                            isOpened = preset.id == openedId,
                            // A tap selects too once the selection has started, otherwise it opens the preset.
                            onClick = { if (selected.isNotEmpty()) onToggle(preset) else onOpen(preset) },
                            onLongClick = { onToggle(preset) }
                        )
                    }
                }
            }
        }
        BottomInsetSpacer()
    }
}

@Composable
private fun PresetItem(
    preset: NodePreset,
    padded: Boolean = true,
    isSelected: Boolean = false,
    isOpened: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    ElevatedCardItem(
        modifier = (if (padded) Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp) else Modifier)
            .then(
                if (onClick == null && onLongClick == null) Modifier else Modifier
                    .clip(shape = CardDefaults.outlinedShape)
                    .combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
            ),
        colors = if (isSelected || isOpened) CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) else CardDefaults.outlinedCardColors(),
        imageVector = if (isSelected) Icons.Outlined.Check else Icons.Outlined.BookmarkBorder,
        title = preset.name,
        // A preset that was saved tells when, the presets of the app tell what they hold.
        subtitle = if (preset.savedAt > 0L) {
            stringResource(
                R.string.label_preset_saved_at,
                DateFormat.getDateTimeInstance().format(Date(preset.savedAt))
            )
        } else stringResource(
            R.string.label_presets_summary,
            pluralStringResource(
                R.plurals.label_presets_count_elements,
                preset.elementCount,
                preset.elementCount
            ),
            pluralStringResource(
                R.plurals.label_presets_count_models,
                preset.modelCount,
                preset.modelCount
            )
        )
    )
}

/** Shows the presets in the files that were picked and asks whether to save them. */
@Composable
private fun ImportPresetsDialog(
    presets: List<NodePreset>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    MeshAlertDialog(
        onDismissRequest = onDismiss,
        title = pluralStringResource(R.plurals.label_preset_import_title, presets.size, presets.size),
        confirmButtonText = stringResource(R.string.action_preset_import),
        onConfirmClick = onConfirm,
        onDismissClick = onDismiss
    ) {
        Column(modifier = Modifier.verticalScroll(state = rememberScrollState())) {
            presets.forEach { preset ->
                MeshSingleLineListItem(
                    imageVector = Icons.Outlined.BookmarkBorder,
                    title = preset.name,
                    titleTextOverflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Shares the [files] with the app picked in the Android Sharesheet. */
private fun share(context: Context, files: List<File>) {
    if (files.isEmpty()) return
    val uris = ArrayList(files.map {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it)
    })
    val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE)
        .setType("application/json")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (uris.size == 1) intent.putExtra(Intent.EXTRA_STREAM, uris.first())
    else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    // The files are also in the clip, which is what gives the sharesheet access to them for its
    // preview. Without it the sharesheet is denied reading them.
    intent.clipData = ClipData.newRawUri(null, uris.first()).also { clip ->
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
    }
    context.startActivity(Intent.createChooser(intent, null))
}
