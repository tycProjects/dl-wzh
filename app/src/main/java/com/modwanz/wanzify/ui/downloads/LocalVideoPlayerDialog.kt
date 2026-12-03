package com.modwanz.wanzify.ui.downloads

import android.app.Dialog
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.databinding.DialogLocalVideoPlayerBinding
import java.io.File

object LocalVideoPlayerDialog {

    fun show(context: Context, videos: List<DownloadEntity>, startIndex: Int) {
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
            val uri = when {
                item.mediaStoreUri.isNotBlank() -> Uri.parse(item.mediaStoreUri)
                else -> Uri.fromFile(File(item.localFilePath))
            }
            MediaItem.Builder().setUri(uri).setMediaId(item.id).build()
        }

        val safeIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
        b.tvLocalVideoTitle.text = videos[safeIndex].title

        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        player.play()

        b.btnCloseLocalVideo.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            player.release()
        }
        dialog.show()
    }
}
