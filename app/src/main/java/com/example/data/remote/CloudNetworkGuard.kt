package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.FirebaseNetworkException
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

class OfflineNetworkException(message: String) : IOException(message)

object CloudNetworkGuard {
  fun isOnline(context: Context?): Boolean {
    if (context == null) return true
    return try {
      val cm =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
          as? ConnectivityManager ?: return true
      val activeNetwork = cm.activeNetwork ?: return false
      val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: SecurityException) {
      true
    } catch (_: Exception) {
      true
    }
  }

  fun isSafeHttpUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val clean = url.trim().lowercase()
    return clean.startsWith("https://") || clean.startsWith("http://")
  }

  fun isNetworkFailure(t: Throwable): Boolean =
    t is OfflineNetworkException ||
      t is UnknownHostException ||
      t is SocketTimeoutException ||
      t is ConnectException ||
      t is SSLException ||
      t is FirebaseNetworkException ||
      t is IOException

  fun mapRestErrorMessage(t: Throwable, isIndonesian: Boolean = true): String =
    when (t) {
      is OfflineNetworkException ->
        if (isIndonesian) "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda."
        else "No internet connection. Please check your Wi-Fi or mobile data."
      is SocketTimeoutException ->
        if (isIndonesian) "Koneksi ke server melebihi batas waktu. Coba lagi sebentar."
        else "Server connection timed out. Please try again shortly."
      is UnknownHostException, is ConnectException ->
        if (isIndonesian) "Server musik sedang tidak dapat dijangkau. Periksa koneksi Anda."
        else "Unable to reach the music server. Please check your internet connection."
      is SSLException ->
        if (isIndonesian) "Koneksi aman (SSL) gagal dibuat. Periksa tanggal perangkat atau jaringan."
        else "Secure connection failed. Please check device date or network."
      is HttpException ->
        if (isIndonesian) "Layanan API mengembalikan status ${t.code()}. Silakan coba lagi."
        else "Music API returned HTTP ${t.code()}. Please try again."
      is JsonDataException, is JsonEncodingException ->
        if (isIndonesian) "Format data JSON dari server tidak sesuai."
        else "Unexpected JSON response format from server."
      else ->
        t.localizedMessage?.takeIf { it.isNotBlank() }
          ?: if (isIndonesian) "Terjadi kendala jaringan saat memuat data."
          else "A network error occurred while loading data."
    }

  suspend inline fun <T> safeRestCall(
    context: Context? = null,
    isIndonesian: Boolean = true,
    crossinline block: suspend () -> T,
  ): Result<T> {
    if (context != null && !isOnline(context)) {
      return Result.failure(
        OfflineNetworkException(
          if (isIndonesian) "Perangkat sedang offline. Aktifkan internet untuk streaming & REST API."
          else "Device is offline. Connect to the internet for streaming and REST API."
        )
      )
    }
    return try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(IOException(mapRestErrorMessage(e, isIndonesian), e))
    }
  }
}
