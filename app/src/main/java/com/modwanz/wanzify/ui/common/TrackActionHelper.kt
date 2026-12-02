package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.ui.main.MainViewModel

object TrackActionHelper {

    fun showTrackMenu(
        context: Context,
        anchor: View,
        track: Track,
        viewModel: MainViewModel
    ) {
        val popup = PopupMenu(context, anchor)
        popup.menu.add(0, 1, 0, "Toggle Favorite")
        popup.menu.add(0, 2, 1, "Add to Playlist")
        if (track.isDownloadPermitted) {
            popup.menu.add(0, 3, 2, "Download for Offline")
        }

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    viewModel.toggleFavorite(track) { isFav ->
                        val msg = if (isFav) "Added to Favorites" else "Removed from Favorites"
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                    true
                }
                2 -> {
                    showAddToPlaylistDialog(context, track, viewModel)
                    true
                }
                3 -> {
                    viewModel.startPermittedDownload(track)
                    Toast.makeText(context, "Download queued: ${track.title}", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    fun showAddToPlaylistDialog(context: Context, track: Track, viewModel: MainViewModel) {
        val playlists = viewModel.playlists.value
        if (playlists.isEmpty()) {
            Toast.makeText(context, "Create a playlist first in Playlists.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = playlists.map { it.name }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle("Add to Playlist")
            .setItems(names) { _, which ->
                val selected = playlists[which]
                viewModel.addTrackToPlaylist(selected.id, track)
                Toast.makeText(context, "Added to ${selected.name}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
