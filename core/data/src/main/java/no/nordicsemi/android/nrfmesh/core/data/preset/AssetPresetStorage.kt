package no.nordicsemi.android.nrfmesh.core.data.preset

import android.content.res.AssetManager

/**
 * The presets that come with the app, which are the JSON files in the [path] folder of its assets.
 * They are read only.
 */
class AssetPresetStorage(
    private val assets: AssetManager,
    private val path: String = "presets",
) : PresetStorage {

    override fun ids() = assets.list(path).orEmpty()
        .filter { it.endsWith(".json") }
        .map { it.removeSuffix(".json") }

    override fun read(id: String) = runCatching {
        assets.open("$path/$id.json").use { it.readBytes().decodeToString() }
    }.getOrNull()

    override fun savedAt(id: String) = 0L

    override fun write(id: String, content: String) =
        throw UnsupportedOperationException("The presets of the app cannot be changed")

    override fun delete(id: String) = false
}
