package com.example.player

import com.example.data.local.SongEntity

object QueueOps {
  fun sameSong(a: SongEntity?, b: SongEntity?): Boolean {
    if (a == null || b == null) return false
    if (a.id > 0L && b.id > 0L) return a.id == b.id
    if (!a.spotifyId.isNullOrBlank() && a.spotifyId == b.spotifyId) return true
    return a.title.equals(b.title, ignoreCase = true) &&
      a.artist.equals(b.artist, ignoreCase = true)
  }

  fun insertPlayNext(
    queue: List<SongEntity>,
    currentSong: SongEntity?,
    target: SongEntity,
  ): List<SongEntity> {
    if (queue.isEmpty()) {
      return if (currentSong != null && !sameSong(currentSong, target)) {
        listOf(currentSong, target)
      } else {
        listOf(target)
      }
    }
    if (sameSong(currentSong, target)) return queue

    val mutable = queue.filterNot { sameSong(it, target) }.toMutableList()
    val curIdx = mutable.indexOfFirst { sameSong(it, currentSong) }
    val insertIdx = if (curIdx >= 0) curIdx + 1 else 0
    mutable.add(insertIdx.coerceIn(0, mutable.size), target)
    return mutable
  }

  fun appendToEnd(queue: List<SongEntity>, target: SongEntity): List<SongEntity> {
    if (queue.any { sameSong(it, target) }) return queue
    return queue + target
  }

  fun moveItem(queue: List<SongEntity>, fromIndex: Int, toIndex: Int): List<SongEntity> {
    if (fromIndex == toIndex) return queue
    if (fromIndex !in queue.indices || toIndex !in queue.indices) return queue
    val mutable = queue.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    return mutable
  }

  fun removeAt(queue: List<SongEntity>, index: Int): List<SongEntity> {
    if (index !in queue.indices) return queue
    val mutable = queue.toMutableList()
    mutable.removeAt(index)
    return mutable
  }

  fun clearUpcoming(queue: List<SongEntity>, currentSong: SongEntity?): List<SongEntity> {
    if (currentSong == null) return emptyList()
    val curIdx = queue.indexOfFirst { sameSong(it, currentSong) }
    return if (curIdx >= 0) queue.subList(0, curIdx + 1).toList() else listOf(currentSong)
  }
}
