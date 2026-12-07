package com.hyouken.ai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyouken.ai.data.Builds
import com.hyouken.ai.data.Session
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HyoukenRoot() {
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(2100); splash = false }
    Box(Modifier.fillMaxSize().background(HC.Bg)) {
        MainShell()
        AnimatedVisibility(splash, exit = fadeOut(tween(450))) { Splash() }
    }
}

@Composable
private fun Splash() {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val p by animateFloatAsState(if (started) 1f else 0f, tween(1100, easing = Natural), label = "logo")
    Box(Modifier.fillMaxSize().background(HC.Bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HyoukenLogo(p, Modifier.size(110.dp))
            Spacer(Modifier.height(22.dp))
            Row {
                "Hyouken".forEachIndexed { i, ch ->
                    val a by animateFloatAsState(
                        if (started) 1f else 0f, tween(520, delayMillis = 650 + i * 60, easing = Natural), label = "ch$i"
                    )
                    Text(
                        ch.toString(), color = HC.Text, fontSize = 30.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 28f }
                    )
                }
                Spacer(Modifier.width(8.dp))
                val a2 by animateFloatAsState(if (started) 1f else 0f, tween(520, delayMillis = 1150, easing = Natural), label = "ai")
                Text(
                    "AI", color = HC.Accent, fontSize = 30.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.graphicsLayer { alpha = a2; translationY = (1f - a2) * 28f }
                )
            }
        }
    }
}

@Composable
private fun MainShell() {
    var tab by rememberSaveable { mutableStateOf(0) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = { ModalDrawerSheet(drawerContainerColor = HC.Surface) { DrawerPanel() } }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(
                    tab = tab, onTab = { tab = it },
                    onMenu = { scope.launch { drawer.open() } },
                    onNew = { Session.newChat(); tab = 0 }
                )
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(260)) + slideInHorizontally(tween(340, easing = Natural)) { it / 6 * dir }) togetherWith
                            (fadeOut(tween(160)) + slideOutHorizontally(tween(260)) { -it / 6 * dir })
                    },
                    label = "tabs",
                    modifier = Modifier.weight(1f)
                ) { t ->
                    when (t) {
                        0 -> AskScreen()
                        1 -> ImagineScreen()
                        else -> BuildScreen()
                    }
                }
            }
            ErrorBanner()
        }
    }
}

@Composable
private fun TopBar(tab: Int, onTab: (Int) -> Unit, onMenu: () -> Unit, onNew: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconCircle(Icons.Rounded.Menu, onMenu)
        Spacer(Modifier.weight(1f))
        listOf("Ask", "Imagine", "Build").forEachIndexed { i, label ->
            if (i > 0) Spacer(Modifier.width(22.dp))
            TabLabel(label, tab == i) { onTab(i) }
        }
        Spacer(Modifier.weight(1f))
        IconCircle(Icons.Rounded.Edit, onNew)
    }
}

@Composable
private fun TabLabel(label: String, selected: Boolean, onClick: () -> Unit) {
    val color by animateColorAsState(if (selected) HC.Text else HC.Muted, tween(220), label = "tabc")
    val bar by animateDpAsState(if (selected) 18.dp else 0.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "bar")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Text(label, color = color, fontSize = 17.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(bar).height(3.dp).clip(RoundedCornerShape(2.dp)).background(HC.Accent))
    }
}

@Composable
private fun ErrorBanner() {
    val msg = Session.error
    LaunchedEffect(msg) { if (msg != null) { delay(4500); if (Session.error == msg) Session.error = null } }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 64.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = msg != null,
            enter = fadeIn(tween(200)) + slideInVertically(tween(320, easing = Natural)) { -it },
            exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it }
        ) {
            Box(
                Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(HC.Accent)
                    .clickable { Session.error = null }.padding(horizontal = 16.dp, vertical = 12.dp)
            ) { Text(msg ?: "", color = HC.Cream, fontSize = 14.sp) }
        }
    }
}
