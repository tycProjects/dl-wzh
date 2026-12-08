package com.tournament.user.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.tournament.user.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Only the login token + FCM token are stored locally. All app data lives on the server. */
object Session {
    private lateinit var sp: android.content.SharedPreferences
    private val _loggedIn = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _loggedIn
    fun init(c: Context) {
        if (::sp.isInitialized) return
        sp = c.applicationContext.getSharedPreferences("session", Context.MODE_PRIVATE)
        _loggedIn.value = token != null
    }
    var token: String?
        get() = sp.getString("token", null)
        set(v) { sp.edit().apply { if (v == null) remove("token") else putString("token", v) }.apply(); _loggedIn.value = v != null }
    var fcm: String?
        get() = sp.getString("fcm", null)
        set(v) { sp.edit().putString("fcm", v).apply() }
    fun logout() { token = null }
}

object Repo {
    private val gson = Gson()
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { ch ->
                val b = ch.request().newBuilder()
                Session.token?.let { b.header("Authorization", "Bearer $it") }
                val res = ch.proceed(b.build())
                if (res.code == 401 && Session.token != null) Session.logout()   // expired / banned -> back to login
                res
            }.build()
    }
    val api: Api by lazy {
        Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL + "api/v1/").client(http)
            .addConverterFactory(GsonConverterFactory.create(gson)).build().create(Api::class.java)
    }

    /** Runs a call and turns any failure into a readable message. */
    suspend fun <T> call(block: suspend Api.() -> T): Result<T> = try {
        Result.success(api.block())
    } catch (e: HttpException) {
        val msg = try { JsonParser.parseString(e.response()?.errorBody()?.string() ?: "").asJsonObject.get("error").asString } catch (_: Exception) { "Server error (${e.code()})" }
        Result.failure(Exception(msg))
    } catch (e: IOException) {
        Result.failure(Exception("No internet connection"))
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: "Something went wrong"))
    }
}
