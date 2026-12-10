package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlunDatabase
import com.example.data.local.MusicRepository
import com.example.data.local.SongEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var db: AlunDatabase
  private lateinit var repository: MusicRepository

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, AlunDatabase::class.java).allowMainThreadQueries().build()
    repository = MusicRepository(db.musicDao())
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun app_name_is_wavely_beta() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Wavely (beta)", appName)
  }

  @Test
  fun sqlite_crud_seed_create_update_delete_works() = runTest {
    repository.insertSong(
      SongEntity(
        title = "Pratinjau Pendek",
        artist = "Artis Lama",
        album = "Snippet",
        genre = "Pop",
        durationMs = 30_000L,
      )
    )
    val fullId =
      repository.insertSong(
        SongEntity(
          title = "Lagu Penuh Uji",
          artist = "Artis Uji",
          album = "Album Penuh",
          genre = "Pop",
          durationMs = 215_000L,
          isFavorite = false,
          lyrics = "[00:01.00] Uji lirik lagu penuh",
        )
      )
    assertTrue(fullId > 0L)

    repository.deleteShortPreviewSongs()
    val afterCleanup = repository.allSongs.first()
    assertEquals(1, afterCleanup.size)
    assertEquals(fullId, afterCleanup.first().id)

    val inserted = afterCleanup.first()
    repository.updateSong(inserted.copy(title = "Lagu Penuh Diperbarui"))
    val updated = repository.allSongs.first().first { it.id == fullId }
    assertEquals("Lagu Penuh Diperbarui", updated.title)

    repository.deleteSong(updated)
    val afterDelete = repository.allSongs.first()
    assertEquals(0, afterDelete.size)
  }

  @Test
  fun auth_helper_validates_gmail_and_rejects_malformed_emails() {
    assertTrue(com.example.data.remote.AuthHelper.isValidEmail("pengguna.alun@gmail.com"))
    assertTrue(com.example.data.remote.AuthHelper.isValidEmail("  user@yahoo.co.id "))
    org.junit.Assert.assertFalse(com.example.data.remote.AuthHelper.isValidEmail(""))
    org.junit.Assert.assertFalse(com.example.data.remote.AuthHelper.isValidEmail("bukan-email"))
    org.junit.Assert.assertFalse(com.example.data.remote.AuthHelper.isValidEmail("user@"))
  }

  @Test
  fun theme_preferences_persists_language_and_design_style() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.data.local.ThemePreferences(context)
    prefs.setAppLanguage(com.example.ui.theme.AppLanguage.ENGLISH_UK)
    prefs.setGlassBlurPercent(75f)
    assertEquals(com.example.ui.theme.AppLanguage.ENGLISH_UK, prefs.appLanguage.first())
    assertEquals(75f, prefs.glassBlurPercent.first(), 0.01f)
  }
}
