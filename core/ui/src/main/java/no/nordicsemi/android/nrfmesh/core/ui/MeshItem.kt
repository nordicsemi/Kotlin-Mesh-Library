package no.nordicsemi.android.nrfmesh.core.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun MeshItem(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
) {
    val colors = if (isSelected) CardDefaults.outlinedCardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) else CardDefaults.outlinedCardColors()
    // The card has no long click, so a card that can be long clicked handles both clicks itself.
    val card: @Composable ColumnScope.() -> Unit = {
        MeshItemContent(icon = icon, title = title, subtitle = subtitle)
    }
    if (onLongClick == null) {
        OutlinedCard(modifier = modifier, onClick = onClick, colors = colors, content = card)
    } else {
        OutlinedCard(
            modifier = modifier
                .clip(shape = CardDefaults.outlinedShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            colors = colors,
            content = card
        )
    }
}

@Composable
private fun MeshItemContent(icon: @Composable () -> Unit, title: String, subtitle: String) {
    Row(
        modifier = Modifier.height(height = 80.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.size(16.dp))
        icon()
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
