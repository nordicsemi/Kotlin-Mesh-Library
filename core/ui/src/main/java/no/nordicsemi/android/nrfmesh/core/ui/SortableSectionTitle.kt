package no.nordicsemi.android.nrfmesh.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/** How the items of a list are ordered. */
enum class ListSort {
    /** Alphabetically by name. */
    Name,

    /** The most recently modified first. */
    Modified
}

/**
 * A [SectionTitle] with a button at the end that opens a menu to choose how the items of the
 * section are [sort]ed. The [actions] are shown before the sort button, which is hidden when [showSort] is false.
 */
@Composable
fun SortableSectionTitle(
    modifier: Modifier = Modifier,
    title: String,
    sort: ListSort,
    onSortChanged: (ListSort) -> Unit,
    showSort: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(modifier = Modifier.weight(1f), title = title)
        actions()
        // The menu is anchored to the box, so it opens below the button.
        if (showSort) Box {
            IconButton(onClick = { expanded = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = stringResource(R.string.label_sort)
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ListSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(
                                    when (option) {
                                        ListSort.Name -> R.string.label_sort_name
                                        ListSort.Modified -> R.string.label_sort_modified
                                    }
                                )
                            )
                        },
                        trailingIcon = {
                            if (option == sort) {
                                Icon(imageVector = Icons.Outlined.Check, contentDescription = null)
                            }
                        },
                        onClick = {
                            expanded = false
                            onSortChanged(option)
                        }
                    )
                }
            }
        }
    }
}
