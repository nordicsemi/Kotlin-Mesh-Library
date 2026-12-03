package no.nordicsemi.android.nrfmesh.core.data.preset

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi

/**
 * Keeps the files of the presets in `Documents/nRF Mesh/presets`, outside of the private storage
 * of the app, so they can be found with a file manager or over USB and survive the app being
 * cleared. It needs no permission as the files are created by the app.
 *
 * Android 11 and older only let an app see the files it has created itself, so after the app has
 * been reinstalled the presets of the previous installation are not listed.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class MediaStorePresetStorage(private val resolver: ContentResolver) : PresetStorage {

    private val collection: Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    override fun ids() = query { cursor, nameColumn, _ ->
        cursor.getString(nameColumn).removeSuffix(".$EXTENSION")
    }

    override fun files() = query { cursor, nameColumn, idColumn ->
        val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
        PresetFile(
            id = cursor.getString(nameColumn).removeSuffix(".$EXTENSION"),
            savedAt = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)) * 1000
        ) { resolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
    }

    override fun read(id: String) = uri(id)?.let { uri ->
        resolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
    }

    override fun savedAt(id: String) = query { cursor, nameColumn, _ ->
        cursor.getString(nameColumn) to cursor.getLong(
            cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        ) * 1000
    }.firstOrNull { it.first == "$id.$EXTENSION" }?.second ?: 0L

    override fun write(id: String, content: String) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$id.$EXTENSION")
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE)
            put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_PATH)
            // Hidden from the others until the whole file is written.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(collection, values)) { "Unable to save the preset" }
        try {
            checkNotNull(resolver.openOutputStream(uri, "w")) { "Unable to save the preset" }
                .use { it.write(content.encodeToByteArray()) }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    override fun delete(id: String) = uri(id)?.let { resolver.delete(it, null, null) > 0 } ?: false

    private fun uri(id: String) = query { cursor, nameColumn, idColumn ->
        cursor.getString(nameColumn) to ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
    }.firstOrNull { it.first == "$id.$EXTENSION" }?.second

    private fun <T> query(map: (android.database.Cursor, Int, Int) -> T): List<T> {
        val result = mutableListOf<T>()
        resolver.query(
            collection,
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_ADDED
            ),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
            arrayOf(RELATIVE_PATH, "%.$EXTENSION"),
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) result += map(cursor, nameColumn, idColumn)
        }
        return result
    }

    private companion object {
        const val EXTENSION = "json"
        const val MIME_TYPE = "application/json"
        const val RELATIVE_PATH = "Documents/nRF Mesh/presets/"
    }
}
