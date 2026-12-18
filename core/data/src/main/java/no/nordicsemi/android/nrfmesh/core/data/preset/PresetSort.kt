package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.android.nrfmesh.core.ui.ListSort

/**
 * The presets in the given [sort] order: by name, ignoring the case, or the most recently saved
 * first. Presets with the same name or time keep their order by the other criterion.
 */
fun List<NodePreset>.sortedBy(sort: ListSort): List<NodePreset> = when (sort) {
    ListSort.Name -> sortedWith(compareBy<NodePreset> { it.name.lowercase() }.thenByDescending { it.savedAt })
    ListSort.Modified -> sortedWith(compareByDescending<NodePreset> { it.savedAt }.thenBy { it.name.lowercase() })
}
