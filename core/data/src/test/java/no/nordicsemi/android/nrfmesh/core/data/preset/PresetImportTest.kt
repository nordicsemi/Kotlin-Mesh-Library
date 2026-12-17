package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PresetImportTest {
    private val directory = File.createTempFile("presets", "").apply { delete() }
    private val store = NodePresetStore(directory = File(directory, "presets"))
    private val shared = store.export(testNetwork().nodes.first { it.elements.any { e -> e.models.isNotEmpty() } })

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun aSharedPresetCanBeImported() {
        val result = assertIs<PresetImport.Valid>(store.parse(shared))
        assertTrue(result.preset.modelCount > 0)
    }

    @Test
    fun theDatabaseOfANetworkIsNotAPreset() {
        val network = """{"${'$'}schema":"x","meshUUID":"A","meshName":"Mesh","nodes":[]}"""
        assertEquals(PresetImport.Network, store.parse(network))
    }

    @Test
    fun aNodeWithoutModelsIsNotAPreset() {
        val empty = JsonObject(
            Json.parseToJsonElement(shared).jsonObject.toMutableMap().apply {
                put("elements", JsonArray(getValue("elements").jsonArray.map { element ->
                    JsonObject(element.jsonObject + ("models" to JsonArray(emptyList())))
                }))
            }
        )
        assertEquals(PresetImport.NoModels, store.parse(empty.toString()))
    }

    @Test
    fun anythingElseIsNotAPreset() {
        listOf("", "not json", "[]", "{}", """{"name":"x"}""").forEach {
            assertEquals(PresetImport.NotAPreset, store.parse(it), it)
        }
    }

    @Test
    fun anImportedPresetIsSavedAndNeverReplacesAnother() {
        val valid = assertIs<PresetImport.Valid>(store.parse(shared))
        val first = store.import(valid)
        val second = store.import(valid)
        assertEquals(setOf(first.id, second.id).size, 2)
        assertEquals(2, store.presets().size)
    }
}
