package app.tonex.wallet

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.tonex.wallet.data.AppVm
import app.tonex.wallet.ui.TonexApp
import app.tonex.wallet.ui.TonexTheme
import app.tonex.wallet.ui.isDark

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val s by vm.settings.collectAsState()
            TonexTheme(s.theme, s.dynamic) {
                val view = LocalView.current; val dark = isDark
                SideEffect {
                    val c = WindowCompat.getInsetsController(window, view)
                    c.isAppearanceLightStatusBars = !dark; c.isAppearanceLightNavigationBars = !dark
                }
                TonexApp(vm)
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }
    private fun handle(i: Intent?) { i?.data?.let { if (it.scheme == "tonex" && it.host == "card") vm.onCardCallback(it) } }
}
