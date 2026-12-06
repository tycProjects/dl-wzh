package com.example

import com.example.player.LyricsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun parse_lrc_lyrics_and_find_active_line() {
    val raw =
      """
      [00:01.00] Baris pertama
      [00:05.50] Baris kedua
      [00:10.00] Baris ketiga
      """
        .trimIndent()

    val lines = LyricsParser.parse(raw, 20_000L)
    assertEquals(3, lines.size)
    assertTrue(lines[0].hasExplicitTimestamp)
    assertEquals(1000L, lines[0].timestampMs)
    assertEquals(0, LyricsParser.findActiveIndex(lines, 2000L))
    assertEquals(1, LyricsParser.findActiveIndex(lines, 6000L))
    assertEquals(2, LyricsParser.findActiveIndex(lines, 15_000L))
  }

  @Test
  fun parse_plain_lyrics_distributes_evenly() {
    val raw = "Satu\nDua\nTiga"
    val lines = LyricsParser.parse(raw, 15_000L)
    assertEquals(3, lines.size)
    assertEquals(0L, lines[0].timestampMs)
    assertEquals(5_000L, lines[1].timestampMs)
    assertEquals(10_000L, lines[2].timestampMs)
  }

  @Test
  fun multilingual_strings_support_id_us_and_uk_variants() {
    assertEquals(3, com.example.ui.theme.AppLanguage.entries.size)
    assertEquals("Favorit", com.example.ui.theme.IndonesianStrings.filterFavorites)
    assertEquals("Favorites", com.example.ui.theme.EnglishUsStrings.filterFavorites)
    assertEquals("Favourites", com.example.ui.theme.EnglishUkStrings.filterFavorites)
    assertTrue(com.example.ui.theme.EnglishUkStrings.settingsDesignStyleDesc.contains("Customise"))
    assertTrue(com.example.ui.theme.EnglishUsStrings.settingsDesignStyleDesc.contains("Customize"))
    assertTrue(com.example.ui.theme.EnglishUkStrings.styleMaterialYouDesc.contains("colours"))
    assertTrue(com.example.ui.theme.EnglishUsStrings.styleMaterialYouDesc.contains("colors"))
  }

  @Test
  fun catalog_region_includes_indonesia_and_international() {
    val regions = com.example.data.remote.CatalogRegion.entries
    assertEquals(3, regions.size)
    assertTrue(regions.contains(com.example.data.remote.CatalogRegion.ALL_WORLD))
    assertTrue(regions.contains(com.example.data.remote.CatalogRegion.INDONESIA))
    assertTrue(regions.contains(com.example.data.remote.CatalogRegion.INTERNATIONAL))
  }

  @Test
  fun indonesian_artists_directory_includes_all_requested_artists() {
    val names = com.example.data.remote.IndonesianArtists.directory.map { it.name }.toSet()
    val required =
      listOf(
        "Hindia",
        "Raim Laode",
        "Enau",
        "Ari Lesmana",
        "Al Ghazali",
        "Tulus",
        "Gloria Jessica",
        "Nadhif Basalamah",
        ".Feast",
      )
    required.forEach { expected ->
      assertTrue("Expected Indonesian artist $expected", names.contains(expected))
    }
    assertTrue(names.size >= 30)
    assertEquals("Enau", com.example.data.remote.IndonesianArtists.normalizeSearchTerm("eńau"))
    assertEquals("Feast", com.example.data.remote.IndonesianArtists.normalizeSearchTerm(".Feast"))
    assertTrue(
      com.example.data.remote.IndonesianArtists
        .matchingSpotifyArtists("", com.example.data.remote.CatalogRegion.INDONESIA)
        .isNotEmpty()
    )
    assertTrue(
      com.example.data.remote.IndonesianArtists
        .matchingSpotifyArtists("", com.example.data.remote.CatalogRegion.INTERNATIONAL)
        .isEmpty()
    )
  }

  @Test
  fun cloud_network_guard_validates_safe_stream_urls_and_maps_errors() {
    assertTrue(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl("https://discoveryprovider.audius.co/v1/tracks/1/stream"))
    assertTrue(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl("http://stream.example.com/track.mp3"))
    org.junit.Assert.assertFalse(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl("javascript:alert(1)"))
    org.junit.Assert.assertFalse(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl("file:///etc/passwd"))
    org.junit.Assert.assertFalse(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl(""))
    org.junit.Assert.assertFalse(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl(null))

    val timeoutMsg =
      com.example.data.remote.CloudNetworkGuard.mapRestErrorMessage(
        java.net.SocketTimeoutException("timeout"),
        isIndonesian = true,
      )
    assertTrue(timeoutMsg.contains("batas waktu"))
    val offlineMsg =
      com.example.data.remote.CloudNetworkGuard.mapRestErrorMessage(
        com.example.data.remote.OfflineNetworkException("offline"),
        isIndonesian = true,
      )
    assertTrue(offlineMsg.contains("koneksi internet"))
  }
}
