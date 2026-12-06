package com.example.data.remote

import java.net.URLEncoder

data class CuratedArtistEntry(
  val id: String,
  val name: String,
  val genre: String,
  val searchAlias: String = name,
  val accentHex: Long = 0xFFFA243C,
)

object IndonesianArtists {
  val directory: List<CuratedArtistEntry> =
    listOf(
      CuratedArtistEntry("id_hindia", "Hindia", "Indie / Alternatif", "Hindia", 0xFFE11D48),
      CuratedArtistEntry("id_raim_laode", "Raim Laode", "Pop / Folk Indonesia", "Raim Laode", 0xFF0284C7),
      CuratedArtistEntry("id_enau", "Enau", "Indie Pop Indonesia", "Enau", 0xFF059669),
      CuratedArtistEntry("id_ari_lesmana", "Ari Lesmana", "Folk / Indie", "Ari Lesmana", 0xFFD97706),
      CuratedArtistEntry("id_al_ghazali", "Al Ghazali", "Pop Indonesia", "Al Ghazali", 0xFF7C3AED),
      CuratedArtistEntry("id_tulus", "Tulus", "Pop / Soul Indonesia", "Tulus", 0xFFDB2777),
      CuratedArtistEntry("id_gloria_jessica", "Gloria Jessica", "Pop / Soul", "Gloria Jessica", 0xFFEA580C),
      CuratedArtistEntry("id_nadhif_basalamah", "Nadhif Basalamah", "Pop / Indie", "Nadhif Basalamah", 0xFF0D9488),
      CuratedArtistEntry("id_feast", ".Feast", "Indie Rock", "Feast", 0xFFDC2626),
      CuratedArtistEntry("id_fourtwnty", "Fourtwnty", "Folk Indie", "Fourtwnty", 0xFF65A30D),
      CuratedArtistEntry("id_bernadya", "Bernadya", "Pop Indonesia", "Bernadya", 0xFF9333EA),
      CuratedArtistEntry("id_nadin_amizah", "Nadin Amizah", "Indie Folk", "Nadin Amizah", 0xFFE11D48),
      CuratedArtistEntry("id_mahalini", "Mahalini", "Pop Ballad", "Mahalini", 0xFF2563EB),
      CuratedArtistEntry("id_juicy_luicy", "Juicy Luicy", "Pop Indonesia", "Juicy Luicy", 0xFF0891B2),
      CuratedArtistEntry("id_pamungkas", "Pamungkas", "Indie / R&B", "Pamungkas", 0xFFB45309),
      CuratedArtistEntry("id_sal_priadi", "Sal Priadi", "Indie Pop", "Sal Priadi", 0xFFBE185D),
      CuratedArtistEntry("id_tiara_andini", "Tiara Andini", "Pop Indonesia", "Tiara Andini", 0xFF4F46E5),
      CuratedArtistEntry("id_lyodra", "Lyodra", "Pop Diva", "Lyodra", 0xFFC026D3),
      CuratedArtistEntry("id_rizky_febian", "Rizky Febian", "Pop / R&B", "Rizky Febian", 0xFF0284C7),
      CuratedArtistEntry("id_fiersa_besari", "Fiersa Besari", "Folk / Akustik", "Fiersa Besari", 0xFF16A34A),
      CuratedArtistEntry("id_kunto_aji", "Kunto Aji", "Pop Alternatif", "Kunto Aji", 0xFF0F766E),
      CuratedArtistEntry("id_dewa_19", "Dewa 19", "Rock Legendaris", "Dewa 19", 0xFFB91C1C),
      CuratedArtistEntry("id_sheila_on_7", "Sheila On 7", "Pop Rock", "Sheila On 7", 0xFFEA580C),
      CuratedArtistEntry("id_noah", "NOAH", "Pop Rock", "NOAH", 0xFF1D4ED8),
      CuratedArtistEntry("id_yura_yunita", "Yura Yunita", "Pop / Soul", "Yura Yunita", 0xFFD946EF),
      CuratedArtistEntry("id_raisa", "Raisa", "Pop / R&B", "Raisa", 0xFFDB2777),
      CuratedArtistEntry("id_isyana_sarasvati", "Isyana Sarasvati", "Pop / Klasik", "Isyana Sarasvati", 0xFF7C3AED),
      CuratedArtistEntry("id_denny_caknan", "Denny Caknan", "Pop Jawa / Koplo", "Denny Caknan", 0xFFCA8A04),
      CuratedArtistEntry("id_reality_club", "Reality Club", "Indie Rock", "Reality Club", 0xFFDC2626),
      CuratedArtistEntry("id_for_revenge", "For Revenge", "Alternatif Rock", "For Revenge", 0xFF475569),
      CuratedArtistEntry("id_payung_teduh", "Payung Teduh", "Folk Jazz", "Payung Teduh", 0xFF059669),
      CuratedArtistEntry("id_virgoun", "Virgoun", "Pop Akustik", "Virgoun", 0xFF0284C7),
      CuratedArtistEntry("id_maliq", "Maliq & D'Essentials", "Jazz Pop", "Maliq D'Essentials", 0xFFD97706),
      CuratedArtistEntry("id_afgan", "Afgan", "Pop / R&B", "Afgan", 0xFF2563EB),
    )

