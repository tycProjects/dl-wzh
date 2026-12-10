package com.example.player

object AudioSourcePolicy {
  private val previewUrlMarkers =
    listOf(
      "audio-ssl.itunes.apple.com",
      "p.scdn.co/mp3-preview",
      "cdns-preview-",
      "dzcdn.net/stream/",
      "itunes.apple.com/itunes-assets",
    )

  /**
   * Returns true if [url] points to a 30-second preview endpoint rather than a full-length audio source.
   */
  fun isKnownPreviewUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    if (lower.startsWith("content://") || lower.startsWith("file://")) return false
    return previewUrlMarkers.any { lower.contains(it) } ||
      (lower.contains("preview") && (lower.contains(".m4a") || lower.contains(".mp3")))
  }

  /**
   * Returns true if [url] appears to be a full-length direct audio stream or local device audio URI
   * (e.g. .mp3, .m4a, .ogg, .flac, .wav, Audius stream, or content:// / file://) and not a 30s preview.
   */
  fun isDirectAudioStreamUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    val lower = trimmed.lowercase()
    if (isKnownPreviewUrl(trimmed)) return false
    if (lower.startsWith("content://") || lower.startsWith("file://")) return true
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    val pathNoQuery = lower.substringBefore('?').substringBefore('#')
    val supportedExt = listOf(".mp3", ".m4a", ".ogg", ".flac", ".wav", ".aac", ".opus")
    return supportedExt.any { pathNoQuery.endsWith(it) } ||
      lower.contains("/v1/tracks/") && lower.contains("/stream")
  }

  /**
   * Returns a non-preview full-length audio URL if available, or null when only a 30s preview exists.
   */
  fun selectFullAudioOnly(fullAudioUrl: String?, candidateUrl: String? = null): String? {
    val cleanFull = fullAudioUrl?.trim()?.takeIf { it.isNotBlank() && !isKnownPreviewUrl(it) }
    if (cleanFull != null) return cleanFull
    return candidateUrl?.trim()?.takeIf { it.isNotBlank() && !isKnownPreviewUrl(it) }
  }

  /**
   * Always prioritizes a full-length audio source ([fullAudioUrl]) over a 30-second [previewUrl].
   */
  fun selectPreferredAudioUrl(fullAudioUrl: String?, previewUrl: String?): String? {
    val cleanFull = fullAudioUrl?.trim()?.takeIf { it.isNotBlank() && !isKnownPreviewUrl(it) }
    if (cleanFull != null) return cleanFull
    return previewUrl?.trim()?.takeIf { it.isNotBlank() }
  }

  /**
   * Returns true when a track only has a ~30-second preview stream (either by URL pattern or by
   * actual prepared MediaPlayer duration <= 45 seconds for non-radio tracks).
   */
  fun isThirtySecondPreview(
    audioUri: String?,
    durationMs: Long,
    genre: String,
    isExplicitPreview: Boolean = false,
  ): Boolean {
    if (genre.equals("Radio", ignoreCase = true)) return false
    if (isExplicitPreview || isKnownPreviewUrl(audioUri)) return true
    return durationMs in 1_000L..45_000L
  }

  /**
   * Resolves the accurate duration to display before and during playback:
   * - If [preparedDurationMs] > 0 (from `MediaPlayer.duration` / `loadedmetadata`), always use it.
   * - Before playback, if the track only plays a 30s preview URL, return 30_000L instead of the
   *   misleading full-album metadata duration so the UI never jumps from 03:56 to 00:30 on Play.
   */
  fun resolveEffectiveDurationMs(
    audioUri: String?,
    catalogDurationMs: Long,
    preparedDurationMs: Long = 0L,
    isExplicitPreview: Boolean = false,
  ): Long {
    if (preparedDurationMs > 0L) return preparedDurationMs
    if (isExplicitPreview || isKnownPreviewUrl(audioUri)) {
      return if (catalogDurationMs in 1_000L..45_000L) catalogDurationMs else 30_000L
    }
    return catalogDurationMs.takeIf { it > 0L } ?: 0L
  }
}
