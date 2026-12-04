package com.modwanz.wanzify.ui.downloads

import android.app.Dialog
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.databinding.DialogLocalVideoPlayerBinding
import com.modwanz.wanzify.util.FormatUtils
import java.io.File

object LocalVideoPlayerDialog {

    fun show(
        context: Context,
        videos: List<DownloadEntity>,
        startIndex: Int,
        onDeleteRequested: ((DownloadEntity) -> Unit)? = null
    ) {
        if (videos.isEmpty()) return
        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val b = DialogLocalVideoPlayerBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )

        val player = ExoPlayer.Builder(context).build()
        b.localPlayerView.player = player

        val mediaItems = videos.map { item ->
            val file = File(item.localFilePath)
            val uri = when {
                file.exists() -> Uri.fromFile(file)
                item.mediaStoreUri.isNotBlank() -> Uri.parse(item.mediaStoreUri)
                else -> Uri.fromFile(file)
            }
            MediaItem.Builder().setUri(uri).setMediaId(item.id).build()
        }

        fun updateHeader(index: Int) {
            val item = videos.getOrNull(index) ?: return
            b.tvLocalVideoTitle.text = item.title
            val sizeStr = if (item.totalBytes > 0L) FormatUtils.formatFileSize(item.totalBytes) else ""
            val metaParts = listOf(item.formatLabel, item.qualityLabel, sizeStr).filter { it.isNotBlank() }
            b.tvLocalVideoMeta.text = metaParts.joinToString(" • ")
        }

        val safeIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
        updateHeader(safeIndex)

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateHeader(player.currentMediaItemIndex)
            }

            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(context, "Unable to play video: ${error.localizedMessage ?: "Unsupported format"}", Toast.LENGTH_SHORT).show()
            }
        })

        if (onDeleteRequested != null) {
            b.btnDeleteLocalVideo.visibility = View.VISIBLE
            b.btnDeleteLocalVideo.setOnClickListener {
                val activeItem = videos.getOrNull(player.currentMediaItemIndex) ?: return@setOnClickListener
                AlertDialog.Builder(context)
                    .setTitle("Delete Downloaded Video")
                    .setMessage("Delete \"${activeItem.title}\" permanently from your device?")
                    .setPositiveButton("Delete") { _, _ ->
                        onDeleteRequested(activeItem)
                        dialog.dismiss()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        player.play()

        b.btnCloseLocalVideo.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            player.release()
        }
        dialog.show()
    }

    fun showTrack(context: Context, track: Track) {
        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val b = DialogLocalVideoPlayerBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )

        val player = ExoPlayer.Builder(context).build()
        b.localPlayerView.player = player
        b.tvLocalVideoTitle.text = track.title
        b.tvLocalVideoMeta.text = "${track.artist} • Video"
        b.btnDeleteLocalVideo.visibility = View.GONE

        val uri = if (track.mediaUri.startsWith("/")) {
            Uri.fromFile(File(track.mediaUri))
        } else {
            Uri.parse(track.mediaUri)
        }

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(context, "Unable to play video: ${error.localizedMessage ?: "Network/Codec error"}", Toast.LENGTH_SHORT).show()
            }
        })

        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()

        b.btnCloseLocalVideo.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            player.release()
        }
        dialog.show()
    }
}
