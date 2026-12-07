package com.cxmt.manager

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    private var granted by mutableStateOf(false)

    private val legacyPerm = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = hasAccess() }

    private fun hasAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun askAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + packageName)
                    )
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            legacyPerm.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    private fun startDirFrom(i: Intent): File? {
        val d = i.data ?: return null
        val root = Environment.getExternalStorageDirectory()
        var f: File? = null
        if (d.scheme == "file") {
            f = d.path?.let { File(it) }
        } else if (d.authority == "com.android.externalstorage.documents") {
            try {
                val id = DocumentsContract.getDocumentId(d)
                val vol = id.substringBefore(':')
                val rel = id.substringAfter(':', "")
                f = if (vol == "primary") File(root, rel) else File("/storage/$vol/$rel")
            } catch (e: Exception) {
            }
        }
        if (f != null && !f.isDirectory) f = f.parentFile
        return if (f != null && f.isDirectory) f else null
    }

    override fun onResume() {
        super.onResume()
        granted = hasAccess()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val act = intent?.action
        val pick = if (act == Intent.ACTION_GET_CONTENT || act == Intent.ACTION_OPEN_DOCUMENT || act == Intent.ACTION_PICK)
            PickRequest(intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)) else null
        val viewing = act == Intent.ACTION_VIEW
        val startDir = if (viewing) intent?.let { startDirFrom(it) } else null
        setContent {
            AppTheme {
                if (granted) AppRoot(this, pick, startDir, viewing) else PermissionScreen { askAccess() }
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun PermissionScreen(onAsk: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("YuyoManager", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text("Para gerenciar seus arquivos o app precisa de acesso a todos os arquivos do dispositivo.")
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAsk) { Text("Conceder acesso") }
        }
    }
}
