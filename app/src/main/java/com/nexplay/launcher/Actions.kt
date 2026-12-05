package com.nexplay.launcher

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Patterns
import android.widget.Toast

const val CHROME = "com.android.chrome"
const val PLAY = "com.android.vending"

fun tr(l: String, es: String, en: String) = if (l == "en") en else es

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

fun openApp(ctx: Context, pkg: String, l: String) {
    val i = ctx.packageManager.getLaunchIntentForPackage(pkg)
    if (i == null) toast(ctx, tr(l, "Aplicación no disponible", "App not available"))
    else runCatching { ctx.startActivity(i) }.onFailure { toast(ctx, tr(l, "No se pudo abrir", "Could not open")) }
}

fun openChrome(ctx: Context, l: String) {
    if (ctx.packageManager.getLaunchIntentForPackage(CHROME) == null)
        toast(ctx, tr(l, "Chrome no está instalado", "Chrome is not installed"))
    else openApp(ctx, CHROME, l)
}

fun openPlay(ctx: Context, l: String) {
    if (ctx.packageManager.getLaunchIntentForPackage(PLAY) == null)
        toast(ctx, tr(l, "Google Play no está disponible en este dispositivo", "Google Play is not available on this device"))
    else openApp(ctx, PLAY, l)
}

fun openUrlInChrome(ctx: Context, url: String, l: String) {
    val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(CHROME)
    try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) {
        toast(ctx, tr(l, "Chrome no está instalado", "Chrome is not installed"))
    }
}

fun openAppInfo(ctx: Context, pkg: String) = runCatching {
    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
}

fun openAndroidSettings(ctx: Context) = runCatching { ctx.startActivity(Intent(Settings.ACTION_SETTINGS)) }

/** Pide el rol HOME (API 29+) o abre los ajustes de app predeterminada. */
fun requestDefaultLauncher(ctx: Context, launch: (Intent) -> Unit) {
    if (Build.VERSION.SDK_INT >= 29) {
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)); return
        }
    }
    try { ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
    catch (e: Exception) { openAndroidSettings(ctx) }
}

/** Devuelve la URL normalizada (https por defecto) o null si no es válida. */
fun normalizeUrl(raw: String): String? {
    var s = raw.trim()
    if (s.isEmpty() || s.contains(' ')) return null
    if (!s.contains("://")) s = "https://$s"
    val uri = Uri.parse(s)
    if (uri.scheme != "http" && uri.scheme != "https") return null
    val host = uri.host ?: return null
    if (!host.contains('.')) return null
    return if (Patterns.WEB_URL.matcher(s).matches()) s else null
}
