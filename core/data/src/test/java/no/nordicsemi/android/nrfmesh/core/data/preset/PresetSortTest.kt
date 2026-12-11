package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.android.nrfmesh.core.ui.ListSort
import kotlin.test.Test
import kotlin.test.assertEquals

class PresetSortTest {

    private val node = NodeConfiguration.decode(DefaultPresets.json(DefaultPresets.LIGHT, DefaultPresets.groupOf(null)))
    private fun preset(name: String, savedAt: Long) =
        NodePreset(id = name, node = node.also { it.name = name }.let { NodeConfiguration.decode(NodeConfiguration.encode(it, name)) }, savedAt = savedAt)

    private val presets = listOf(preset("beta", 20), preset("Alpha", 10), preset("gamma", 30), preset("alpha", 40))

    @Test
    fun sortedByNameIgnoresTheCaseAndTheMostRecentComesFirstForTheSameName() {
        assertEquals(listOf("alpha", "Alpha", "beta", "gamma"), presets.sortedBy(ListSort.Name).map { it.id })
    }

    @Test
    fun sortedByModifiedHasTheMostRecentFirst() {
        assertEquals(listOf("alpha", "gamma", "beta", "Alpha"), presets.sortedBy(ListSort.Modified).map { it.id })
    }
}
