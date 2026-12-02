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
 */
data class NodePreset(val id: String, val node: Node) {

    /** Name of the preset. */
    val name: String
        get() = node.name

    /** Number of models with a binding, subscription or publication. */
    val configuredModels: Int
        get() = node.elements.sumOf { element ->
            element.models.count { it.bind.isNotEmpty() || it.subscribe.isNotEmpty() || it.publish != null }
        }
}
