package com.cxmt.manager

import android.content.Context
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.File

sealed class Screen {
    object Home : Screen()
    object Browser : Screen()
    object Apps : Screen()
    object Terminal : Screen()
    class Category(val cat: Cat) : Screen()
    class Server(val dir: File) : Screen()
    class Sqlite(val f: File) : Screen()
    class Dex(val f: File) : Screen()
    class Viewer(val title: String, val f: File) : Screen()
}

/** Quando outro app pede para escolher arquivo (GET_CONTENT / OPEN_DOCUMENT / PICK). */
class PickRequest(val multiple: Boolean)

/** Área de transferência (copiar/mover) compartilhada entre telas. */
object Clip {
    var data by mutableStateOf<Pair<List<File>, Boolean>?>(null)
}

/** Pastas favoritas (marcadores), salvas em SharedPreferences. */
object Favs {
    val list = mutableStateListOf<String>()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val saved = ctx.getSharedPreferences("yuyo", Context.MODE_PRIVATE)
            .getStringSet("favs", emptySet()) ?: emptySet()
        list.addAll(saved.sorted())
    }

    fun toggle(ctx: Context, path: String) {
        if (path in list) list.remove(path) else list.add(path)
        ctx.getSharedPreferences("yuyo", Context.MODE_PRIVATE)
            .edit().putStringSet("favs", list.toSet()).apply()
    }
}

@Composable
fun AppRoot(activity: ComponentActivity, pick: PickRequest? = null, viewDir: File? = null, openBrowser: Boolean = false) {
    val ctx = LocalContext.current
    val root = remember { Environment.getExternalStorageDirectory() }
    val panels = remember { listOf(PanelState(viewDir ?: root), PanelState(root)) }
    var screen by remember {
        mutableStateOf<Screen>(if (pick != null || openBrowser) Screen.Browser else Screen.Home)
    }
    LaunchedEffect(Unit) { Favs.init(ctx) }

    fun openDir(d: File, select: File? = null) {
        panels[0].open(d)
        if (select != null) panels[0].selected = setOf(select)
        screen = Screen.Browser
    }

    val home = { screen = Screen.Home }
    val exitBrowser: () -> Unit = if (pick != null || openBrowser) ({ activity.finish() }) else home
    val browser = { screen = Screen.Browser }

    when (val s = screen) {
        Screen.Home -> HomeScreen(root, nav = { screen = it }, openDir = { openDir(it) })
        Screen.Browser -> BrowserScreen(activity, panels, nav = { screen = it }, onExit = exitBrowser, pick = pick)
        Screen.Apps -> AppsScreen(onBack = home, openDir = { openDir(it) })
        Screen.Terminal -> TerminalScreen(panels[0].dir, onBack = home)
        is Screen.Category -> CategoryScreen(s.cat, onBack = home, showIn = { openDir(it.parentFile ?: root, it) })
        is Screen.Server -> ServerScreen(s.dir, onBack = home)
        is Screen.Sqlite -> SqliteScreen(s.f, onBack = browser)
        is Screen.Dex -> DexScreen(s.f, onBack = browser)
        is Screen.Viewer -> ViewerScreen(s.title, s.f, onBack = browser)
    }
}
