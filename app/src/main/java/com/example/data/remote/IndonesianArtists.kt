package com.example.data.remote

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
      CuratedArtistEntry("id_rossa", "Rossa", "Pop Ballad", "Rossa", 0xFFEC4899),
      CuratedArtistEntry("id_judika", "Judika", "Pop Rock", "Judika", 0xFFDC2626),
      CuratedArtistEntry("id_budi_doremi", "Budi Doremi", "Pop Akustik", "Budi Doremi", 0xFF10B981),
      CuratedArtistEntry("id_fabio_asher", "Fabio Asher", "Pop Ballad", "Fabio Asher", 0xFF6366F1),
      CuratedArtistEntry("id_anggi_marito", "Anggi Marito", "Pop Indonesia", "Anggi Marito", 0xFF8B5CF6),
      CuratedArtistEntry("id_keisya_levronka", "Keisya Levronka", "Pop Ballad", "Keisya Levronka", 0xFF0EA5E9),
      CuratedArtistEntry("id_ziva_magnolya", "Ziva Magnolya", "Pop / R&B", "Ziva Magnolya", 0xFFF43F5E),
      CuratedArtistEntry("id_marion_jola", "Marion Jola", "Pop / R&B", "Marion Jola", 0xFFA855F7),
      CuratedArtistEntry("id_feby_putri", "Feby Putri", "Indie Folk", "Feby Putri", 0xFF14B8A6),
      CuratedArtistEntry("id_dere", "Dere", "Indie Pop", "Dere", 0xFF22C55E),
      CuratedArtistEntry("id_idgitaf", "Idgitaf", "Indie Pop", "Idgitaf", 0xFFEAB308),
      CuratedArtistEntry("id_danilla", "Danilla", "Indie Jazz", "Danilla", 0xFF78716C),
      CuratedArtistEntry("id_efek_rumah_kaca", "Efek Rumah Kaca", "Indie Rock", "Efek Rumah Kaca", 0xFFB91C1C),
      CuratedArtistEntry("id_banda_neira", "Banda Neira", "Folk Akustik", "Banda Neira", 0xFF0D9488),
      CuratedArtistEntry("id_barasuara", "Barasuara", "Indie Rock", "Barasuara", 0xFFEA580C),
      CuratedArtistEntry("id_lomba_sihir", "Lomba Sihir", "Indie Pop", "Lomba Sihir", 0xFF9333EA),
      CuratedArtistEntry("id_soegi_bornean", "Soegi Bornean", "Folk Pop", "Soegi Bornean", 0xFF059669),
      CuratedArtistEntry("id_dialog_dini_hari", "Dialog Dini Hari", "Folk Bali", "Dialog Dini Hari", 0xFFD97706),
      CuratedArtistEntry("id_nosstress", "Nosstress", "Folk Akustik", "Nosstress", 0xFF65A30D),
      CuratedArtistEntry("id_silampukau", "Silampukau", "Folk Surabaya", "Silampukau", 0xFF0284C7),
      CuratedArtistEntry("id_jason_ranti", "Jason Ranti", "Folk / Balada", "Jason Ranti", 0xFFCA8A04),
      CuratedArtistEntry("id_iwan_fals", "Iwan Fals", "Folk / Balada", "Iwan Fals", 0xFF991B1B),
      CuratedArtistEntry("id_chrisye", "Chrisye", "Pop Klasik Indonesia", "Chrisye", 0xFF4F46E5),
      CuratedArtistEntry("id_glenn_fredly", "Glenn Fredly", "Pop / Soul", "Glenn Fredly", 0xFF0369A1),
      CuratedArtistEntry("id_nike_ardilla", "Nike Ardilla", "Slow Rock 90s", "Nike Ardilla", 0xFFBE185D),
      CuratedArtistEntry("id_peterpan", "Peterpan", "Pop Rock", "Peterpan", 0xFF1D4ED8),
      CuratedArtistEntry("id_ungu", "Ungu", "Pop Rock", "Ungu", 0xFF7E22CE),
      CuratedArtistEntry("id_nidji", "Nidji", "Pop Alternatif", "Nidji", 0xFF2563EB),
      CuratedArtistEntry("id_d_masiv", "d'Masiv", "Pop Rock", "d'Masiv", 0xFF0284C7),
      CuratedArtistEntry("id_geisha", "Geisha", "Pop Rock", "Geisha", 0xFFDB2777),
      CuratedArtistEntry("id_last_child", "Last Child", "Pop Punk / Rock", "Last Child", 0xFF475569),
      CuratedArtistEntry("id_vierratale", "Vierratale", "Pop Rock", "Vierratale", 0xFFC026D3),
      CuratedArtistEntry("id_ran", "RAN", "Pop / Funk", "RAN", 0xFFF59E0B),
      CuratedArtistEntry("id_hivi", "HIVI!", "Pop Ceria", "HIVI", 0xFF10B981),
      CuratedArtistEntry("id_the_changcuters", "The Changcuters", "Rock & Roll", "The Changcuters", 0xFFDC2626),
      CuratedArtistEntry("id_slank", "Slank", "Rock Indonesia", "Slank", 0xFFB91C1C),
      CuratedArtistEntry("id_gigi", "GIGI", "Pop Rock", "GIGI", 0xFF0F766E),
      CuratedArtistEntry("id_padi", "Padi", "Pop Rock", "Padi", 0xFF059669),
      CuratedArtistEntry("id_andmesh", "Andmesh Kamaleng", "Pop Ballad", "Andmesh", 0xFF0EA5E9),
      CuratedArtistEntry("id_armada", "Armada", "Pop Melayu", "Armada", 0xFF2563EB),
      CuratedArtistEntry("id_wali", "Wali", "Pop Melayu", "Wali", 0xFF16A34A),
      CuratedArtistEntry("id_st12", "ST12", "Pop Melayu", "ST12", 0xFFCA8A04),
      CuratedArtistEntry("id_kangen_band", "Kangen Band", "Pop Melayu", "Kangen Band", 0xFFEA580C),
      CuratedArtistEntry("id_happy_asmara", "Happy Asmara", "Pop Jawa / Koplo", "Happy Asmara", 0xFFEC4899),
      CuratedArtistEntry("id_ndarboy_genk", "Ndarboy Genk", "Pop Jawa / Koplo", "Ndarboy Genk", 0xFF059669),
      CuratedArtistEntry("id_guyon_waton", "Guyon Waton", "Akustik Jawa", "Guyon Waton", 0xFFD97706),
      CuratedArtistEntry("id_aftershine", "Aftershine", "Pop Jawa", "Aftershine", 0xFF0284C7),
      CuratedArtistEntry("id_gilga_sahid", "Gilga Sahid", "Pop Jawa / Koplo", "Gilga Sahid", 0xFF7C3AED),
      CuratedArtistEntry("id_viavallen", "Via Vallen", "Dangdut Koplo", "Via Vallen", 0xFFF43F5E),
      CuratedArtistEntry("id_nellakharisma", "Nella Kharisma", "Dangdut Koplo", "Nella Kharisma", 0xFFD946EF),
      CuratedArtistEntry("id_rhoma_irama", "Rhoma Irama", "Dangdut Legendaris", "Rhoma Irama", 0xFFB45309),
      CuratedArtistEntry("id_didikempot", "Didi Kempot", "Campursari", "Didi Kempot", 0xFF0F766E),
      CuratedArtistEntry("id_doel_sumbang", "Doel Sumbang", "Pop Sunda", "Doel Sumbang", 0xFF16A34A),
      CuratedArtistEntry("id_darso", "Darso", "Pop Sunda", "Darso", 0xFF65A30D),
      CuratedArtistEntry("id_white_shoes", "White Shoes & The Couples Company", "Indie Vintage", "White Shoes", 0xFFE11D48),
      CuratedArtistEntry("id_sore", "SORE", "Indie Pop", "SORE Jakarta", 0xFF64748B),
      CuratedArtistEntry("id_mocca", "Mocca", "Indie Swing Pop", "Mocca", 0xFFF59E0B),
      CuratedArtistEntry("id_stars_rabbit", "Stars and Rabbit", "Indie Folk", "Stars and Rabbit", 0xFF8B5CF6),
      CuratedArtistEntry("id_elephant_kind", "Elephant Kind", "Indie Electronic", "Elephant Kind", 0xFF06B6D4),
      CuratedArtistEntry("id_dipha_barus", "Dipha Barus", "Electronic / House ID", "Dipha Barus", 0xFF6366F1),
      CuratedArtistEntry("id_weird_genius", "Weird Genius", "EDM Indonesia", "Weird Genius", 0xFFEC4899),
      CuratedArtistEntry("id_rich_brian", "Rich Brian", "Hip-Hop Indonesia", "Rich Brian", 0xFF18181B),
      CuratedArtistEntry("id_ramengvrl", "RAMENGVRL", "Hip-Hop / Rap ID", "RAMENGVRL", 0xFFDC2626),
      CuratedArtistEntry("id_saykoji", "Saykoji", "Hip-Hop Indonesia", "Saykoji", 0xFF0284C7),
      CuratedArtistEntry("id_tuan_tigabelas", "Tuan Tigabelas", "Hip-Hop Indonesia", "Tuan Tigabelas", 0xFF475569),
      CuratedArtistEntry("id_laleilmanino", "Laleilmanino", "Pop / Groove", "Laleilmanino", 0xFF0EA5E9),
      CuratedArtistEntry("id_diskoria", "Diskoria", "Disko Indonesia", "Diskoria", 0xFFD946EF),
    )

  /**
   * 128 curated Indonesian search waves across regional genres, cities, moods, and artists.
   * Stepping through waves + sub-offsets exposes 10,000+ unique playable Indonesian tracks.
   */
  val indonesianCatalogWaves: List<String> =
    listOf(
      "Pop Indonesia",
      "Indonesia",
      "Jakarta",
      "Indie Indonesia",
      "Lofi Indonesia",
      "Bandung",
      "Yogyakarta",
      "Surabaya",
      "Bali",
      "Dangdut",
      "Koplo",
      "Pop Jawa",
      "Campursari",
      "Hindia",
      "Tulus",
      "Nadin Amizah",
      "Raim Laode",
      "Bernadya",
      "Mahalini",
      "Juicy Luicy",
      "Fourtwnty",
      "Pamungkas",
      "Sal Priadi",
      "Tiara Andini",
      "Lyodra",
      "Dewa 19",
      "Sheila On 7",
      "NOAH",
      "Denny Caknan",
      "Happy Asmara",
      "Ndarboy Genk",
      "Guyon Waton",
      "Fiersa Besari",
      "Kunto Aji",
      "Reality Club",
      "Payung Teduh",
      "Virgoun",
      "Raisa",
      "Yura Yunita",
      "Isyana Sarasvati",
      "Afgan",
      "Rossa",
      "Judika",
      "Budi Doremi",
      "Fabio Asher",
      "Rizky Febian",
      "Feby Putri",
      "Dere",
      "Idgitaf",
      "Danilla",
      "Efek Rumah Kaca",
      "Banda Neira",
      "Barasuara",
      "Lomba Sihir",
      "Soegi Bornean",
      "Iwan Fals",
      "Chrisye",
      "Glenn Fredly",
      "Peterpan",
      "Ungu",
      "Nidji",
      "Armada",
      "Wali",
      "ST12",
      "Slank",
      "Padi",
      "Maliq",
      "HIVI",
      "RAN",
      "Andmesh",
      "Nadhif Basalamah",
      "Feast",
      "Enau",
      "Ari Lesmana",
      "Gloria Jessica",
      "Al Ghazali",
      "Mocca",
      "White Shoes",
      "Dipha Barus",
      "Weird Genius",
      "Diskoria",
      "Rich Brian",
      "RAMENGVRL",
      "Saykoji",
      "Indo Pop",
      "Indo Rock",
      "Indo Rap",
      "Indo Hip Hop",
      "Indo R&B",
      "Indo Jazz",
      "Akustik Indonesia",
      "Galau Indonesia",
      "Senja",
      "Nusantara",
      "Keroncong",
      "Gamelan",
      "Sunda",
      "Pop Sunda",
      "Minang",
      "Lagu Minang",
      "Batak",
      "Lagu Batak",
      "Melayu",
      "Pop Melayu",
      "Ambon",
      "Papua",
      "Manado",
      "Makassar",
      "Bugis",
      "Medan",
      "Semarang",
      "Malang",
      "Solo",
      "Aceh",
      "Banjar",
      "Palembang",
      "Lampung",
      "Funkot",
      "Jedag Jedug",
      "Breakbeat Indonesia",
      "Remix Indonesia",
      "DJ Indonesia",
      "Sholawat",
      "Nasyid Indonesia",
      "Didi Kempot",
      "Via Vallen",
      "Rhoma Irama",
      "Lagu Daerah",
    )

  const val MAX_INDONESIAN_CATALOG_CAPACITY = 10_000
  const val MAX_INDONESIAN_WAVE_PAGES = 250

  fun indonesianWaveBatch(waveIndex: Int, batchSize: Int = 4): List<String> {
    val total = indonesianCatalogWaves.size
    if (total == 0) return listOf("Pop Indonesia")
    val safeIndex = waveIndex.coerceAtLeast(0)
    val count = batchSize.coerceIn(1, 6)
    return (0 until count).map { offset ->
      indonesianCatalogWaves[(safeIndex * count + offset) % total]
    }
  }

  fun isIndonesianCatalogQuery(rawQuery: String, region: CatalogRegion): Boolean {
    if (region == CatalogRegion.INDONESIA) return true
    val q = rawQuery.trim().lowercase()
    return q in setOf(
      "pop indonesia",
      "indie indonesia",
      "indonesia",
      "lagu indonesia",
      "musik indonesia",
      "10.000+ indonesia",
      "dangdut",
      "dangdut / koplo",
      "koplo",
      "pop jawa",
      "campursari",
      "keroncong",
      "gamelan",
      "pop sunda",
      "lagu minang",
      "lagu batak",
      "pop melayu",
      "lofi indonesia",
      "remix indonesia",
      "funkot",
      "jedag jedug",
    )
  }

  val quickGenreAndArtistChips: List<String> =
    listOf(
      "Pop Indonesia",
      "10.000+ Indonesia",
      "Indie Indonesia",
      "Dangdut",
      "Koplo",
      "Pop Jawa",
      "Lofi Indonesia",
      "Remix Indonesia",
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
      "Denny Caknan",
      "Diskoria",
      "Jakarta",
      "Bali",
      "Yogyakarta",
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
        q == "10.000+ indonesia" ||
        q == "indonesia" ||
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
        if (exactOrPartial.isNotEmpty()) exactOrPartial else directory.take(18)
      }
    return filtered.map { entry ->
      SpotifyArtistUi(
        id = entry.id,
        name = entry.name,
        genre = entry.genre,
        followersCount = 1_500_000,
        imageUrl = null,
        spotifyUrl = null,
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
        q == "10.000+ indonesia" ||
        q == "indonesia" ||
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
        if (exactOrPartial.isNotEmpty()) exactOrPartial else directory.take(18)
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
