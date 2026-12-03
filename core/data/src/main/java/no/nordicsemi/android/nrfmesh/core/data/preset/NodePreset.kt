package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.Node

/**
 * The configuration of a node saved as a preset that can be applied to any other node, in any
 * network.
 *
 * A preset is a node of the Mesh Configuration Database without its device key, so it can be read
 * by anything that reads the database. Only the configuration of the node is used when a preset is
 * applied. Keys are matched by their indexes, elements by their position and models by their model
 * identifiers.
 *
 * @property id    Identifier of the preset, which is the name of its file.
 * @property node  The node the preset was saved from. It does not belong to a network.
 * @property savedAt  When the preset was saved, in milliseconds since the epoch, or 0 if unknown.
 * @property isDefault  True for the presets that come with the app, which cannot be changed.
 */
data class NodePreset(
    val id: String,
    val node: Node,
    val savedAt: Long = 0L,
    val isDefault: Boolean = false,
) {

    /** Name of the preset. */
    val name: String
        get() = node.name

    /** Number of elements in the preset. */
    val elementCount: Int
        get() = node.elements.size

    /** Number of models in all the elements of the preset. */
    val modelCount: Int
        get() = node.elements.sumOf { it.models.size }
}
