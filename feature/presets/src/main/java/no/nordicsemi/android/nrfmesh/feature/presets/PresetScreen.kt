package no.nordicsemi.android.nrfmesh.feature.presets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.ui.graphics.vector.ImageVector
import no.nordicsemi.android.nrfmesh.core.data.name
import no.nordicsemi.kotlin.mesh.core.model.SigModelId
import no.nordicsemi.kotlin.mesh.core.model.VendorModelId
import no.nordicsemi.kotlin.mesh.core.util.CompanyIdentifier
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePreset
import no.nordicsemi.android.nrfmesh.core.ui.BottomInsetSpacer
import no.nordicsemi.android.nrfmesh.core.ui.ElevatedCardItem
import no.nordicsemi.android.nrfmesh.core.ui.MeshNoItemsAvailable
import no.nordicsemi.android.nrfmesh.core.ui.SectionTitle
import no.nordicsemi.kotlin.mesh.core.model.AllNodes
import no.nordicsemi.kotlin.mesh.core.model.Feature
import no.nordicsemi.kotlin.mesh.core.model.FeatureState
import no.nordicsemi.kotlin.mesh.core.model.HasAddress
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import java.text.DateFormat
import java.util.Date

/**
 * Shows what a preset configures: the settings of the node, its keys and, for every element, what
 * its models are bound to, subscribe to and publish to.
 */
@Composable
fun PresetScreen(preset: NodePreset?) {
    if (preset == null) {
        MeshNoItemsAvailable(
            imageVector = Icons.Outlined.BookmarkBorder,
            title = stringResource(R.string.label_preset_not_found)
        )
        return
    }
    val node = preset.node
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        ElevatedCardItem(
            modifier = Modifier.padding(bottom = 8.dp),
            imageVector = Icons.Outlined.BookmarkBorder,
            title = preset.name,
            subtitle = if (preset.savedAt > 0L) {
                stringResource(
                    R.string.label_preset_saved_at,
                    DateFormat.getDateTimeInstance().format(Date(preset.savedAt))
                )
            } else stringResource(R.string.label_presets_default),
            supportingText = stringResource(
                R.string.label_presets_summary,
                pluralStringResource(R.plurals.label_presets_count_elements, preset.elementCount, preset.elementCount),
                pluralStringResource(R.plurals.label_presets_count_models, preset.modelCount, preset.modelCount)
            )
        )
        val settings = node.settingLines()
        if (settings.isNotEmpty()) {
            SectionTitle(title = stringResource(R.string.label_preset_settings))
            settings.forEach { (icon, title, value) ->
                ElevatedCardItem(
                    modifier = Modifier.padding(bottom = 8.dp),
                    imageVector = icon,
                    title = title,
                    subtitle = value
                )
            }
        }
        if (node.netKeys.isNotEmpty() || node.appKeys.isNotEmpty()) {
            SectionTitle(title = stringResource(R.string.label_preset_keys))
            if (node.netKeys.isNotEmpty()) ElevatedCardItem(
                modifier = Modifier.padding(bottom = 8.dp),
                imageVector = Icons.Outlined.VpnKey,
                title = stringResource(R.string.label_preset_network_keys),
                subtitle = node.netKeys.joinToString { it.index.toInt().toString() }
            )
            if (node.appKeys.isNotEmpty()) ElevatedCardItem(
                modifier = Modifier.padding(bottom = 8.dp),
                imageVector = Icons.Outlined.VpnKey,
                title = stringResource(R.string.label_preset_application_keys),
                subtitle = node.appKeys.joinToString { it.index.toInt().toString() }
            )
        }
        SectionTitle(title = stringResource(R.string.label_preset_elements))
        node.elements.forEachIndexed { index, element ->
            ElevatedCardItem(
                modifier = Modifier.padding(bottom = 8.dp),
                imageVector = Icons.Outlined.DeviceHub,
                title = element.name?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.label_preset_element, index + 1),
                subtitle = pluralStringResource(
                    R.plurals.label_presets_count_models, element.models.size, element.models.size
                )
            )
            element.models.forEach { model -> ModelItem(model = model) }
        }
        BottomInsetSpacer()
    }
}

@Composable
private fun ModelItem(model: Model) {
    val lines = model.configurationLines()
    ElevatedCardItem(
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        imageVector = Icons.Outlined.Widgets,
        title = model.name(),
        subtitle = when (val id = model.modelId) {
            is SigModelId -> stringResource(R.string.label_preset_sig)
            is VendorModelId -> CompanyIdentifier.name(id = id.companyIdentifier)
                ?: stringResource(R.string.label_preset_unknown_vendor)
        },
        supportingText = if (lines.isEmpty()) stringResource(R.string.label_preset_not_configured)
        else lines.joinToString(separator = "\n")
    )
}

/** The settings of the node that the preset has, as a title and a value. */
@Composable
private fun Node.settingLines(): List<Triple<ImageVector, String, String>> = buildList {
    defaultTTL?.let { add(Triple(Icons.Outlined.Timer, stringResource(R.string.label_preset_ttl), it.toString())) }
    secureNetworkBeacon?.let { add(Triple(Icons.Outlined.Security, stringResource(R.string.label_preset_beacon), enabled(it))) }
    networkTransmit?.let {
        add(Triple(Icons.Outlined.Lan, stringResource(R.string.label_preset_network_transmit),
                stringResource(R.string.label_preset_transmit, it.count, it.interval)))
    }
    features.relay?.state?.takeIf { it != FeatureState.Unsupported }?.let { state ->
        add(
            Triple(Icons.Rounded.Repeat, stringResource(R.string.label_preset_relay), buildString {
                append(enabled(state == FeatureState.Enabled))
                relayRetransmit?.takeIf { state == FeatureState.Enabled }?.let {
                    append(", ").append(stringResource(R.string.label_preset_transmit, it.count, it.interval))
                }
            })
        )
    }
    features.proxy.line(Icons.Outlined.Hub, stringResource(R.string.label_preset_proxy))?.let(::add)
    features.friend.line(Icons.Outlined.PeopleOutline, stringResource(R.string.label_preset_friend))?.let(::add)
}

@Composable
private fun Feature?.line(icon: ImageVector, title: String): Triple<ImageVector, String, String>? =
    this?.state?.takeIf { it != FeatureState.Unsupported }
        ?.let { Triple(icon, title, enabled(it == FeatureState.Enabled)) }

@Composable
private fun enabled(value: Boolean) =
    stringResource(if (value) R.string.label_preset_enabled else R.string.label_preset_disabled)

/** What the model is bound to, subscribes to and publishes to, one line each. */
@Composable
private fun Model.configurationLines(): List<String> = buildList {
    if (bind.isNotEmpty()) add(
        stringResource(R.string.label_preset_bound, bind.joinToString { it.toInt().toString() })
    )
    // Models of the primary element always subscribe to All Nodes, so it is not worth showing.
    subscribe.filterNot { it is AllNodes }.takeIf { it.isNotEmpty() }?.let { addresses ->
        add(stringResource(R.string.label_preset_subscribed, addresses.joinToString { it.hex() }))
    }
    publish?.takeUnless { it.isCanceled }?.let {
        add(stringResource(R.string.label_preset_publishes, it.address.hex(), it.index.toInt()))
    }
}

private fun HasAddress.hex() = address.toHexString(format = HexFormat.UpperCase)
