package no.nordicsemi.android.nrfmesh.feature.presets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.ui.BottomInsetSpacer
import no.nordicsemi.android.nrfmesh.core.ui.ElevatedCardItem
import no.nordicsemi.android.nrfmesh.core.ui.MeshAlertDialog
import no.nordicsemi.android.nrfmesh.core.ui.MeshNoItemsAvailable
import java.text.DateFormat
import java.util.Date

@Composable
fun PresetsScreen(
    presets: List<NodePreset>,
    refresh: () -> Unit,
    showClearDialog: Boolean,
    onClearConfirmed: () -> Unit,
    onClearDismissed: () -> Unit,
) {
    if (showClearDialog) {
        MeshAlertDialog(
            icon = Icons.Outlined.Delete,
            iconColor = Color.Red,
            title = stringResource(R.string.label_clear_presets),
            text = stringResource(R.string.label_clear_presets_rationale),
            onConfirmClick = onClearConfirmed,
            onDismissClick = onClearDismissed,
            onDismissRequest = onClearDismissed
        )
    }
    // The list may have changed since the screen was last shown.
    LaunchedEffect(Unit) { refresh() }
    if (presets.isEmpty()) {
        MeshNoItemsAvailable(
            modifier = Modifier.fillMaxSize(),
            imageVector = Icons.Outlined.Tune,
            title = stringResource(R.string.label_no_presets),
            rationale = stringResource(R.string.label_no_presets_rationale)
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(space = 8.dp)
    ) {
        presets.forEach { preset ->
            ElevatedCardItem(
                modifier = Modifier.padding(horizontal = 16.dp),
                imageVector = Icons.Outlined.Tune,
                title = preset.name,
                subtitle = buildString {
                    append(
                        stringResource(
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
                    if (preset.savedAt > 0L) {
                        append("\n")
                        append(
                            stringResource(
                                R.string.label_preset_saved_at,
                                DateFormat.getDateTimeInstance().format(Date(preset.savedAt))
                            )
                        )
                    }
                }
            )
        }
        BottomInsetSpacer()
    }
}
