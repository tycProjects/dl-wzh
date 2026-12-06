package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.speech.tts.TextToSpeech
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.Calendar
import java.util.Locale
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

fun generateGoldenQrBitmap(content: String, sizePx: Int = 640): Bitmap {
  val hints =
    mapOf(
      EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
      EncodeHintType.MARGIN to 1,
    )
  val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
  val pixels = IntArray(sizePx * sizePx)
  val goldColor = AndroidColor.rgb(255, 215, 0)
  val blackColor = AndroidColor.rgb(0, 0, 0)
  for (y in 0 until sizePx) {
    val offset = y * sizePx
    for (x in 0 until sizePx) {
      pixels[offset + x] = if (matrix.get(x, y)) goldColor else blackColor
    }
  }
  return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
    setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
  }
}

fun decodeQrFromYuv(
  yuvBytes: ByteArray,
  width: Int,
  height: Int,
): String? {
  return try {
    val source = PlanarYUVLuminanceSource(yuvBytes, width, height, 0, 0, width, height, false)
    val bitmap = BinaryBitmap(HybridBinarizer(source))
    MultiFormatReader().decode(bitmap).text
  } catch (_: Exception) {
    null
  }
}

fun launchBiometricPrompt(
  activity: FragmentActivity,
  title: String,
  subtitle: String,
  onSuccess: () -> Unit,
  onError: (String) -> Unit,
) {
  val authenticators =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or
      BiometricManager.Authenticators.BIOMETRIC_WEAK or
      BiometricManager.Authenticators.DEVICE_CREDENTIAL

  val manager = BiometricManager.from(activity)
  if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
    onError("No biometric or device screen lock enrolled on this device.")
    return
  }

  val executor = ContextCompat.getMainExecutor(activity)
  val prompt =
    BiometricPrompt(
      activity,
      executor,
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          super.onAuthenticationError(errorCode, errString)
          onError(errString.toString())
        }
      },
    )

  val info =
    BiometricPrompt.PromptInfo.Builder()
      .setTitle(title)
      .setSubtitle(subtitle)
      .setAllowedAuthenticators(authenticators)
      .build()

  prompt.authenticate(info)
}

data class PrayerScheduleItem(
  val name: String,
  val timeFormatted: String,
  val isNext: Boolean,
)

fun computeDailyPrayerTimes(latitude: Double, longitude: Double): List<PrayerScheduleItem> {
  val cal = Calendar.getInstance()
  val dayOfYear = cal.get(Calendar.DAY_OF_YEAR).toDouble()
  val tzHours = cal.timeZone.getOffset(cal.timeInMillis) / 3_600_000.0
  val declinationRad = Math.toRadians(23.44 * sin(Math.toRadians((360.0 / 365.0) * (dayOfYear - 81.0))))
  val b = Math.toRadians((360.0 / 365.0) * (dayOfYear - 81.0))
  val eqTimeMin = 9.87 * sin(2 * b) - 7.53 * cos(b) - 1.5 * sin(b)
  val solarNoonHours = 12.0 + tzHours - (longitude / 15.0) - (eqTimeMin / 60.0)
  val latRad = Math.toRadians(latitude.coerceIn(-60.0, 60.0))

  fun hourAngleForAltitude(altDeg: Double): Double {
    val altRad = Math.toRadians(altDeg)
    val cosHa =
      (sin(altRad) - sin(latRad) * sin(declinationRad)) / (cos(latRad) * cos(declinationRad))
    val clamped = cosHa.coerceIn(-0.99, 0.99)
    return Math.toDegrees(acos(clamped)) / 15.0
  }

  val fajrH = solarNoonHours - hourAngleForAltitude(-18.0)
  val dhuhrH = solarNoonHours + 0.03
  val asrAltDeg = Math.toDegrees(atan(1.0 / (1.0 + tan(kotlin.math.abs(latRad - declinationRad)))))
  val asrH = solarNoonHours + hourAngleForAltitude(asrAltDeg)
  val maghribH = solarNoonHours + hourAngleForAltitude(-0.833)
  val ishaH = solarNoonHours + hourAngleForAltitude(-17.0)

  val nowHours = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0
  val rawList =
    listOf(
      "Fajr" to fajrH,
      "Dhuhr" to dhuhrH,
      "Asr" to asrH,
      "Maghrib" to maghribH,
      "Isha" to ishaH,
    )
  val nextIndex = rawList.indexOfFirst { it.second > nowHours }.let { if (it == -1) 0 else it }

  fun formatHours(h: Double): String {
    val norm = ((h % 24.0) + 24.0) % 24.0
    val hour24 = floor(norm).toInt()
    val mins = ((norm - hour24) * 60.0).toInt().coerceIn(0, 59)
    val amPm = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when (val h12 = hour24 % 12) {
      0 -> 12
      else -> h12
    }
    return "%02d:%02d %s".format(Locale.US, hour12, mins, amPm)
  }

  return rawList.mapIndexed { idx, (name, h) ->
    PrayerScheduleItem(name = name, timeFormatted = formatHours(h), isNext = idx == nextIndex)
  }
}

fun speakWithVoiceClone(
  tts: TextToSpeech?,
  text: String,
  languageCode: String,
  pitch: Float = 1.0f,
  rate: Float = 0.95f,
) {
  if (tts == null || text.isBlank()) return
  val locale =
    when (languageCode) {
      "sd" -> Locale("sd", "PK")
      "ps" -> Locale("ps", "AF")
      "ur" -> Locale("ur", "PK")
      else -> Locale.US
    }
  tts.language = locale
  tts.setPitch(pitch)
  tts.setSpeechRate(rate)
  tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "prime_voice_${System.currentTimeMillis()}")
}
