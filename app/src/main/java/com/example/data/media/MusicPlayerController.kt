package com.example.data.media

import android.content.Context
import com.example.data.model.MusicTrack
import com.example.data.repository.MusicAndAdminRepository
import kotlinx.coroutines.flow.StateFlow

class MusicPlayerController(
    context: Context,
    repo: MusicAndAdminRepository
) {
    init {
        MemoraMusicCoordinator.init(context, repo)
    }

    val state: StateFlow<MusicPlayerState> = MemoraMusicCoordinator.state

    fun updatePlaylist(tracks: List<MusicTrack>) = MemoraMusicCoordinator.updatePlaylist(tracks)
    fun playTrack(track: MusicTrack) = MemoraMusicCoordinator.playTrack(track)
    fun togglePlayPause() = MemoraMusicCoordinator.togglePlayPause()
    fun seekTo(positionMs: Long) = MemoraMusicCoordinator.seekTo(positionMs)
    fun toggleShuffle() = MemoraMusicCoordinator.toggleShuffle()
    fun cycleRepeatMode() = MemoraMusicCoordinator.cycleRepeatMode()
    fun playNext() = MemoraMusicCoordinator.playNext()
    fun playPrevious() = MemoraMusicCoordinator.playPrevious()
    fun stopAndDismiss() = MemoraMusicCoordinator.stopAndDismiss()
    fun release() = MemoraMusicCoordinator.releaseControllerIfIdle()
}
