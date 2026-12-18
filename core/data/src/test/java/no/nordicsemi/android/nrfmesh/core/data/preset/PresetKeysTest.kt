package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Application Keys of a preset that the network does not have are created when it is applied. */
class PresetKeysTest {

    // The fixture has a key with the index of the preset, which is removed to leave it missing.
    private val network: MeshNetwork = testNetwork().also {
        it.removeApplicationKeyWithIndex(index = 0u, force = true)
    }
    private val preset = NodePreset(
        id = "Mesh Light",
        node = NodeConfiguration.decode(
            DefaultPresets.json(name = DefaultPresets.LIGHT, group = GroupAddress(0xC000))
        )
    )

    @Test
    fun missingKeyIsCreatedWithTheIndexOfThePresetAndBoundToANetworkKey() {
        assertTrue(network.applicationKeys.none { it.index == 0.toUShort() })
        val created = preset.createApplicationKeys(network)
        val key = created.single()
        assertEquals(0.toUShort(), key.index)
        assertEquals("Application Key 1", key.name)
        assertEquals(network.networkKeys.first().index, key.boundNetworkKey.index)
        assertTrue(network.applicationKeys.any { it.index == key.index })
    }

    @Test
    fun existingKeyIsNotCreatedAgain() {
        val _ = preset.createApplicationKeys(network)
        assertTrue(preset.createApplicationKeys(network).isEmpty())
    }
}
