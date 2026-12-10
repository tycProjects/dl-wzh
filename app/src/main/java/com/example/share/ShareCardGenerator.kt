package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.local.SongEntity
import com.example.player.LyricsParser
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ShareCardGenerator {
  private const val CARD_WIDTH = 1080
  private const val CARD_HEIGHT = 1350

  suspend fun generateShareCardBitmap(
    context: Context,
    song: SongEntity,
    badgeLabel: String = "SEDANG DIPUTAR DI ALUN",
  ): Bitmap =
    withContext(Dispatchers.IO) {
      val coverBitmap = loadCoverBitmap(context, song)
      renderCardBitmap(song, coverBitmap, badgeLabel)
    }

  private suspend fun loadCoverBitmap(context: Context, song: SongEntity): Bitmap? {
    if (!song.coverUri.isNullOrBlank()) {
      val remoteBitmap =
        runCatching {
          val loader = ImageLoader(context)
          val request =
            ImageRequest.Builder(context)
              .data(song.coverUri)
              .allowHardware(false)
              .size(760, 760)
              .build()
          val result = loader.execute(request)
          (result as? SuccessResult)?.drawable?.toBitmap(config = Bitmap.Config.ARGB_8888)
        }
          .getOrNull()
      if (remoteBitmap != null) return remoteBitmap
    }

    if (!song.coverResName.isNullOrBlank()) {
      val resId = context.resources.getIdentifier(song.coverResName, "drawable", context.packageName)
      if (resId != 0) {
        val decoded = runCatching { BitmapFactory.decodeResource(context.resources, resId) }.getOrNull()
        if (decoded != null) return decoded
        val drawableBitmap =
          runCatching {
            androidx.core.content.ContextCompat.getDrawable(context, resId)
              ?.toBitmap(width = 760, height = 760, config = Bitmap.Config.ARGB_8888)
          }
            .getOrNull()
        if (drawableBitmap != null) return drawableBitmap
      }
    }
    return null
  }

  private fun renderCardBitmap(
    song: SongEntity,
    coverBitmap: Bitmap?,
    badgeLabel: String,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val accent = song.accentHex.toInt() or 0xFF000000.toInt()
    val deepTop = darkenColor(accent, 0.22f)
    val deepBottom = Color.rgb(12, 13, 22)

    // Background gradient
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            CARD_WIDTH.toFloat(),
            CARD_HEIGHT.toFloat(),
            intArrayOf(deepTop, Color.rgb(18, 20, 34), deepBottom),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

    // Ambient glow orbs
    val orbPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            CARD_WIDTH * 0.8f,
            CARD_HEIGHT * 0.22f,
            460f,
            withAlpha(accent, 110),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawCircle(CARD_WIDTH * 0.8f, CARD_HEIGHT * 0.22f, 460f, orbPaint)

    val orb2Paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            CARD_WIDTH * 0.2f,
            CARD_HEIGHT * 0.82f,
            420f,
            withAlpha(Color.rgb(56, 189, 248), 75),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawCircle(CARD_WIDTH * 0.2f, CARD_HEIGHT * 0.82f, 420f, orb2Paint)

    // Inner glass card surface
    val cardRect = RectF(72f, 84f, CARD_WIDTH - 72f, CARD_HEIGHT - 84f)
    val cardPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 22, 24, 38)
      }
    canvas.drawRoundRect(cardRect, 54f, 54f, cardPaint)

    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        shader =
          LinearGradient(
            cardRect.left,
            cardRect.top,
            cardRect.right,
            cardRect.bottom,
            Color.argb(115, 255, 255, 255),
            withAlpha(accent, 120),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRoundRect(cardRect, 54f, 54f, borderPaint)

    // Top badge pill
    val badgePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(accent, 65)
      }
    val badgeRect = RectF(132f, 136f, 590f, 196f)
    canvas.drawRoundRect(badgeRect, 30f, 30f, badgePaint)
    val badgeBorder =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = withAlpha(accent, 190)
      }
    canvas.drawRoundRect(badgeRect, 30f, 30f, badgeBorder)

    val badgeTextPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
      }
    canvas.drawText(badgeLabel.uppercase(), 164f, 175f, badgeTextPaint)

    // Cover artwork box
    val artLeft = 148f
    val artTop = 242f
    val artSize = CARD_WIDTH - 296f // 784px
    val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)

    val shadowPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(accent, 100)
        setShadowLayer(42f, 0f, 20f, Color.argb(180, 0, 0, 0))
      }
    canvas.drawRoundRect(artRect, 42f, 42f, shadowPaint)

    val clipPath = android.graphics.Path().apply { addRoundRect(artRect, 42f, 42f, android.graphics.Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(clipPath)
    if (coverBitmap != null) {
      val srcSize = min(coverBitmap.width, coverBitmap.height)
      val srcX = (coverBitmap.width - srcSize) / 2
      val srcY = (coverBitmap.height - srcSize) / 2
      val srcRect = android.graphics.Rect(srcX, srcY, srcX + srcSize, srcY + srcSize)
      canvas.drawBitmap(coverBitmap, srcRect, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
    } else {
      val fallbackArtPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader =
            LinearGradient(
              artRect.left,
              artRect.top,
              artRect.right,
              artRect.bottom,
              accent,
              darkenColor(accent, 0.35f),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawRect(artRect, fallbackArtPaint)
      val notePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(225, 255, 255, 255)
          textSize = 220f
          textAlign = Paint.Align.CENTER
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      canvas.drawText("♪", artRect.centerX(), artRect.centerY() + 75f, notePaint)
    }
    canvas.restore()

    // Song Title (max 2 lines)
    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 54f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val titleLayout =
      StaticLayout.Builder.obtain(
          song.title,
          0,
          song.title.length,
          titlePaint,
          (CARD_WIDTH - 264),
        )
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(2)
        .setEllipsize(android.text.TextUtils.TruncateAt.END)
        .build()

    canvas.save()
    canvas.translate(132f, 1068f)
    titleLayout.draw(canvas)
    canvas.restore()

    // Artist & Album
    val artistY = 1068f + titleLayout.height + 16f
    val artistPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 226, 232, 240)
        textSize = 34f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
      }
    val artistLine =
      if (song.album.isNotBlank() && !song.album.equals("Single", ignoreCase = true)) {
        "${song.artist} • ${song.album}"
      } else {
        song.artist
      }
    val artistLayout =
      StaticLayout.Builder.obtain(artistLine, 0, artistLine.length, artistPaint, CARD_WIDTH - 264)
        .setMaxLines(1)
        .setEllipsize(android.text.TextUtils.TruncateAt.END)
        .build()
    canvas.save()
    canvas.translate(132f, artistY)
    artistLayout.draw(canvas)
    canvas.restore()

    // Footer waveform bars + Alun brand + duration
    val footerY = CARD_HEIGHT - 134f
    val barHeights = listOf(16f, 34f, 24f, 44f, 28f, 38f, 20f, 30f)
    val barPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
      }
    barHeights.forEachIndexed { idx, h ->
      val bx = 132f + idx * 14f
      val barRect = RectF(bx, footerY - h / 2f, bx + 8f, footerY + h / 2f)
      canvas.drawRoundRect(barRect, 4f, 4f, barPaint)
    }

    val brandPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    canvas.drawText("Wavely", 260f, footerY + 10f, brandPaint)

    val durationText = "${song.genre} • ${LyricsParser.formatTime(max(song.durationMs, 180_000L))}"
    val durPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 203, 213, 225)
        textSize = 26f
        textAlign = Paint.Align.RIGHT
      }
    canvas.drawText(durationText, CARD_WIDTH - 132f, footerY + 9f, durPaint)

    return bmp
  }

  suspend fun saveShareCardToCache(
    context: Context,
    bitmap: Bitmap,
    songTitle: String,
  ): Uri =
    withContext(Dispatchers.IO) {
      val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
      dir.listFiles()?.forEach { oldFile ->
        if (System.currentTimeMillis() - oldFile.lastModified() > 300_000L) {
          oldFile.delete()
        }
      }
      val safeName =
        songTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "wavely_track" }
      val file = File(dir, "share_${safeName}_${System.currentTimeMillis()}.png")
      FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
      }
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

  fun launchShareIntent(
    context: Context,
    imageUri: Uri,
    song: SongEntity,
    chooserTitle: String,
  ) {
    val caption = "🎵 ${song.title} — ${song.artist} • Wavely"
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, imageUri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }

  private fun darkenColor(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }

  private fun withAlpha(color: Int, alpha: Int): Int =
    Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
