package app.tonex.wallet.ui

import android.content.*
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.tonex.wallet.R
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date

tailrec fun Context.findActivity(): FragmentActivity = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> error("No activity")
}
fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

fun shortAddr(a: String) = if (a.length > 14) a.take(6) + "…" + a.takeLast(6) else a
private val friendly = Regex("^[A-Za-z0-9_-]{48}\$")
private val raw = Regex("^-?[0-9]:[0-9a-fA-F]{64}\$")
fun isValidAddress(a: String) = friendly.matches(a) || raw.matches(a)
fun fmtTime(sec: Long): String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(sec * 1000))
fun fmtUsd(v: Double) = "\$" + "%,.2f".format(v)
fun fmtAmt(v: Double) = if (v >= 1000) "%,.2f".format(v) else "%.4f".format(v).trimEnd('0').trimEnd('.').ifEmpty { "0" }

fun Context.openUrl(url: String) {
    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (_: ActivityNotFoundException) { toast(getString(R.string.no_app)) }
}
fun Context.copy(text: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("tonex", text))
    toast(getString(R.string.copied))
}
fun Context.share(text: String) = startActivity(Intent.createChooser(
    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
fun paste(ctx: Context): String =
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()

/** Official `ton://transfer` deep link — the user's wallet app (Telegram Wallet, Tonkeeper…) signs & sends. */
fun tonLink(addr: String, nano: Long?, comment: String?, jetton: String? = null): String {
    val p = mutableListOf<String>()
    if (nano != null) p += "amount=$nano"
    if (!comment.isNullOrBlank()) p += "text=" + URLEncoder.encode(comment, "UTF-8")
    if (jetton != null) p += "jetton=$jetton"
    return "ton://transfer/$addr" + if (p.isEmpty()) "" else "?" + p.joinToString("&")
}

fun qrBitmap(text: String, size: Int = 640): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (m[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
    return bmp
}

/** Every financial operation goes through device authentication (biometrics or screen lock). */
fun Context.canBiometric() = BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

fun FragmentActivity.authenticate(title: String, onOk: () -> Unit, onFail: (String) -> Unit, bioOnly: Boolean = false) {
    val flags = if (bioOnly) BIOMETRIC_WEAK else BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    if (BiometricManager.from(this).canAuthenticate(flags) != BiometricManager.BIOMETRIC_SUCCESS) {
        onFail(getString(R.string.no_auth)); return
    }
    val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
        override fun onAuthenticationError(code: Int, msg: CharSequence) = onFail(msg.toString())
    })
    prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(flags)
        .apply { if (bioOnly) setNegativeButtonText(getString(R.string.use_passcode)) }.build())
}
