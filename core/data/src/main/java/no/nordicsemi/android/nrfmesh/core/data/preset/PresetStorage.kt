package no.nordicsemi.android.nrfmesh.core.data.preset

import java.io.File

/**
 * Where the files of the presets are kept. A file is identified by its name without the extension.
 */
interface PresetStorage {

    /**
     * All the stored files with the time they were saved, so a storage can list them in one go
     * instead of looking each one up.
     */
    fun files(): List<PresetFile> = ids().map { PresetFile(it, savedAt(it)) { read(it) } }

    /** Ids of all the stored files. */
    fun ids(): List<String>

    /** The content of the file with the given [id], or null if there is no such file. */
    fun read(id: String): String?

    /** When the file with the given [id] was saved, in milliseconds since the epoch, or 0 if unknown. */
    fun savedAt(id: String): Long

    /** Writes a new file. The file must not exist. */
    fun write(id: String, content: String)

    /** Deletes the file with the given [id]. Returns true if there was such a file. */
    fun delete(id: String): Boolean
}

/** A stored file: its [id], when it was saved and a way to read its content. */
class PresetFile(val id: String, val savedAt: Long, val read: () -> String?)

/** Keeps the files of the presets in a directory. */
class DirectoryPresetStorage(private val directory: File) : PresetStorage {

    override fun ids() = directory.listFiles { file -> file.isFile && file.extension == EXTENSION }
        .orEmpty()
        .map { it.nameWithoutExtension }

    override fun read(id: String) = File(directory, "$id.$EXTENSION")
        .takeIf { it.isFile }
        ?.readText()

    override fun savedAt(id: String) = File(directory, "$id.$EXTENSION").lastModified()

    override fun write(id: String, content: String) {
        directory.mkdirs()
        val target = File(directory, "$id.$EXTENSION")
        // The file is written aside and moved, so a failure cannot leave a half written preset.
        val temp = File(directory, "${target.name}.tmp")
        temp.writeText(content)
        check(temp.renameTo(target)) { "Unable to save the preset" }
    }

    override fun delete(id: String) = File(directory, "$id.$EXTENSION").delete()

    internal companion object {
        const val EXTENSION = "json"
    }
}
