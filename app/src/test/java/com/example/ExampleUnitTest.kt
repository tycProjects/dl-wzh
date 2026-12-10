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
  fun parse_lrc_lyrics_strips_metadata_tags_and_detects_synced_status() {
    val raw =
      """
      [ti:Senja di Sudirman]
      [ar:Nadin]
      [00:08.50] Lampu jalan mulai menyala
      [00:15.20] Langkah kita menyusuri trotoar
      """
        .trimIndent()

    val lines = LyricsParser.parse(raw, 200_000L)
    assertEquals(2, lines.size)
    assertTrue(LyricsParser.isSyncedLyrics(lines))
    assertEquals("Lampu jalan mulai menyala", lines[0].text)
    assertEquals(8500L, lines[0].timestampMs)
    assertEquals(0, LyricsParser.findActiveIndex(lines, 9000L))
    assertEquals(1, LyricsParser.findActiveIndex(lines, 16_000L))
  }

  @Test
  fun parse_plain_lyrics_distributes_evenly_without_synced_cursor() {
    val raw = "Satu\nDua\nTiga"
    val lines = LyricsParser.parse(raw, 15_000L)
    assertEquals(3, lines.size)
    org.junit.Assert.assertFalse(LyricsParser.isSyncedLyrics(lines))
    assertEquals(-1, LyricsParser.findActiveIndex(lines, 5_000L))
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
    assertTrue(com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl("https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC"))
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

  @Test
  fun password_hasher_salted_pbkdf2_verifies_valid_and_rejects_invalid_passwords() {
    val salt1 = com.example.data.local.PasswordHasher.generateSalt()
    val salt2 = com.example.data.local.PasswordHasher.generateSalt()
    org.junit.Assert.assertFalse(salt1.contentEquals(salt2))

    val hash = com.example.data.local.PasswordHasher.hashPassword("AlunRahasia#2026", salt1)
    assertTrue(com.example.data.local.PasswordHasher.verifyPassword("AlunRahasia#2026", salt1, hash))
    org.junit.Assert.assertFalse(com.example.data.local.PasswordHasher.verifyPassword("SalahPassword", salt1, hash))
    org.junit.Assert.assertFalse(com.example.data.local.PasswordHasher.verifyPassword("AlunRahasia#2026", salt2, hash))
  }

  private fun dummySong(id: Long, title: String) =
    com.example.data.local.SongEntity(
      id = id,
      title = title,
      artist = "Artis $id",
      album = "Album",
      genre = "Pop",
      durationMs = 200_000L,
    )

  @Test
  fun queue_ops_play_next_reorder_remove_and_clear_upcoming() {
    val s1 = dummySong(1L, "Satu")
    val s2 = dummySong(2L, "Dua")
    val s3 = dummySong(3L, "Tiga")
    val s4 = dummySong(4L, "Empat")

    val afterPlayNext = com.example.player.QueueOps.insertPlayNext(listOf(s1, s2, s3), s1, s3)
    assertEquals(listOf(s1, s3, s2), afterPlayNext)

    val afterNewPlayNext = com.example.player.QueueOps.insertPlayNext(afterPlayNext, s1, s4)
    assertEquals(listOf(s1, s4, s3, s2), afterNewPlayNext)

    val reordered = com.example.player.QueueOps.moveItem(afterNewPlayNext, 3, 1)
    assertEquals(listOf(s1, s2, s4, s3), reordered)

    val removed = com.example.player.QueueOps.removeAt(reordered, 2)
    assertEquals(listOf(s1, s2, s3), removed)

    val cleared = com.example.player.QueueOps.clearUpcoming(removed, s1)
    assertEquals(listOf(s1), cleared)
  }

  @Test
  fun sleep_timer_formats_countdown_cleanly() {
    assertEquals("15:00", com.example.ui.components.formatSleepCountdown(15 * 60_000L))
    assertEquals("00:45", com.example.ui.components.formatSleepCountdown(45_000L))
    assertEquals("1:00:00", com.example.ui.components.formatSleepCountdown(60 * 60_000L))
  }

  @Test
  fun online_catalog_filters_out_ai_tracks_and_short_clips() {
    assertTrue(
      com.example.data.remote.OnlineCatalogRepository.isOfficialSpotifyTrack(
        query = "Hindia",
        title = "Evaluasi",
        artist = "Hindia",
        album = "Menari Dengan Bayangan",
        durationMs = 194_000L,
      )
    )
    org.junit.Assert.assertFalse(
      com.example.data.remote.OnlineCatalogRepository.isOfficialSpotifyTrack(
        query = "Hindia",
        title = "Evaluasi (AI Cover)",
        artist = "Suno Creator",
        album = "Single",
        durationMs = 194_000L,
      )
    )
    org.junit.Assert.assertFalse(
      com.example.data.remote.OnlineCatalogRepository.isOfficialSpotifyTrack(
        query = "Pop Indonesia",
        title = "Udio Synth Track",
        artist = "AI Generated",
        album = "AI Album",
        durationMs = 200_000L,
      )
    )
    org.junit.Assert.assertFalse(
      com.example.data.remote.OnlineCatalogRepository.isOfficialSpotifyTrack(
        query = "Tulus",
        title = "Hati-Hati di Jalan",
        artist = "Tulus",
        album = "Manusia",
        durationMs = 30_000L,
      )
    )
  }

  @Test
  fun nav_scroll_collapse_tracker_collapses_on_scroll_down_and_expands_on_scroll_up() {
    val tracker = com.example.ui.components.NavScrollCollapseTracker(collapseThresholdPx = 24f)
    var collapsed = false

    // Tiny jitter below threshold keeps expanded state (Photo 1)
    collapsed = tracker.onScrollDelta(-10f, collapsed)
    org.junit.Assert.assertFalse(collapsed)

    // Scrolling down past threshold switches to collapsed state (Photo 2)
    collapsed = tracker.onScrollDelta(-20f, collapsed)
    assertTrue(collapsed)

    // Tiny jitter upward keeps collapsed state
    collapsed = tracker.onScrollDelta(12f, collapsed)
    assertTrue(collapsed)

    // Scrolling up past threshold expands back to Photo 1
    collapsed = tracker.onScrollDelta(18f, collapsed)
    org.junit.Assert.assertFalse(collapsed)
  }

  @Test
  fun pointer_x_to_tab_fraction_maps_smoothly_across_five_tabs() {
    val barWidth = 500f
    val tabCount = 5 // Each tab slot = 100f; centers at 50, 150, 250, 350, 450

    assertEquals(0f, com.example.ui.components.pointerXToTabFraction(50f, barWidth, tabCount), 0.001f)
    assertEquals(1.5f, com.example.ui.components.pointerXToTabFraction(200f, barWidth, tabCount), 0.001f)
    assertEquals(2.0f, com.example.ui.components.pointerXToTabFraction(250f, barWidth, tabCount), 0.001f)
    assertEquals(4.0f, com.example.ui.components.pointerXToTabFraction(450f, barWidth, tabCount), 0.001f)

    // Clamped cleanly at bar boundaries
    assertEquals(0f, com.example.ui.components.pointerXToTabFraction(-40f, barWidth, tabCount), 0.001f)
    assertEquals(4.0f, com.example.ui.components.pointerXToTabFraction(620f, barWidth, tabCount), 0.001f)
  }

  @Test
  fun audio_source_policy_prioritizes_full_audio_and_syncs_30s_preview_duration() {
    val fullUrl = "https://cdn.example.com/audio/rumah-ke-rumah-full.mp3"
    val itunesPreviewUrl = "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview126/v4/12/34/sample.m4a"

    assertEquals(
      fullUrl,
      com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(fullUrl, itunesPreviewUrl),
    )
    assertEquals(
      itunesPreviewUrl,
      com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(null, itunesPreviewUrl),
    )

    assertTrue(com.example.player.AudioSourcePolicy.isKnownPreviewUrl(itunesPreviewUrl))
    org.junit.Assert.assertFalse(com.example.player.AudioSourcePolicy.isKnownPreviewUrl(fullUrl))
    org.junit.Assert.assertFalse(
      com.example.player.AudioSourcePolicy.isKnownPreviewUrl("content://media/external/audio/media/42")
    )

    // Before playback, 30s preview URLs report 30_000L instead of full 03:56 so duration matches Play
    assertEquals(
      30_000L,
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = itunesPreviewUrl,
        catalogDurationMs = 236_000L,
      ),
    )
    // Once prepared metadata (`audio.duration`) arrives, exact duration always wins
    assertEquals(
      29_750L,
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = itunesPreviewUrl,
        catalogDurationMs = 236_000L,
        preparedDurationMs = 29_750L,
      ),
    )
    // Full audio keeps full duration
    assertEquals(
      236_000L,
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = fullUrl,
        catalogDurationMs = 236_000L,
      ),
    )

    assertTrue(
      com.example.player.AudioSourcePolicy.isThirtySecondPreview(
        audioUri = itunesPreviewUrl,
        durationMs = 30_000L,
        genre = "Spotify",
      )
    )
    org.junit.Assert.assertFalse(
      com.example.player.AudioSourcePolicy.isThirtySecondPreview(
        audioUri = fullUrl,
        durationMs = 236_000L,
        genre = "Spotify",
      )
    )
    org.junit.Assert.assertFalse(
      com.example.player.AudioSourcePolicy.isThirtySecondPreview(
        audioUri = "https://ice1.somafm.com/indiepop-128-mp3",
        durationMs = 0L,
        genre = "Radio",
      )
    )
  }

  @Test
  fun google_auth_error_mapper_handles_webview_and_unsupported_environments_safely() {
    val idStrings = com.example.ui.theme.IndonesianStrings
    val unsupportedMsg =
      com.example.data.remote.AuthHelper.mapGoogleCredentialError(
        UnsupportedOperationException("WebView lacks CredentialManager"),
        idStrings,
      )
    assertEquals(idStrings.authGoogleWebViewOrSdkHint, unsupportedMsg)
  }

  @Test
  fun explore_categories_resolve_to_distinct_artist_queries_and_realistic_copy() {
    val popId =
      com.example.data.remote.OnlineCatalogRepository.resolveCategoryQueries(
        "Pop Indonesia",
        com.example.data.remote.CatalogRegion.INDONESIA,
      )
    val indieId =
      com.example.data.remote.OnlineCatalogRepository.resolveCategoryQueries(
        "Indie Indonesia",
        com.example.data.remote.CatalogRegion.INDONESIA,
      )
    val global =
      com.example.data.remote.OnlineCatalogRepository.resolveCategoryQueries(
        "Global Hits",
        com.example.data.remote.CatalogRegion.INTERNATIONAL,
      )
    val kpop =
      com.example.data.remote.OnlineCatalogRepository.resolveCategoryQueries(
        "K-Pop",
        com.example.data.remote.CatalogRegion.INTERNATIONAL,
      )
    val trendingAll =
      com.example.data.remote.OnlineCatalogRepository.resolveCategoryQueries(
        "Trending",
        com.example.data.remote.CatalogRegion.ALL_WORLD,
      )

    assertTrue(popId.size >= 5)
    assertTrue(indieId.size >= 5)
    assertTrue(global.size >= 5)
    assertTrue(kpop.size >= 5)
    assertTrue(trendingAll.size >= 5)

    // Ensure categories produce genuinely different artist pools
    org.junit.Assert.assertNotEquals(popId.map { it.first }, indieId.map { it.first })
    org.junit.Assert.assertNotEquals(global.map { it.first }, kpop.map { it.first })
    org.junit.Assert.assertNotEquals(popId.map { it.first }, trendingAll.map { it.first })

    // Realistic catalog strings must never contain fake 100.000.000+ / 100Jt+ / 100M+ counts
    org.junit.Assert.assertFalse(com.example.ui.theme.IndonesianStrings.catalogScaleBanner.contains("100.000.000"))
    org.junit.Assert.assertFalse(com.example.ui.theme.IndonesianStrings.artistsHeader.contains("100Jt"))
    org.junit.Assert.assertFalse(com.example.ui.theme.EnglishUsStrings.artistsHeader.contains("100M"))
    assertEquals("Muat Lebih Banyak", com.example.ui.theme.IndonesianStrings.loadMoreSpotifySongs)
    assertEquals("Load More", com.example.ui.theme.EnglishUsStrings.loadMoreSpotifySongs)
  }

  @Test
  fun custom_json_catalog_parses_full_audio_and_lyrics_correctly() {
    val rawJson =
      """
      [
        {
          "id": "song_01",
          "title": "Senja di Sudirman",
          "artist": "Nadin & Kawan",
          "coverUrl": "https://cdn.example.com/cover.jpg",
          "audioUrl": "https://cdn.example.com/full-song.mp3",
          "previewUrl": "https://audio-ssl.itunes.apple.com/itunes-assets/sample.m4a",
          "durationMs": 236000,
          "lyrics": "[00:15.20] Langkah kita menyusuri trotoar"
        },
        {
          "id": "song_02",
          "title": "Garis Cakrawala",
          "artist": "Raim & Enau",
          "audioUrl": "https://cdn.example.com/garis-full.m4a",
          "durationMs": 218000,
          "lyrics": "Baris pertama\nBaris kedua"
        }
      ]
      """.trimIndent()

    val songs = com.example.data.remote.CustomCatalogJsonParser.parseSongs(rawJson)
    assertEquals(2, songs.size)
    assertEquals("https://cdn.example.com/full-song.mp3", songs[0].audioUri)
    assertEquals(236_000L, songs[0].durationMs)
    assertEquals("Lirik belum tersedia untuk lagu ini", com.example.ui.theme.IndonesianStrings.noLyricsYet)

    val parsed0 = LyricsParser.parse(songs[0].lyrics, songs[0].durationMs)
    assertTrue(LyricsParser.isSyncedLyrics(parsed0))

    val parsed1 = LyricsParser.parse(songs[1].lyrics, songs[1].durationMs)
    org.junit.Assert.assertFalse(LyricsParser.isSyncedLyrics(parsed1))

    val onlineTracks = com.example.data.remote.CustomCatalogJsonParser.parseOnlineTracks(rawJson)
    assertEquals(2, onlineTracks.size)
    assertTrue(onlineTracks[0].isFullLength)
    assertEquals("https://cdn.example.com/full-song.mp3", onlineTracks[0].fullAudioUrl)
    assertEquals("songs.json", onlineTracks[0].sourceLabel)
  }

  @Test
  fun audius_catalog_builds_full_stream_urls_and_trending_genres() {
    val streamUrl = com.example.data.remote.OnlineCatalogRepository.buildAudiusStreamUrl("D7KyD")
    assertEquals("https://discoveryprovider.audius.co/v1/tracks/D7KyD/stream?app_name=Alun", streamUrl)
    org.junit.Assert.assertFalse(com.example.player.AudioSourcePolicy.isKnownPreviewUrl(streamUrl))
    assertEquals(
      245_000L,
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = streamUrl,
        catalogDurationMs = 245_000L,
      ),
    )

    assertEquals(null, com.example.data.remote.OnlineCatalogRepository.resolveAudiusTrendingGenre("Trending"))
    assertEquals("Electronic", com.example.data.remote.OnlineCatalogRepository.resolveAudiusTrendingGenre("Electronic"))
    assertEquals("Hip-Hop/Rap", com.example.data.remote.OnlineCatalogRepository.resolveAudiusTrendingGenre("Hip-Hop"))
    assertEquals("Alternative", com.example.data.remote.OnlineCatalogRepository.resolveAudiusTrendingGenre("Indie Indonesia"))
  }

  @Test
  fun indonesian_catalog_waves_support_ten_thousand_capacity_and_100_artists() {
    assertTrue(com.example.data.remote.IndonesianArtists.directory.size >= 100)
    assertTrue(com.example.data.remote.IndonesianArtists.indonesianCatalogWaves.size >= 120)
    assertTrue(com.example.data.remote.IndonesianArtists.MAX_INDONESIAN_CATALOG_CAPACITY >= 10_000)
    assertTrue(com.example.data.remote.IndonesianArtists.MAX_INDONESIAN_WAVE_PAGES * 40 >= 10_000)

    val wave0 = com.example.data.remote.IndonesianArtists.indonesianWaveBatch(0, batchSize = 4)
    val wave1 = com.example.data.remote.IndonesianArtists.indonesianWaveBatch(1, batchSize = 4)
    assertEquals(4, wave0.size)
    assertEquals(4, wave1.size)
    org.junit.Assert.assertNotEquals(wave0, wave1)

    assertTrue(
      com.example.data.remote.IndonesianArtists.isIndonesianCatalogQuery(
        "Trending",
        com.example.data.remote.CatalogRegion.INDONESIA,
      )
    )
    assertTrue(
      com.example.data.remote.IndonesianArtists.isIndonesianCatalogQuery(
        "Pop Indonesia",
        com.example.data.remote.CatalogRegion.ALL_WORLD,
      )
    )
    org.junit.Assert.assertFalse(
      com.example.data.remote.IndonesianArtists.isIndonesianCatalogQuery(
        "Electronic",
        com.example.data.remote.CatalogRegion.INTERNATIONAL,
      )
    )
  }

  @Test
  fun song_edit_permission_allows_only_user_created_tracks() {
    val externalCatalogSong =
      com.example.data.local.SongEntity(
        id = 10L,
        title = "Evaluasi",
        artist = "Hindia",
        album = "Menari Dengan Bayangan",
        genre = "Indie",
        durationMs = 194_000L,
        spotifyId = "audius:D7KyD",
        isUserCreated = false,
      )
    val userCreatedSong =
      com.example.data.local.SongEntity(
        id = 11L,
        title = "Lagu Ciptaan Sendiri",
        artist = "Aku",
        album = "Demo Pribadi",
        genre = "Indie Pop",
        durationMs = 205_000L,
        isUserCreated = true,
      )

    org.junit.Assert.assertFalse(externalCatalogSong.canEditByUser())
    assertTrue(userCreatedSong.canEditByUser())
  }

  @Test
  fun itunes_catalog_upscales_artwork_and_configures_multi_section_shelves() {
    val thumb = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/11/22/33/source/100x100bb.jpg"
    val httpThumb = "http://is1-ssl.mzstatic.com/image/thumb/Music126/v4/11/22/33/source/60x60bb.jpg"
    assertEquals(
      "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/11/22/33/source/600x600bb.jpg",
      com.example.data.remote.ItunesResultDto(artworkUrl100 = thumb).upscaleArtwork600(),
    )
    assertEquals(
      "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/11/22/33/source/600x600bb.jpg",
      com.example.data.remote.ItunesResultDto(artworkUrl60 = httpThumb).upscaleArtwork600(),
    )

    val shelves = com.example.data.remote.OnlineCatalogRepository.defaultHomeShelves
    assertTrue(shelves.size >= 8)
    assertEquals(shelves.size, shelves.map { it.id }.distinct().size)
    assertTrue(shelves.all { it.limit in 25..40 })
    val countries = shelves.map { it.countryCode }.toSet()
    assertTrue(countries.containsAll(listOf("us", "id", "kr", "gb", "jp")))

    assertTrue(com.example.data.remote.OnlineCatalogRepository.popularSearchSuggestions.size >= 8)

    val marketCodes = com.example.data.remote.ItunesMarket.entries.map { it.code }.toSet()
    assertEquals(setOf("id", "us", "kr", "jp", "gb"), marketCodes)

    assertEquals(null, com.example.data.remote.ItunesSearchFilter.ALL.attributeParam)
    assertEquals("songTerm", com.example.data.remote.ItunesSearchFilter.SONG.attributeParam)
    assertEquals("artistTerm", com.example.data.remote.ItunesSearchFilter.ARTIST.attributeParam)
    assertEquals("albumTerm", com.example.data.remote.ItunesSearchFilter.ALBUM.attributeParam)

    assertEquals(
      "Evaluasi Hindia",
      com.example.data.remote.OnlineCatalogRepository.buildDeezerQuery(
        "Evaluasi Hindia",
        com.example.data.remote.ItunesSearchFilter.ALL,
      ),
    )
    assertEquals(
      "track:\"Komang\"",
      com.example.data.remote.OnlineCatalogRepository.buildDeezerQuery(
        "Komang",
        com.example.data.remote.ItunesSearchFilter.SONG,
      ),
    )
    assertEquals(
      "artist:\"Tulus\"",
      com.example.data.remote.OnlineCatalogRepository.buildDeezerQuery(
        "\"Tulus\"",
        com.example.data.remote.ItunesSearchFilter.ARTIST,
      ),
    )
    assertEquals(
      "album:\"Manusia\"",
      com.example.data.remote.OnlineCatalogRepository.buildDeezerQuery(
        "Manusia",
        com.example.data.remote.ItunesSearchFilter.ALBUM,
      ),
    )
  }

  @Test
  fun nav_chrome_style_isolates_liquid_glass_from_classic_and_material_you() {
    assertEquals(
      com.example.ui.components.NavChromeStyle.LIQUID_GLASS,
      com.example.ui.components.resolveNavChromeStyle(com.example.ui.theme.AppearanceStyle.LIQUID_GLASS),
    )
    assertEquals(
      com.example.ui.components.NavChromeStyle.MATERIAL_YOU,
      com.example.ui.components.resolveNavChromeStyle(com.example.ui.theme.AppearanceStyle.MATERIAL_YOU),
    )
    assertEquals(
      com.example.ui.components.NavChromeStyle.CLASSIC,
      com.example.ui.components.resolveNavChromeStyle(com.example.ui.theme.AppearanceStyle.CLASSIC),
    )
  }

  @Test
  fun gradient_background_toggle_strings_are_localized() {
    assertEquals("Latar Belakang Gradasi", com.example.ui.theme.IndonesianStrings.playerTools.gradientBgTitle)
    assertEquals("Gradient Background", com.example.ui.theme.EnglishUsStrings.playerTools.gradientBgTitle)
    assertEquals("Gradient Background", com.example.ui.theme.EnglishUkStrings.playerTools.gradientBgTitle)
    assertTrue(com.example.ui.theme.IndonesianStrings.playerTools.gradientBgDesc.isNotBlank())
    assertTrue(com.example.ui.theme.EnglishUsStrings.playerTools.gradientBgDesc.isNotBlank())
  }

  @Test
  fun lrc_parser_supports_multi_timestamps_colon_centis_and_offset() {
    val raw =
      """
      [ti:Chorus Test]
      [offset:-500]
      [00:05.00][00:45:25] Reff yang sama
      [01:02.120] Baris milidetik
      """
        .trimIndent()

    val lines = LyricsParser.parse(raw, 120_000L)
    assertEquals(3, lines.size)
    assertTrue(LyricsParser.isSyncedLyrics(lines))
    assertEquals(4_500L, lines[0].timestampMs)
    assertEquals("Reff yang sama", lines[0].text)
    assertEquals(44_750L, lines[1].timestampMs)
    assertEquals("Reff yang sama", lines[1].text)
    assertEquals(61_620L, lines[2].timestampMs)
    assertEquals("Baris milidetik", lines[2].text)
  }

  @Test
  fun audio_source_policy_recognizes_direct_streams_and_rejects_preview_only_fallback() {
    val mp3 = "https://cdn.example.com/audio/full-track.mp3?token=abc"
    val flac = "https://cdn.example.com/audio/master.flac"
    val contentUri = "content://com.android.providers.media.documents/document/audio%3A12"
    val preview = "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview126/sample.m4a"

    assertTrue(com.example.player.AudioSourcePolicy.isDirectAudioStreamUrl(mp3))
    assertTrue(com.example.player.AudioSourcePolicy.isDirectAudioStreamUrl(flac))
    assertTrue(com.example.player.AudioSourcePolicy.isDirectAudioStreamUrl(contentUri))
    org.junit.Assert.assertFalse(com.example.player.AudioSourcePolicy.isDirectAudioStreamUrl(preview))
    org.junit.Assert.assertFalse(com.example.player.AudioSourcePolicy.isDirectAudioStreamUrl("https://example.com/page"))

    assertEquals(null, com.example.player.AudioSourcePolicy.selectFullAudioOnly(null, preview))
    assertEquals(mp3, com.example.player.AudioSourcePolicy.selectFullAudioOnly(mp3, preview))
  }

  @Test
  fun lrclib_matcher_normalizes_titles_and_prefers_synced_lyrics() {
    assertEquals(
      "Evaluasi",
      com.example.data.remote.OnlineCatalogRepository.normalizeTrackTitleForLookup(
        "Evaluasi (feat. Nadin) [Official Audio] - Remastered"
      ),
    )

    val items =
      listOf(
        com.example.data.remote.LrcLibSearchItem(
          id = 1L,
          trackName = "Komang",
          artistName = "Raim Laode",
          durationSeconds = 222.0,
          instrumental = false,
          syncedLyrics = null,
          plainLyrics = "Dari kejauhan tergambar",
        ),
        com.example.data.remote.LrcLibSearchItem(
          id = 2L,
          trackName = "Komang",
          artistName = "Raim Laode",
          durationSeconds = 223.0,
          instrumental = false,
          syncedLyrics = "[00:12.00] Dari kejauhan tergambar",
          plainLyrics = "Dari kejauhan tergambar",
        ),
      )

    val chosen =
      com.example.data.remote.OnlineCatalogRepository.selectBestLrcLibMatch(
        items = items,
        targetTitle = "Komang (Acoustic Version)",
        targetArtist = "Raim Laode feat. Someone",
        targetDurationMs = 222_500L,
      )
    assertEquals("[00:12.00] Dari kejauhan tergambar", chosen)
  }
}
