package no.nordicsemi.android.nrfmesh.core.data.preset

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NodePresetStoreTest {
    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val store = NodePresetStore(directory = File(directory, "presets"))
    private val node = testNetwork().nodes.first()

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun emptyStoreHasNoPresets() = assertTrue(store.presets().isEmpty())

    @Test
    fun savedPresetIsStoredInItsOwnFileNamedAfterIt() {
        val preset = store.save(node = node, name = "Bedroom Light")
        assertEquals("Bedroom Light", preset.id)
        assertEquals("Bedroom Light", preset.name)
        assertTrue(File(directory, "presets/Bedroom Light.json").exists())
        assertEquals(listOf("Bedroom Light"), store.presets().map { it.name })
    }

    @Test
    fun presetHoldsTheNodeWithoutItsDeviceKey() {
        val preset = store.save(node = node)
        assertEquals(node.name, preset.name)
        assertEquals(node.uuid, preset.node.uuid)
        assertNull(preset.node.deviceKey)
        assertFalse(File(directory, "presets/${preset.id}.json").readText().contains("deviceKey"))
    }

    @Test
    fun aPresetIsNeverReplaced() {
        val first = store.save(node = node, name = "Light")
        val second = store.save(node = node, name = "light")
        val third = store.save(node = node, name = "Light")
        assertEquals(listOf("Light", "light 2", "Light 3"), listOf(first, second, third).map { it.name })
        assertEquals(3, store.presets().size)
    }

    @Test
    fun unsafeCharactersAreNotUsedInTheFileName() {
        val preset = store.save(node = node, name = "Kitchen/Lamp: \"A\"")
        assertEquals("Kitchen_Lamp_ _A_", preset.id)
        assertEquals("Kitchen/Lamp: \"A\"", store.preset(preset.id)?.name)
    }

    @Test
    fun deletedPresetIsGone() {
        val preset = store.save(node = node, name = "Light")
        assertTrue(store.delete(preset.id))
        assertNull(store.preset(preset.id))
        assertFalse(store.delete(preset.id))
    }

    @Test
    fun damagedFileIsIgnored() {
        val _ = store.save(node = node, name = "Light")
        File(directory, "presets/Broken.json").writeText("{ not json")
        assertEquals(listOf("Light"), store.presets().map { it.name })
    }

    @Test
    fun presetsAreListedNewestFirst() {
        listOf("Old", "Middle", "New").forEachIndexed { i, name ->
            val _ = store.save(node = node, name = name)
            File(directory, "presets/$name.json").setLastModified(1_000_000L + i * 60_000L)
        }
        assertEquals(listOf("New", "Middle", "Old"), store.presets().map { it.name })
    }

    @Test
    fun clearDeletesAllThePresets() {
        val _ = store.save(node = node, name = "One")
        val _ = store.save(node = node, name = "Two")
        File(directory, "presets/Broken.json").writeText("{ not json")
        assertEquals(3, store.clear())
        assertTrue(store.presets().isEmpty())
        assertEquals(0, store.clear())
    }

    @Test
    fun presetsOfTheAppAreSeparateAndReadOnly() {
        val defaults = File(directory, "defaults")
        val source = NodePresetStore(directory = defaults)
        val _ = source.save(node = node, name = "Beta")
        val _ = source.save(node = node, name = "Alpha")
        val withDefaults = NodePresetStore(DirectoryPresetStorage(File(directory, "presets")), DirectoryPresetStorage(defaults))
        val _ = withDefaults.save(node = node, name = "Alpha")
        // Mesh Light and Mesh Control are made by the app, so they come with the ones in the files.
        assertEquals(listOf("Alpha", "Beta", "Mesh Control", "Mesh Light"), withDefaults.defaultPresets().map { it.name })
        assertTrue(withDefaults.defaultPresets().all { it.isDefault && it.id.startsWith("default:") })
        // Saved presets are not mixed with them, and clearing does not touch them.
        assertEquals(listOf("Alpha"), withDefaults.presets().map { it.name })
        assertTrue(withDefaults.presets().none { it.isDefault })
        val _ = withDefaults.clear()
        assertEquals(4, withDefaults.defaultPresets().size)
    }

    @Test
    fun presetsOfTheAppAreValidAndShareTheGroupAndTheKey() {
        val store = NodePresetStore(storage = DirectoryPresetStorage(File(directory, "presets")))
        val defaults = store.defaultPresets().associateBy { it.name }
        assertEquals(setOf("Mesh Light", "Mesh Control"), defaults.keys)
        val models = defaults.values.flatMap { preset -> preset.node.elements.flatMap { it.models } }
        // Only Application Key 0 is used.
        assertTrue(models.flatMap { it.bind }.all { it.toInt() == 0 })
        assertTrue(models.mapNotNull { it.publish }.all { it.index.toInt() == 0 })
        // The fixture subscribes to the group the control publishes to.
        val subscribed = defaults.getValue("Mesh Light").node.elements.flatMap { it.models }
            .flatMap { it.subscribe }.map { it.address }.toSet()
        val published = defaults.getValue("Mesh Control").node.elements.flatMap { it.models }
            .mapNotNull { it.publish?.address?.address }.toSet()
        assertEquals(1, published.size)
        assertTrue(published.all { it in subscribed })
    }

    @Test
    fun anotherNodeCanBeUsedAsAPresetWithoutSavingIt() {
        val preset = store.presetOf(node)
        assertEquals(node.uuid.toString(), preset.id)
        assertEquals(node.name, preset.name)
        assertEquals(null, preset.node.deviceKey)
        assertEquals(node.elements.size, preset.elementCount)
        assertTrue(store.presets().isEmpty())
    }
}
