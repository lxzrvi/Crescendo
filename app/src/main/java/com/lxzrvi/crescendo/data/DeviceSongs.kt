package com.lxzrvi.crescendo.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The music files already on the phone. */
object DeviceSongs {
    private const val PREFIX = "device-"

    @Volatile var app: Context? = null
        private set
    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set

    val permission: String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    fun init(context: Context) { app = context.applicationContext }

    fun allowed(context: Context) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun owns(id: String) = id.startsWith(PREFIX)

    fun uri(id: String): Uri =
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.removePrefix(PREFIX).toLong())

    suspend fun load(context: Context) {
        init(context)
        if (!allowed(context)) return
        tracks = withContext(Dispatchers.IO) {
            runCatching {
                val found = mutableListOf<Track>()
                val wanted = arrayOf(
                    MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
                )
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, wanted,
                    MediaStore.Audio.Media.IS_MUSIC + " != 0", null, MediaStore.Audio.Media.TITLE + " COLLATE NOCASE",
                )?.use { c ->
                    while (c.moveToNext()) {
                        val art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), c.getLong(4))
                        found += Track(
                            id = PREFIX + c.getLong(0),
                            title = c.getString(1) ?: "Unknown",
                            artist = c.getString(2)?.takeIf { it != "<unknown>" } ?: "Unknown artist",
                            album = c.getString(3),
                            thumbnail = art.toString(),
                            durationSeconds = (c.getLong(5) / 1000).toInt(),
                        )
                    }
                }
                found
            }.getOrDefault(emptyList())
        }
    }
}
