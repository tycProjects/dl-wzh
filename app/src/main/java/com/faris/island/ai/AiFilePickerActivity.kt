package com.faris.island.ai

import androidx.activity.ComponentActivity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.faris.island.core.IslandBus
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Proxy activity for the system file picker. The island overlay has no Activity
 * context, so picking needs a real activity that:
 *  1. Opens the system picker (GET_CONTENT — most stable from overlays)
 *  2. Copies the chosen URI into app memory **before** finishing (avoids grant revoke)
 *  3. Never crashes the host process on cancel / bad URI / OEM quirks
 */
class AiFilePickerActivity : ComponentActivity() {

    private var launchedPicker = false
    private var finishedCleanly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandBus.setAiTyping(true)
        if (savedInstanceState != null) {
            launchedPicker = true
            return
        }
        try {
            if (!launchPicker()) {
                toast("Tidak bisa membuka pemilih file.")
                done(keepTyping = false)
            }
        } catch (t: Throwable) {
            toast("Gagal membuka pemilih: ${t.message ?: "error"}")
            done(keepTyping = false)
        }
    }

    private fun launchPicker(): Boolean {
        // Prefer plain GET_CONTENT without createChooser — chooser has crashed on some OEMs
        // when started from an accessibility-triggered activity.
        // STAGE224: EXTRA_ALLOW_MULTIPLE — pemilihan ganda didukung bila picker penyedia mendukung.
        val intents = listOf(
            Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        )
        for (intent in intents) {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_PICK)
                launchedPicker = true
                return true
            } catch (_: Throwable) {
                // try next
            }
        }
        return false
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK) return
        // STAGE224 (Bagian 3A): dukung pemilihan BANYAK file bila picker mendukung (EXTRA_ALLOW_MULTIPLE).
        val uris = mutableListOf<Uri>()
        data?.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { uris.add(it) }
        }
        if (uris.isEmpty()) data?.data?.let { uris.add(it) }
        if (resultCode != RESULT_OK || uris.isEmpty()) {
            done(keepTyping = true) // user cancelled — keep AI panel open, draft & lampiran tetap utuh
            return
        }
        val appCtx = applicationContext
        // Read while this activity (and its temporary URI grant) is still alive.
        lifecycleScope.launch {
            var lastHint: String? = null
            var attached = 0
            for (uri in uris) {
                val hint = try {
                    withContext(Dispatchers.IO) {
                        // Optional persistable grant — never required for success.
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        AiSession.stage(appCtx, uri)
                    }
                } catch (t: Throwable) {
                    "Gagal membaca file: ${t.message ?: "kesalahan tidak diketahui"}"
                }
                if (hint == null) attached++ else lastHint = hint
            }
            if (lastHint != null) toast(lastHint)
            else if (uris.size > 1) toast("$attached file dilampirkan.")
            else toast("File dilampirkan.")
            done(keepTyping = true)
        }
    }

    private fun done(keepTyping: Boolean) {
        finishedCleanly = true
        IslandBus.setAiTyping(keepTyping)
        try {
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        } catch (_: Throwable) {
        }
    }

    private fun toast(msg: String) {
        runCatching { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }

    override fun onDestroy() {
        if (launchedPicker && !finishedCleanly && !isChangingConfigurations) {
            IslandBus.setAiTyping(true) // keep panel; do not collapse on process quirks
        }
        IslandBus.endExternalAi()
        super.onDestroy()
    }

    companion object {
        private const val REQ_PICK = 4711
    }
}
