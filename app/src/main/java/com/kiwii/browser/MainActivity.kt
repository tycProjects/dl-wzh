package com.kiwii.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.ViewModelProvider
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.ui.KiWiiRoot

class MainActivity : ComponentActivity() {

    private lateinit var vm: BrowserViewModel
    private var pendingPermissions: ((Map<String, Boolean>) -> Unit)? = null

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        vm.onFileResult(res.resultCode, res.data)
    }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        pendingPermissions?.invoke(result)
        pendingPermissions = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        vm = ViewModelProvider(this)[BrowserViewModel::class.java]
        vm.fileLauncher = { intent: Intent -> fileChooser.launch(intent) }
        vm.permissionLauncher = { perms, callback ->
            pendingPermissions = callback
            permissionRequest.launch(perms)
        }
        vm.handleIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!vm.handleBack()) finish()
            }
        })

        setContent { KiWiiRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.handleIntent(intent)
    }

    override fun onPause() {
        vm.saveTabs()
        vm.repo.flush()
        super.onPause()
    }
}
