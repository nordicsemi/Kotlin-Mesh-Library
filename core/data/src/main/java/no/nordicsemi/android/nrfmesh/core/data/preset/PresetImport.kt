package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import no.nordicsemi.kotlin.mesh.core.model.Node

/** What a file that is imported as a preset turned out to be. */
sealed interface PresetImport {

    /** A node that has models, so it can be saved as the [preset]. */
    data class Valid(val preset: NodePreset) : PresetImport

    /** The whole network and not a node, so it cannot be a preset. */
    data object Network : PresetImport

    /** A node that has no models, so there is nothing to apply. */
    data object NoModels : PresetImport

    /** Anything else, like a file that is not JSON or not a node. */
    data object NotAPreset : PresetImport
}

/**
 * Tells what the [text] of a file is. A preset is a single node of the Mesh Configuration Database,
 * whereas the database of a network holds the nodes together with the keys, groups and scenes.
 */
internal fun parsePreset(text: String): PresetImport {
    val root = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        ?: return PresetImport.NotAPreset
    // The top level of a network has these, whereas the one of a node does not.
    if (NETWORK_KEYS.any { it in root }) return PresetImport.Network
    if (NODE_KEYS.any { it !in root }) return PresetImport.NotAPreset
    val node: Node = runCatching { NodeConfiguration.decode(text) }.getOrNull()
        ?: return PresetImport.NotAPreset
    val preset = NodePreset(id = "", node = node)
    return if (preset.modelCount == 0) PresetImport.NoModels else PresetImport.Valid(preset)
}

private val NETWORK_KEYS = listOf("meshUUID", "\$schema", "nodes")
private val NODE_KEYS = listOf("UUID", "elements")
