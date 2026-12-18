package no.nordicsemi.android.nrfmesh.core.data.preset

import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Node
import java.io.File

/**
 * Stores [NodePreset]s as JSON files, one file per preset, in a directory.
 *
 * A file holds a node of the Mesh Configuration Database without its device key, and is named after
 * the preset. A preset is never replaced: when the name is taken, a number is added to the name of
 * the new preset.
 *
 * A file that cannot be read is ignored, so one damaged file does not affect the other presets.
 *
 * @param storage   Where the files are kept.
 * @param defaults  Where further presets that come with the app are, if there are any. They are read
 *                  only. The Mesh Light and Mesh Control presets are not kept in files.
 */
class NodePresetStore(
    private val storage: PresetStorage,
    private val defaults: PresetStorage? = null,
) {

    /** Keeps the files in a [directory], which is created when the first preset is saved. */
    constructor(directory: File) : this(DirectoryPresetStorage(directory))

    /**
     * The presets that come with the app, sorted by name. Mesh Light and Mesh Control use the first
     * address of the group range of the provisioner of the [network], so they don't need to be
     * remapped.
     */
    fun defaultPresets(network: MeshNetwork? = null): List<NodePreset> = (
            DefaultPresets.create(group = DefaultPresets.groupOf(network = network)) +
                    defaults?.files().orEmpty().mapNotNull { file ->
                        decode("$DEFAULT_PREFIX${file.id}", 0L, file.read())?.copy(isDefault = true)
                    }
            ).sortedBy { it.name.lowercase() }

    /** The presets saved by the user, the most recently saved first. */
    fun presets(): List<NodePreset> = storage.files()
        .mapNotNull { file -> decode(file.id, file.savedAt, file.read()) }
        .sortedWith(compareByDescending<NodePreset> { it.savedAt }.thenBy { it.name.lowercase() })

    /** The preset with the given [id], or null. */
    fun preset(id: String): NodePreset? = read(id)

    /** The preset with the given [id], which is either one the user saved or one of the app. */
    fun find(id: String, network: MeshNetwork? = null): NodePreset? =
        if (id.startsWith(DEFAULT_PREFIX)) defaultPresets(network = network).firstOrNull { it.id == id }
        else preset(id)

    /**
     * Saves the configuration of the [node] as a new preset.
     *
     * @param node  Node to save.
     * @param name  Name of the preset. A number is added when it is already used.
     * @return the preset as it was saved.
     */
    fun save(node: Node, name: String = node.name): NodePreset {
        val taken = storage.ids().map { it.lowercase() }.toSet()
        val base = name.trim().ifBlank { node.name }
        var unique = base
        var number = 2
        while (unique.toFileName().lowercase() in taken) unique = "$base ${number++}"
        val id = unique.toFileName()
        storage.write(id, NodeConfiguration.encode(node = node, name = unique))
        return checkNotNull(read(id)) { "Unable to read the saved preset" }
    }

    /**
     * Tells whether the [text] of a file can be imported as a preset. Nothing is saved, so the
     * result can be shown before the user decides to [import] it.
     */
    fun parse(text: String): PresetImport = parsePreset(text)

    /** Saves a preset that was [parse]d, under its own name or a numbered one if it is taken. */
    fun import(preset: PresetImport.Valid): NodePreset = save(node = preset.preset.node)

    /** The configuration of the [node] as it is saved in a preset, which does not hold its device key. */
    fun export(node: Node): String = NodeConfiguration.encode(node)

    /**
     * The configuration of the [node] as a preset that is not saved, so it can be applied to
     * another node. Its id is the UUID of the node.
     */
    fun presetOf(node: Node): NodePreset =
        NodePreset(id = node.uuid.toString(), node = NodeConfiguration.decode(export(node)))

    /** Deletes the preset with the given [id]. Returns true if there was such a preset. */
    fun delete(id: String): Boolean = storage.delete(id)

    /** Deletes all the presets, including the ones that cannot be read. Returns how many were deleted. */
    fun clear(): Int = storage.ids().count { storage.delete(it) }

    private fun read(id: String) = decode(id, storage.savedAt(id), storage.read(id))

    private fun decode(id: String, savedAt: Long, content: String?) = runCatching {
        NodePreset(id = id, node = NodeConfiguration.decode(checkNotNull(content)), savedAt = savedAt)
    }.getOrNull()

    internal companion object {
        const val MAX_NAME_LENGTH = 80

        /** Tells the presets of the app apart from the saved ones, which may have the same name. */
        const val DEFAULT_PREFIX = "default:"

        /** A name that can be used for a file on any platform. */
        fun String.toFileName() = map { if (it.isLetterOrDigit() || it in " -_()") it else '_' }
            .joinToString("")
            .trim()
            .take(MAX_NAME_LENGTH)
            .trim()
            .ifBlank { "Preset" }
    }
}