  val quickGenreAndArtistChips: List<String> =
    listOf(
      "Pop Indonesia",
      "Hindia",
      "Raim Laode",
      "Enau",
      "Ari Lesmana",
      "Al Ghazali",
      "Tulus",
      "Gloria Jessica",
      "Nadhif Basalamah",
      ".Feast",
      "Fourtwnty",
      "Bernadya",
      "Nadin Amizah",
      "Mahalini",
      "Juicy Luicy",
      "Pamungkas",
      "Sal Priadi",
      "Tiara Andini",
      "Dewa 19",
      "Sheila On 7",
      "Indie Indonesia",
      "Dangdut",
    )

  fun normalizeSearchTerm(raw: String): String {
    val clean = raw.trim()
    val match =
      directory.firstOrNull {
        it.name.equals(clean, ignoreCase = true) ||
          it.searchAlias.equals(clean, ignoreCase = true) ||
          clean.equals("eńau", ignoreCase = true) && it.name == "Enau"
      }
    return match?.searchAlias ?: clean
  }

  fun matchingSpotifyArtists(query: String, region: CatalogRegion): List<SpotifyArtistUi> {
    if (region == CatalogRegion.INTERNATIONAL) return emptyList()
    val q = query.trim().lowercase()
    val filtered =
      if (q.isBlank() ||
        q == "pop indonesia" ||
        q == "indie indonesia" ||
        q == "trending" ||
        q == "pop" ||
        q == "dangdut" ||
        q == "koplo"
      ) {
        directory
      } else {
        val exactOrPartial =
          directory.filter {
            it.name.lowercase().contains(q) ||
              it.searchAlias.lowercase().contains(q) ||
              it.genre.lowercase().contains(q)
          }
        if (exactOrPartial.isNotEmpty()) exactOrPartial else directory.take(12)
      }
    return filtered.map { entry ->
      val encoded = URLEncoder.encode(entry.searchAlias, "UTF-8").replace("+", "%20")
      SpotifyArtistUi(
        id = entry.id,
        name = entry.name,
        genre = entry.genre,
        followersCount = 1_500_000,
        imageUrl = null,
        spotifyUrl = "https://open.spotify.com/search/$encoded",
      )
    }
  }

  fun matchingOnlineArtists(query: String, region: CatalogRegion): List<OnlineArtistUi> {
    if (region == CatalogRegion.INTERNATIONAL) return emptyList()
    val q = query.trim().lowercase()
    val filtered =
      if (q.isBlank() ||
        q == "pop indonesia" ||
        q == "indie indonesia" ||
        q == "trending" ||
        q == "pop" ||
        q == "dangdut" ||
        q == "koplo"
      ) {
        directory
      } else {
        val exactOrPartial =
          directory.filter {
            it.name.lowercase().contains(q) ||
              it.searchAlias.lowercase().contains(q) ||
              it.genre.lowercase().contains(q)
          }
        if (exactOrPartial.isNotEmpty()) exactOrPartial else directory.take(12)
      }
    return filtered.map { entry ->
      OnlineArtistUi(
        id = entry.id,
        name = entry.name,
        handle = entry.searchAlias.lowercase().replace(" ", ""),
        followerCount = 1_500_000,
        trackCount = 50,
        avatarUrl = null,
      )
    }
  }
}
