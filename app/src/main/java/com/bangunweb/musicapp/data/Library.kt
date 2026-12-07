package com.bangunweb.musicapp.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Daftar lagu dari MediaStore dan file manual. Pemindaian berjalan di background thread. */
object Library {

    private val _songs = MutableStateFlow<List<Track>>(emptyList())
    val songs: StateFlow<List<Track>> = _songs.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val manual = mutableListOf<Track>()

    fun scan(context: Context) {
        if (_scanning.value) return
        _scanning.value = true
        val app = context.applicationContext
        Thread {
            val list = mutableListOf<Track>()
            try {
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.DURATION
                )
                app.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                    null,
                    "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
                )?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    while (c.moveToNext()) {
                        val id = c.getLong(idCol)
                        list.add(
                            Track(
                                id = id,
                                title = c.getString(titleCol) ?: "Tanpa judul",
                                artist = c.getString(artistCol) ?: "Artis tidak diketahui",
                                album = c.getString(albumCol) ?: "",
                                duration = c.getLong(durCol),
                                uri = android.content.ContentUris
                                    .withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                                    .toString()
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                // Izin belum ada atau MediaStore gagal. Daftar dibiarkan kosong, fallback manual tetap tersedia.
            }
            synchronized(manual) { list.addAll(manual) }
            _songs.value = list
            _scanning.value = false
        }.start()
    }

    /** Menambahkan file yang dipilih lewat SAF. URI disimpan dengan izin baca permanen jika didukung. */
    fun addManual(context: Context, uris: List<Uri>): List<Track> {
        val app = context.applicationContext
        val added = mutableListOf<Track>()
        for (uri in uris) {
            try {
                app.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (ignored: Exception) {
            }
            var name = "File audio"
            try {
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) name = c.getString(0) ?: name
                }
            } catch (ignored: Exception) {
            }
            val id = -((uri.toString().hashCode().toLong() and 0x7fffffffL) + 1)
            val track = Track(id, name.substringBeforeLast('.'), "File manual", "", 0L, uri.toString())
            added.add(track)
        }
        synchronized(manual) {
            for (t in added) if (manual.none { it.id == t.id }) manual.add(t)
        }
        val merged = _songs.value.filter { it.id >= 0 } + synchronized(manual) { manual.toList() }
        _songs.value = merged
        return added
    }
}
