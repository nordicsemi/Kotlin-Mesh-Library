package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import no.nordicsemi.kotlin.mesh.core.model.Node

/**
 * Reads and writes the configuration of a node as a node of the Mesh Configuration Database, using
 * the serialization of the library.
 *
 * The device key is never written, so the JSON can be shared and can be read by anything that reads
 * the database.
 */
internal object NodeConfiguration {

    private const val DEVICE_KEY = "deviceKey"
    private const val NAME = "name"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true       // Encodes default values of properties.
        explicitNulls = false       // Avoids encoding null values, and accepts a missing device key.
        ignoreUnknownKeys = true    // Ignores the keys not available in the node model.
    }

    /**
     * Serializes the [node] without its device key.
     *
     * @param node  Node to serialize.
     * @param name  Name to give the node in the JSON, or null to keep its name.
     */
    fun encode(node: Node, name: String? = null): String {
        val element = json.encodeToJsonElement(Node.serializer(), node).jsonObject
        val configuration = JsonObject(
            element.filterKeys { it != DEVICE_KEY }
                .mapValues { (key, value) -> if (key == NAME && name != null) JsonPrimitive(name) else value }
        )
        return json.encodeToString(JsonElement.serializer(), configuration)
    }

    /**
     * Reads a node from JSON written by [encode], or any node of the database. The node does not
     * belong to a network.
     *
     * @throws IllegalArgumentException if the JSON is not a node.
     */
    fun decode(text: String): Node = try {
        json.decodeFromString(Node.serializer(), text)
    } catch (e: Exception) {
        throw IllegalArgumentException("Not a valid node", e)
    }
}
