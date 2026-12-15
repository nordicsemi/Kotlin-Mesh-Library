package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Application Keys of a preset that the network does not have are created when it is applied. */
class PresetKeysTest {

    private val network: MeshNetwork = testNetwork()
    private val preset = NodePreset(
        id = "Mesh Light",
        node = NodeConfiguration.decode(
            DefaultPresets.json(name = DefaultPresets.LIGHT, group = GroupAddress(0xC000))
        )
    )

    @Test
    fun missingKeyIsCreatedWithTheIndexOfThePresetAndBoundToANetworkKey() {
        assertTrue(network.applicationKeys.none { it.index == 1.toUShort() })
        val created = preset.createApplicationKeys(network)
        val key = created.single()
        assertEquals(1.toUShort(), key.index)
        assertEquals("Application Key 2", key.name)
        assertEquals(network.networkKeys.first().index, key.boundNetworkKey?.index)
        assertTrue(network.applicationKeys.any { it.index == key.index })
    }

    @Test
    fun existingKeyIsNotCreatedAgain() {
        preset.createApplicationKeys(network)
        assertTrue(preset.createApplicationKeys(network).isEmpty())
    }
}
