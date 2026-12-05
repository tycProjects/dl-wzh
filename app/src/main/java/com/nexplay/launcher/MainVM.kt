package com.nexplay.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexplay.launcher.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File

enum class Screen { Home, Android, Settings, Play, Handheld }

class MainVM(app: Application) : AndroidViewModel(app) {
    private val repo = PrefsRepo(app)

    val prefs: StateFlow<Prefs?> =
        repo.flow.map<Prefs, Prefs?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val apps = MutableStateFlow<List<AppInfo>>(emptyList())
    var screen by mutableStateOf(Screen.Home)
    // Memoria de selección por modo: se conserva al entrar/salir de menús y Ajustes
    var pTab by mutableIntStateOf(-1)
    var pTop by mutableIntStateOf(0)
    var pRow by mutableIntStateOf(0)
    var pBottom by mutableIntStateOf(0)
    var pBottomMode by mutableIntStateOf(0)
    var hTi by mutableIntStateOf(0)
    var hRow by mutableIntStateOf(0)
    var hBi by mutableIntStateOf(0)

    /** Pantalla a la que vuelve Ajustes (Play/Portátil/Inicio). */
    private var returnTo = Screen.Home

    fun goSettings() {
        returnTo = if (screen == Screen.Play || screen == Screen.Handheld) screen else Screen.Home
        screen = Screen.Settings
    }

    fun back() { screen = if (screen == Screen.Settings) returnTo else Screen.Home }

    private var job: Job? = null
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) = refresh()
    }

    init {
        refresh()
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(app, receiver, f, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onCleared() {
        getApplication<Application>().unregisterReceiver(receiver)
    }

    /** Recarga la lista de apps fuera del hilo principal. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            delay(150) // agrupa ráfagas de eventos de instalación
            apps.value = withContext(Dispatchers.Default) { AppRepository.load(getApplication()) }
        }
    }

    private fun edit(b: suspend PrefsRepo.() -> Unit) { viewModelScope.launch { repo.b() } }

    fun setLang(v: String) = edit { setLang(v) }
    fun setTheme(v: String) = edit { setTheme(v) }
    fun setLock(v: Boolean) = edit { setLock(v) }
    fun setSort(v: Boolean) = edit { setSort(v) }
    fun setShape(v: String) = edit { setShape(v) }
    fun setSetup(v: Boolean) = edit { setSetup(v) }
    fun toggle(k: SetKey, pkg: String) = edit { toggle(k, pkg) }
    fun setAll(k: SetKey, pkgs: Set<String>) = edit { setAll(k, pkgs) }
    fun saveSite(s: Site) = edit { saveSite(s) }
    fun deleteSite(id: String) = edit { deleteSite(id) }

    fun setSound(v: Boolean) = edit { setSound(v) }
    fun setProfiles(list: List<Profile>, idx: Int) = edit { setProfiles(list, idx) }

    /** Abre una app real de Android y la registra en "recientes". */
    fun launchApp(ctx: Context, pkg: String, l: String) {
        edit { touchRecent(pkg) }
        openApp(ctx, pkg, l)
    }

    fun clearBackground() {
        val old = prefs.value?.bg
        edit { setBg(null) }
        old?.let { File(it).delete() }
    }

    /** Copia el fondo elegido al almacenamiento interno (no depende de permisos persistentes). */
    fun importBackground(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var s = 1
                while (o.outWidth / s > 1920 || o.outHeight / s > 1920) s *= 2
                val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
                }
                if (bmp != null) {
                    val f = File(ctx.filesDir, "bg_${System.currentTimeMillis()}.jpg")
                    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    val old = prefs.value?.bg
                    repo.setBg(f.absolutePath)
                    old?.let { File(it).delete() }
                }
            }
        }
    }
}
