package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.GroupWork
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.coroutines.launch
import no.nordicsemi.android.common.ui.view.CircularIcon
import no.nordicsemi.android.common.ui.view.NordicAppBar
import no.nordicsemi.android.nrfmesh.core.common.Utils.describe
import no.nordicsemi.android.nrfmesh.core.common.name
import no.nordicsemi.android.nrfmesh.core.data.configurator.TaskStatus
import no.nordicsemi.android.nrfmesh.core.data.name
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetGroupAction
import no.nordicsemi.android.nrfmesh.core.data.preset.PresetWarningSubject
import no.nordicsemi.android.nrfmesh.core.data.preset.sortedBy
import no.nordicsemi.android.nrfmesh.core.ui.ElevatedCardItem
import no.nordicsemi.android.nrfmesh.core.ui.ListSort
import no.nordicsemi.android.nrfmesh.core.ui.MeshIconButton
import no.nordicsemi.android.nrfmesh.core.ui.MeshItem
import no.nordicsemi.android.nrfmesh.core.ui.MeshMessageStatusDialog
import no.nordicsemi.android.nrfmesh.core.ui.MeshNoItemsAvailable
import no.nordicsemi.android.nrfmesh.core.ui.MeshOutlinedButton
import no.nordicsemi.android.nrfmesh.core.ui.Row
import no.nordicsemi.android.nrfmesh.core.ui.SectionTitle
import no.nordicsemi.android.nrfmesh.core.ui.SortableSectionTitle
import no.nordicsemi.android.nrfmesh.core.ui.errorColor
import no.nordicsemi.android.nrfmesh.core.ui.isCompactWidth
import no.nordicsemi.android.nrfmesh.core.ui.successColor
import no.nordicsemi.android.nrfmesh.core.ui.warningColor
import no.nordicsemi.android.nrfmesh.feature.model.common.ApplicationKeys
import no.nordicsemi.android.nrfmesh.feature.model.common.Destination
import no.nordicsemi.android.nrfmesh.feature.model.common.FriendshipCredential
import no.nordicsemi.android.nrfmesh.feature.model.common.PeriodicPublishingInterval
import no.nordicsemi.android.nrfmesh.feature.model.common.RetransmissionCountAndInterval
import no.nordicsemi.android.nrfmesh.feature.model.common.Ttl
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.Credentials
import no.nordicsemi.kotlin.mesh.core.model.FixedGroupAddress
import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.GroupRange
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.PublicationAddress
import no.nordicsemi.kotlin.mesh.core.model.PublishPeriod
import no.nordicsemi.kotlin.mesh.core.model.Retransmit
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickConfigurationScreen(
    uiState: QuickConfigurationUiState,
    onModeSelected: (QuickConfigurationMode) -> Unit,
    onPresetSelected: (NodePreset) -> Unit,
    onPresetSourceChanged: (PresetSource) -> Unit,
    onSourceNodeSelected: (Node) -> Unit,
    onKeyToggled: (ApplicationKey) -> Unit,
    onGroupToggled: (Group) -> Unit,
    onFixedGroupToggled: (FixedGroupAddress) -> Unit,
    onAllFixedGroupsToggled: () -> Unit,
    onPublishKeySelected: (ApplicationKey) -> Unit,
    onDestinationSelected: (PublicationAddress) -> Unit,
    onTtlChanged: (Int) -> Unit,
    onPeriodChanged: (PublishPeriod) -> Unit,
    onCredentialsChanged: (Credentials) -> Unit,
    onRetransmitChanged: (Retransmit) -> Unit,
    onModelToggled: (Model) -> Unit,
    onAllModelsToggled: () -> Unit,
    onAllKeysToggled: () -> Unit,
    onAllGroupsToggled: () -> Unit,
    onAddKeyClicked: () -> Unit,
    onAddGroupClicked: () -> Unit,
    onAllocateRangeClicked: () -> Unit,
    onApplyPressed: () -> Unit,
    onRetryPressed: () -> Unit,
    onFailureDismissed: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { QuickConfigurationStep.entries.size })
    val currentStep = QuickConfigurationStep.entries[pagerState.currentPage]
    // All the tasks have finished, whether they succeeded, failed or were skipped.
    val isCompleted = uiState.nothingToConfigure || (uiState.tasks.isNotEmpty() &&
            uiState.tasks.none { it.status is TaskStatus.Idle || it.status is TaskStatus.InProgress })
    val canRetry = isCompleted && uiState.tasks.any { it.status !is TaskStatus.Completed }
    val canProceed = when (currentStep) {
        QuickConfigurationStep.Type -> false
        QuickConfigurationStep.Selection -> uiState.hasSelection
        QuickConfigurationStep.Models -> uiState.selectedModels.isNotEmpty()
        QuickConfigurationStep.Review -> true
        QuickConfigurationStep.Configuration -> false
    }
    // The dialog ignores the system back by default. On the first step nothing has been started
    // yet, so it behaves like the close button, on the next step it goes to the previous step. The
    // configuration cannot be interrupted by accident.
    BackHandler {
        when (currentStep) {
            QuickConfigurationStep.Type -> onClose()
            QuickConfigurationStep.Selection, QuickConfigurationStep.Models -> scope.launch {
                pagerState.requestScrollToPage(page = pagerState.currentPage - 1)
            }

            // The review of a preset follows the selection, as there are no models to select.
            QuickConfigurationStep.Review -> scope.launch {
                pagerState.requestScrollToPage(page = pagerState.currentPage - 2)
            }

            QuickConfigurationStep.Configuration -> Unit
        }
    }
    uiState.failure?.let {
        MeshMessageStatusDialog(
            text = it.describe(),
            showDismissButton = false,
            onDismissRequest = onFailureDismissed,
            // Shown over this full screen dialog, so it keeps the platform width.
            usePlatformDefaultWidth = true
        )
    }
    Scaffold(
        modifier = Modifier.consumeWindowInsets(WindowInsets(0)),
        topBar = {
            NordicAppBar(
                title = {
                    Text(
                        // Once the type is chosen, the title tells which one is being configured.
                        text = stringResource(
                            if (currentStep == QuickConfigurationStep.Type ||
                                currentStep == QuickConfigurationStep.Configuration
                            ) R.string.label_quick_configuration else uiState.mode.label()
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                showBackButton = true,
                backButtonIcon = Icons.Outlined.Close,
                onNavigationButtonClick = onClose
            )
        }
    ) { paddingValues ->
        HorizontalPager(
            modifier = Modifier.padding(paddingValues = paddingValues),
            state = pagerState,
            userScrollEnabled = false
        ) { pageIndex ->
            val step = QuickConfigurationStep.entries[pageIndex]
            val scrollState = rememberScrollState()
            var viewportHeight by remember { mutableIntStateOf(0) }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(fraction = if (!isCompactWidth()) 0.5f else 1f)
                        .fillMaxHeight()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(weight = 1f)
                            .fillMaxWidth()
                            .onSizeChanged { viewportHeight = it.height }
                            .verticalScroll(state = scrollState)
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(space = 8.dp)
                    ) {
                        when (step) {
                            QuickConfigurationStep.Type -> TypePage(
                                onSelected = { mode ->
                                    onModeSelected(mode)
                                    scope.launch {
                                        pagerState.requestScrollToPage(page = pagerState.currentPage + 1)
                                    }
                                }
                            )

                            QuickConfigurationStep.Selection -> SelectionPage(
                                uiState = uiState,
                                onPresetSelected = onPresetSelected,
                                onPresetSourceChanged = onPresetSourceChanged,
                                onSourceNodeSelected = onSourceNodeSelected,
                                onKeyToggled = onKeyToggled,
                                onGroupToggled = onGroupToggled,
                                onFixedGroupToggled = onFixedGroupToggled,
                                onAllFixedGroupsToggled = onAllFixedGroupsToggled,
                                onPublishKeySelected = onPublishKeySelected,
                                onDestinationSelected = onDestinationSelected,
                                onTtlChanged = onTtlChanged,
                                onPeriodChanged = onPeriodChanged,
                                onCredentialsChanged = onCredentialsChanged,
                                onRetransmitChanged = onRetransmitChanged,
                                onAllKeysToggled = onAllKeysToggled,
                                onAllGroupsToggled = onAllGroupsToggled,
                                onAddKeyClicked = onAddKeyClicked,
                                onAddGroupClicked = onAddGroupClicked
                            )

                            QuickConfigurationStep.Models -> ModelsPage(
                                uiState = uiState,
                                onModelToggled = onModelToggled,
                                onAllModelsToggled = onAllModelsToggled
                            )

                            QuickConfigurationStep.Review -> ReviewPage(
                                uiState = uiState,
                                onAllocateRangeClicked = onAllocateRangeClicked
                            )

                            QuickConfigurationStep.Configuration -> ConfigurationPage(
                                uiState,
                                scrollState,
                                viewportHeight
                            )
                        }
                    }
                    // Choosing the type goes to the next step, so there is nothing to press.
                    if (step != QuickConfigurationStep.Type) Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(
                            space = 32.dp,
                            alignment = Alignment.CenterHorizontally
                        )
                    ) {
                        if (step == QuickConfigurationStep.Configuration) {
                            // Same style as the buttons of the configuration tasks sheet.
                            MeshOutlinedButton(
                                enabled = canRetry,
                                onClick = onRetryPressed,
                                buttonIcon = Icons.Outlined.Refresh,
                                buttonIconTint = warningColor.takeIf { canRetry },
                                text = stringResource(R.string.label_retry),
                                textColor = if (canRetry) warningColor else Color.Unspecified,
                                border = BorderStroke(width = 1.dp, color = warningColor)
                                    .takeIf { canRetry }
                                    ?: ButtonDefaults.outlinedButtonBorder(enabled = false)
                            )
                            MeshOutlinedButton(
                                onClick = onClose,
                                buttonIcon = if (isCompleted) Icons.Outlined.Check else Icons.Outlined.Cancel,
                                buttonIconTint = if (isCompleted) successColor else errorColor,
                                text = stringResource(
                                    if (isCompleted) R.string.label_completed else R.string.label_cancel
                                ),
                                textColor = if (isCompleted) successColor else errorColor,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isCompleted) successColor else errorColor
                                )
                            )
                        } else {
                            ButtonRow(
                                text = stringResource(R.string.label_back),
                                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                onClick = dropUnlessResumed {
                                    scope.launch {
                                        // A preset skips the models, so it is reviewed right after it
                                        // is selected.
                                        pagerState.requestScrollToPage(
                                            page = pagerState.currentPage -
                                                    if (currentStep == QuickConfigurationStep.Review) 2 else 1
                                        )
                                    }
                                }
                            )
                            val isReview = currentStep == QuickConfigurationStep.Review
                            ButtonRow(
                                text = stringResource(if (isReview) R.string.action_apply else R.string.label_next),
                                icon = if (isReview) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.ArrowForward,
                                iconAtEnd = !isReview,
                                color = successColor.takeIf { isReview },
                                enabled = canProceed,
                                onClick = dropUnlessResumed {
                                    // The tasks are created and executed when the last page is shown.
                                    // A preset is reviewed first, and has no models to select.
                                    val isPreset = uiState.mode == QuickConfigurationMode.Preset
                                    val pages = when (currentStep) {
                                        QuickConfigurationStep.Selection -> if (isPreset) 2 else 1
                                        QuickConfigurationStep.Models -> 2
                                        else -> 1
                                    }
                                    if (currentStep == QuickConfigurationStep.Models || isReview) {
                                        onApplyPressed()
                                    }
                                    scope.launch {
                                        pagerState.requestScrollToPage(page = pagerState.currentPage + pages)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.ButtonRow(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconAtEnd: Boolean = false,
    color: Color? = null,
) {
    OutlinedButton(
        modifier = Modifier
            .widthIn(min = 80.dp)
            .weight(weight = 1f),
        enabled = enabled,
        onClick = onClick,
        colors = if (color != null) ButtonDefaults.outlinedButtonColors(contentColor = color)
        else ButtonDefaults.outlinedButtonColors(),
        border = if (color != null && enabled) BorderStroke(width = 1.dp, color = color)
        else ButtonDefaults.outlinedButtonBorder(enabled = enabled)
    ) {
        if (!iconAtEnd) {
            Icon(imageVector = icon, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = text)
        if (iconAtEnd) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(imageVector = icon, contentDescription = null)
        }
    }
}

@Composable
private fun SelectionPage(
    uiState: QuickConfigurationUiState,
    onPresetSelected: (NodePreset) -> Unit,
    onPresetSourceChanged: (PresetSource) -> Unit,
    onSourceNodeSelected: (Node) -> Unit,
    onKeyToggled: (ApplicationKey) -> Unit,
    onGroupToggled: (Group) -> Unit,
    onFixedGroupToggled: (FixedGroupAddress) -> Unit,
    onAllFixedGroupsToggled: () -> Unit,
    onPublishKeySelected: (ApplicationKey) -> Unit,
    onDestinationSelected: (PublicationAddress) -> Unit,
    onTtlChanged: (Int) -> Unit,
    onPeriodChanged: (PublishPeriod) -> Unit,
    onCredentialsChanged: (Credentials) -> Unit,
    onRetransmitChanged: (Retransmit) -> Unit,
    onAllKeysToggled: () -> Unit,
    onAllGroupsToggled: () -> Unit,
    onAddKeyClicked: () -> Unit,
    onAddGroupClicked: () -> Unit,
) {
    var presetSort by rememberSaveable { mutableStateOf(ListSort.Modified) }
    when (uiState.mode) {
        QuickConfigurationMode.Preset -> {
            PresetSourceSelector(
                modifier = Modifier.fillMaxWidth(),
                source = uiState.presetSource,
                onSourceChanged = onPresetSourceChanged
            )
            when (uiState.presetSource) {
                PresetSource.Saved -> {
                    val hasDefaults = uiState.defaultPresets.isNotEmpty()
                    // The sections are named only when there are presets that come with the app.
                    if (hasDefaults) {
                        SectionTitle(title = stringResource(R.string.label_default_presets))
                        uiState.defaultPresets.forEach { preset ->
                            PresetRow(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = preset.name,
                                subtitle = null,
                                elements = preset.elementCount,
                                models = preset.modelCount,
                                selected = preset.id == uiState.selectedPreset?.id,
                                onClick = { onPresetSelected(preset) }
                            )
                        }
                        SortableSectionTitle(
                            title = stringResource(R.string.label_user_presets),
                            sort = presetSort,
                            onSortChanged = { presetSort = it }
                        )
                    }
                    if (uiState.presets.isEmpty() && !hasDefaults) {
                        MeshNoItemsAvailable(
                            modifier = Modifier.fillMaxWidth(),
                            imageVector = Icons.Outlined.BookmarkBorder,
                            title = stringResource(R.string.label_no_presets)
                        )
                    } else if (uiState.presets.isEmpty()) {
                        ElevatedCardItem(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            title = stringResource(R.string.label_no_presets),
                            subtitle = stringResource(R.string.label_no_user_presets_hint),
                            subtitlesMaxLines = 4
                        )
                    }
                    uiState.presets.sortedBy(presetSort).forEach { preset ->
                        PresetRow(
                            icon = Icons.Outlined.BookmarkBorder,
                            title = preset.name,
                            subtitle = null,
                            elements = preset.elementCount,
                            models = preset.modelCount,
                            selected = preset.id == uiState.selectedPreset?.id,
                            onClick = { onPresetSelected(preset) }
                        )
                    }
                }

                PresetSource.Nodes -> {
                    if (uiState.sourceNodes.isEmpty()) {
                        MeshNoItemsAvailable(
                            modifier = Modifier.fillMaxWidth(),
                            imageVector = Icons.Outlined.DeviceHub,
                            title = stringResource(R.string.label_no_nodes)
                        )
                    }
                    uiState.sourceNodes.forEach { node ->
                        val selected = node.uuid.toString() == uiState.selectedPreset?.id
                        MeshItem(
                            modifier = Modifier.fillMaxWidth(),
                            icon = {
                                if (selected) CircularIcon(imageVector = Icons.Outlined.Check)
                                else if (node.isLocalProvisioner) CircularIcon(imageVector = Icons.Outlined.PhoneAndroid)
                                else CircularIcon(painter = painterResource(R.drawable.ic_mesh))
                            },
                            title = node.name,
                            subtitle = if (node.isLocalProvisioner) {
                                stringResource(R.string.label_this_phone) + " · " +
                                        node.primaryUnicastAddress.address.toHexString(
                                            format = HexFormat {
                                                number.prefix = "0x"
                                                upperCase = true
                                            }
                                        )
                            } else node.primaryUnicastAddress.address.toHexString(
                                format = HexFormat {
                                    number.prefix = "Address: 0x"
                                    upperCase = true
                                }
                            ),
                            onClick = { onSourceNodeSelected(node) },
                            isSelected = selected
                        )
                    }
                }
            }
        }

        QuickConfigurationMode.Bind -> {
            SelectableHeader(
                title = stringResource(R.string.label_application_keys),
                allSelected = uiState.applicationKeys.isNotEmpty() &&
                        uiState.selectedKeys.size == uiState.applicationKeys.size,
                enabled = uiState.applicationKeys.isNotEmpty(),
                onSelectAllClicked = onAllKeysToggled,
                onAddClicked = onAddKeyClicked
            )
            if (uiState.applicationKeys.isEmpty()) NoKeys()
            uiState.applicationKeys.forEach { key ->
                key.Row(
                    onClick = { onKeyToggled(key) },
                    titleAction = {
                        Checkbox(
                            modifier = Modifier.padding(end = 16.dp),
                            checked = key in uiState.selectedKeys,
                            onCheckedChange = null
                        )
                    }
                )
            }
        }

        QuickConfigurationMode.Subscribe -> {
            SelectableHeader(
                title = stringResource(R.string.label_groups),
                allSelected = uiState.groups.isNotEmpty() &&
                        uiState.selectedGroups.size == uiState.groups.size,
                enabled = uiState.groups.isNotEmpty(),
                onSelectAllClicked = onAllGroupsToggled,
                onAddClicked = onAddGroupClicked
            )
            if (uiState.groups.isEmpty()) NoGroups()
            uiState.groups.forEach { group ->
                GroupRow(group = group, onClick = { onGroupToggled(group) }) {
                    Checkbox(
                        modifier = Modifier.padding(end = 16.dp),
                        checked = group in uiState.selectedGroups,
                        onCheckedChange = null
                    )
                }
            }
            SelectableHeader(
                title = stringResource(R.string.label_fixed_groups),
                allSelected = uiState.selectedFixedGroups.size == uiState.fixedGroups.size,
                enabled = uiState.fixedGroups.isNotEmpty(),
                onSelectAllClicked = onAllFixedGroupsToggled,
                showAdd = false
            )
            uiState.fixedGroups.forEach { address ->
                ElevatedCardItem(
                    imageVector = Icons.Outlined.GroupWork,
                    title = address.name(),
                    subtitle = "0x${address.address.toHexString(HexFormat.UpperCase)}",
                    onClick = { onFixedGroupToggled(address) },
                    titleAction = {
                        Checkbox(
                            modifier = Modifier.padding(end = 16.dp),
                            checked = address in uiState.selectedFixedGroups,
                            onCheckedChange = null
                        )
                    }
                )
            }
        }

        QuickConfigurationMode.Publish -> {
            SelectableHeader(
                title = stringResource(R.string.label_application_key),
                allSelected = false,
                enabled = false,
                onSelectAllClicked = {},
                onAddClicked = onAddKeyClicked
            )
            if (uiState.applicationKeys.isEmpty()) NoKeys()
            // The shared publication controls add their own horizontal padding.
            Box(modifier = Modifier.widenBy(32.dp)) {
                ApplicationKeys(
                    keys = uiState.applicationKeys,
                    selectedKeyIndex = uiState.publishKey?.index?.toInt() ?: -1,
                    onApplicationKeySelected = { index ->
                        uiState.applicationKeys
                            .firstOrNull { it.index.toInt() == index }
                            ?.let(onPublishKeySelected)
                    }
                )
            }
            SectionTitle(title = stringResource(R.string.label_destination))
            // The shared publication controls add their own horizontal padding.
            Column(
                modifier = Modifier.widenBy(32.dp),
                verticalArrangement = Arrangement.spacedBy(space = 8.dp)
            ) {
                Destination(
                    network = uiState.node?.network,
                    destination = uiState.destination,
                    onDestinationSelected = onDestinationSelected
                )
                Ttl(ttl = uiState.ttl, onTtlChanged = onTtlChanged)
                PeriodicPublishingInterval(
                    publishPeriod = uiState.period,
                    onPeriodChanged = onPeriodChanged
                )
                FriendshipCredential(
                    credentials = uiState.credentials,
                    onCredentialsChanged = onCredentialsChanged
                )
                RetransmissionCountAndInterval(
                    retransmit = uiState.retransmit,
                    onRetransmitChanged = onRetransmitChanged
                )
            }
        }
    }
}

@Composable
private fun ModelsPage(
    uiState: QuickConfigurationUiState,
    onModelToggled: (Model) -> Unit,
    onAllModelsToggled: () -> Unit,
) {
    val models = uiState.models
    SelectableHeader(
        title = stringResource(R.string.label_models),
        allSelected = models.isNotEmpty() && uiState.selectedModels.size == models.size,
        enabled = models.isNotEmpty(),
        onSelectAllClicked = onAllModelsToggled
    )
    if (models.isEmpty()) {
        MeshNoItemsAvailable(
            modifier = Modifier.fillMaxWidth(),
            imageVector = Icons.Outlined.Widgets,
            title = stringResource(R.string.label_no_models)
        )
        return
    }
    models.forEach { model ->
        ElevatedCardItem(
            imageVector = Icons.Outlined.Widgets,
            title = model.name(),
            subtitle = model.parentElement?.let {
                val name = it.name ?: stringResource(R.string.label_element, it.index + 1)
                stringResource(
                    R.string.label_element_with_address,
                    name,
                    "0x${it.unicastAddress.address.toHexString(HexFormat.UpperCase)}"
                )
            },
            onClick = { onModelToggled(model) },
            titleAction = {
                Checkbox(
                    modifier = Modifier.padding(end = 16.dp),
                    checked = model in uiState.selectedModels,
                    onCheckedChange = null
                )
            }
        )
    }
}

@Composable
private fun ConfigurationPage(
    uiState: QuickConfigurationUiState,
    scrollState: ScrollState,
    viewportHeight: Int,
) {
    // The list follows the task being executed until the user scrolls it, and again after a retry.
    var followTasks by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(scrollState) {
        scrollState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) followTasks = false
        }
    }
    LaunchedEffect(uiState.tasks.all { it.status == TaskStatus.Idle }) {
        if (uiState.tasks.all { it.status == TaskStatus.Idle }) followTasks = true
    }
    // The vertical range of each task in the scrolled content.
    val bounds = remember { mutableStateMapOf<Int, ClosedFloatingPointRange<Float>>() }
    val runningIndex = uiState.tasks.indexOfFirst { it.status == TaskStatus.InProgress }
    LaunchedEffect(runningIndex, followTasks, bounds[runningIndex]) {
        val running = bounds[runningIndex]
        if (!followTasks || running == null) return@LaunchedEffect
        fun isVisible(range: ClosedFloatingPointRange<Float>) =
            range.start >= scrollState.value &&
                    range.endInclusive <= scrollState.value + viewportHeight
        if (isVisible(running)) return@LaunchedEffect
        // The list is only scrolled once all the tasks that are visible have completed.
        val visibleTasksCompleted = uiState.tasks.indices.all { index ->
            val range = bounds[index]
            range == null || !isVisible(range) ||
                    uiState.tasks[index].status.let { it != TaskStatus.Idle && it != TaskStatus.InProgress }
        }
        if (visibleTasksCompleted) scrollState.animateScrollTo(value = running.start.roundToInt())
    }
    SectionTitle(title = stringResource(R.string.label_configuration))
    uiState.presetWarnings.forEach {
        ElevatedCardItem(
            imageVector = it.subject.icon(),
            imageTint = warningColor,
            title = it.message
        )
    }
    if (uiState.nothingToConfigure && uiState.mode == QuickConfigurationMode.Preset) {
        ElevatedCardItem(
            imageVector = Icons.Outlined.Check,
            title = stringResource(R.string.label_preset_no_configuration_required),
            subtitle = stringResource(R.string.label_no_configuration_required),
            subtitleTextColor = successColor
        )
        return
    }
    if (uiState.nothingToConfigure) {
        // Everything that was selected is already configured on the node.
        uiState.alreadyConfigured.forEach {
            ElevatedCardItem(
                imageVector = when (it.mode) {
                    QuickConfigurationMode.Subscribe -> Icons.Outlined.GroupWork
                    else -> Icons.Outlined.AddLink
                },
                title = when (it.mode) {
                    QuickConfigurationMode.Subscribe -> stringResource(
                        R.string.label_model_already_subscribed, it.modelName, it.itemName
                    )

                    else -> stringResource(
                        R.string.label_key_already_bound, it.itemName, it.modelName
                    )
                },
                subtitle = stringResource(R.string.label_no_configuration_required),
                subtitleTextColor = successColor
            )
        }
        return
    }
    uiState.tasks.forEachIndexed { index, task ->
        ElevatedCardItem(
            modifier = Modifier.onGloballyPositioned {
                val top = it.positionInParent().y
                bounds[index] = top..(top + it.size.height)
            },
            imageVector = task.icon,
            title = task.label,
            subtitle = task.status.description(),
            subtitleTextColor = task.status.color()
        )
    }
}

/** Segmented buttons to choose between the saved presets and the configuration of other nodes. */
@Composable
private fun PresetSourceSelector(
    source: PresetSource,
    onSourceChanged: (PresetSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        PresetSource.entries.forEachIndexed { index, entry ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = PresetSource.entries.size
                ),
                onClick = { onSourceChanged(entry) },
                selected = entry == source,
                label = {
                    Text(
                        text = stringResource(
                            when (entry) {
                                PresetSource.Saved -> R.string.label_presets
                                PresetSource.Nodes -> R.string.label_apply_from_nodes
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

/** A saved preset or a node that can be selected, with how many elements and models it has. */
@Composable
private fun PresetRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    elements: Int,
    models: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val summary = presetSummary(elements = elements, models = models)
    ElevatedCardItem(
        imageVector = icon,
        title = title,
        subtitle = if (subtitle == null) summary else "$subtitle\n$summary",
        onClick = onClick,
        titleAction = {
            RadioButton(
                modifier = Modifier.padding(end = 16.dp),
                selected = selected,
                onClick = null
            )
        }
    )
}

/** How many elements and models a preset has. */
@Composable
private fun presetSummary(elements: Int, models: Int) = stringResource(
    R.string.label_preset_summary,
    pluralStringResource(R.plurals.label_preset_count_elements, elements, elements),
    pluralStringResource(R.plurals.label_preset_count_models, models, models)
)

/**
 * The page that tells what applying the selected preset does, before anything is sent: the keys
 * and the groups it needs. The user can allocate a group range here if the provisioner has none.
 */
@Composable
private fun ReviewPage(
    uiState: QuickConfigurationUiState,
    onAllocateRangeClicked: () -> Unit,
) {
    val preset = uiState.selectedPreset ?: return
    val node = uiState.node
    val placement = uiState.presetGroups
    SectionTitle(title = stringResource(R.string.label_preset))
    ElevatedCardItem(
        imageVector = QuickConfigurationMode.Preset.icon(),
        title = preset.name,
        subtitle = presetSummary(elements = preset.elementCount, models = preset.modelCount)
    )
    if (preset.node.appKeys.isNotEmpty()) {
        SectionTitle(title = stringResource(R.string.label_application_keys))
        preset.node.appKeys.forEach { nodeKey ->
            val key = uiState.applicationKeys.firstOrNull { it.index == nodeKey.index }
            ElevatedCardItem(
                colors = if (key == null) CardDefaults.outlinedCardColors(
                    containerColor = warningColor.copy(alpha = 0.12f)
                ) else CardDefaults.outlinedCardColors(),
                imageVector = Icons.Outlined.AddLink,
                imageTint = if (key == null) warningColor else MaterialTheme.colorScheme.primary,
                title = key?.name ?: stringResource(
                    R.string.label_key_missing,
                    nodeKey.index.toInt()
                ),
                subtitle = key?.let {
                    stringResource(
                        if (node?.knows(it) == true) R.string.label_key_on_node
                        else R.string.label_key_sent_to_node
                    )
                }
            )
        }
    }
    if (placement == null || placement.groups.isEmpty()) return
    val provisioner = placement.provisioner?.name.orEmpty()
    SectionTitle(title = stringResource(R.string.label_groups))
    placement.groups.forEach { placed ->
        val network = node?.network
        val address = placed.address.address.toHexString(HexFormat.UpperCase)
        when (placed.action) {
            PresetGroupAction.Existing -> ElevatedCardItem(
                imageVector = Icons.Outlined.GroupWork,
                title = network?.groups?.firstOrNull { it.address == placed.address }?.name ?: address,
                subtitle = stringResource(R.string.label_group_exists, address)
            )

            PresetGroupAction.Create -> ElevatedCardItem(
                imageVector = Icons.Outlined.GroupWork,
                title = address,
                subtitle = when {
                    !placement.hasRange ->
                        stringResource(R.string.label_group_created_no_range, address, provisioner)

                    else -> stringResource(R.string.label_group_created, address)
                },
                subtitlesMaxLines = 3
            )
        }
    }
    placement.suggestedRange?.let { range ->
        ElevatedCardItem(
            imageVector = Icons.Outlined.GroupWork,
            title = stringResource(R.string.label_suggested_range, range.format()),
            supportingText = stringResource(
                R.string.label_suggested_range_rationale,
                range.high.toInt() - range.low.toInt() + 1,
                provisioner
            ),
            body = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    MeshOutlinedButton(
                        buttonIcon = Icons.Outlined.Add,
                        text = stringResource(R.string.action_allocate_range),
                        onClick = onAllocateRangeClicked
                    )
                }
            }
        )
    }
}

/** A group range as it is shown to the user, for example 0xC000 to 0xC0FF. */
private fun GroupRange.format() =
    "0x${low.toHexString(HexFormat.UpperCase)} to 0x${high.toHexString(HexFormat.UpperCase)}"

/** The first page, where the type of the configuration to apply is chosen. */
@Composable
private fun TypePage(onSelected: (QuickConfigurationMode) -> Unit) {
    QuickConfigurationMode.entries.forEach { mode ->
        ElevatedCardItem(
            imageVector = mode.icon(),
            title = stringResource(mode.label()),
            supportingText = stringResource(mode.description()),
            body = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    MeshOutlinedButton(
                        buttonIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                        text = stringResource(R.string.action_continue),
                        onClick = { onSelected(mode) }
                    )
                }
            }
        )
    }
}

/** The icon used for the same thing elsewhere in the app. */
private fun PresetWarningSubject.icon(): ImageVector = when (this) {
    PresetWarningSubject.Element -> Icons.Outlined.DeviceHub
    PresetWarningSubject.Model -> Icons.Outlined.Widgets
    PresetWarningSubject.ApplicationKey, PresetWarningSubject.NetworkKey -> Icons.Outlined.AddLink
    PresetWarningSubject.Group -> Icons.Outlined.GroupWork
}

private fun QuickConfigurationMode.icon(): ImageVector = when (this) {
    QuickConfigurationMode.Bind -> Icons.Outlined.AddLink
    QuickConfigurationMode.Subscribe -> Icons.Outlined.GroupWork
    QuickConfigurationMode.Publish -> Icons.Outlined.Publish
    QuickConfigurationMode.Preset -> Icons.Outlined.Bookmarks
}

private fun QuickConfigurationMode.label(): Int = when (this) {
    QuickConfigurationMode.Bind -> R.string.label_bind
    QuickConfigurationMode.Subscribe -> R.string.label_subscribe
    QuickConfigurationMode.Publish -> R.string.label_publish
    QuickConfigurationMode.Preset -> R.string.label_presets
}

private fun QuickConfigurationMode.description(): Int = when (this) {
    QuickConfigurationMode.Bind -> R.string.label_bind_app_keys_rationale
    QuickConfigurationMode.Subscribe -> R.string.label_subscribe_rationale
    QuickConfigurationMode.Publish -> R.string.label_set_publication_rationale
    QuickConfigurationMode.Preset -> R.string.label_preset_rationale
}

/** A section title with a button that selects or deselects all the items of the section. */
/**
 * Negative padding is not allowed, so the content is widened by [extra] and shifted to compensate.
 * It is used for the shared publication controls, which add their own horizontal padding.
 */
private fun Modifier.widenBy(extra: androidx.compose.ui.unit.Dp) =
    layout { measurable, constraints ->
        val px = extra.roundToPx()
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = constraints.maxWidth + px,
                maxWidth = constraints.maxWidth + px
            )
        )
        layout(constraints.maxWidth, placeable.height) { placeable.place(x = -px / 2, y = 0) }
    }

@Composable
private fun SelectableHeader(
    title: String,
    allSelected: Boolean,
    enabled: Boolean,
    onSelectAllClicked: () -> Unit,
    showAdd: Boolean = true,
    showSelectAll: Boolean = true,
    onAddClicked: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(modifier = Modifier.weight(weight = 1f), title = title)
        // The add icon is shown on all the headers that can add something, and is disabled where
        // adding doesn't apply to the mode, so the header doesn't change between the modes.
        if (showAdd) MeshIconButton(
            buttonIcon = Icons.Outlined.Add,
            onClick = { onAddClicked?.invoke() },
            enabled = onAddClicked != null
        )
        if (showSelectAll) MeshIconButton(
            buttonIcon = when (allSelected) {
                true -> Icons.Outlined.CheckBox
                false -> Icons.Outlined.CheckBoxOutlineBlank
            },
            onClick = onSelectAllClicked,
            enabled = enabled
        )
    }
}

@Composable
private fun GroupRow(
    group: Group,
    onClick: () -> Unit,
    titleAction: @Composable () -> Unit,
) {
    ElevatedCardItem(
        imageVector = Icons.Outlined.GroupWork,
        title = group.name,
        subtitle = "0x${group.address.address.toHexString(HexFormat.UpperCase)}",
        onClick = onClick,
        titleAction = titleAction
    )
}

@Composable
private fun NoKeys() = MeshNoItemsAvailable(
    modifier = Modifier.fillMaxWidth(),
    imageVector = Icons.Outlined.AddLink,
    title = stringResource(R.string.label_no_application_keys)
)

@Composable
private fun NoGroups() = MeshNoItemsAvailable(
    modifier = Modifier.fillMaxWidth(),
    imageVector = Icons.Outlined.GroupWork,
    title = stringResource(R.string.label_no_groups)
)
