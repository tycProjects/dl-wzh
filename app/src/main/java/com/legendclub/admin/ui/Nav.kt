package com.legendclub.admin.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

class NavItem(val icon: ImageVector, val label: String)
/** Floating pill bar. The selected icon rises out of the bar as a glowing round button (same as the web app). */
@Composable
fun PillNav(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var w by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp).height(84.dp).onSizeChanged { w = it.width }) {
        val slot = maxWidth / items.size
        val x by animateDpAsState(slot * selected + slot / 2 - 28.dp, spring(dampingRatio = 0.7f, stiffness = 500f), label = "bubble")
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).shadow(12.dp, RoundedCornerShape(30.dp), ambientColor = C.Accent, spotColor = C.Accent)
            .clip(RoundedCornerShape(30.dp)).background(Brush.horizontalGradient(listOf(C.Accent.copy(alpha = 0.45f).compositeOver(C.Bg), C.AccentDark.copy(alpha = 0.55f).compositeOver(C.Bg))))
            .border(1.dp, C.Accent.copy(alpha = 0.7f), RoundedCornerShape(30.dp))) {
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, it ->
                    Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onSelect(i) }, Alignment.Center) {
                        if (i != selected) Icon(it.icon, it.label, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        Box(Modifier.offset(x = x, y = 0.dp).size(56.dp).shadow(10.dp, CircleShape, ambientColor = C.Accent, spotColor = C.Accent)
            .clip(CircleShape).background(Brush.verticalGradient(listOf(C.Accent.copy(alpha = 0.85f).compositeOver(Color.White), C.Accent))).border(4.dp, C.Accent.copy(alpha = 0.35f).compositeOver(C.Bg), CircleShape), Alignment.Center) {
            Icon(items[selected].icon, items[selected].label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

