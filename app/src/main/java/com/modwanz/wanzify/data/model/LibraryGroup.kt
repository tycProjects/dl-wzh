package com.modwanz.wanzify.data.model

data class LibraryGroup(
    val title: String,
    val subtitle: String,
    val type: String, // "ARTIST", "ALBUM", "FOLDER"
    val tracks: List<Track>
)
