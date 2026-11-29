package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiToolType
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.ColorfulToolGradients
import com.example.ui.components.rememberSpringPressScale
import com.example.ui.theme.LocalIqEditColors
import kotlinx.coroutines.delay

@Composable
fun ToolsScreen(
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectTool: (AiToolType) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val extra = LocalIqEditColors.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(40)
        visible = true
    }

    AuroraAmbientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDrawerButton) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                    }
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = "AI Tools Suite",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "8 specialized IQ Edit assistants",
                        style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(AiToolType.entries, key = { _, item -> item.name }) { idx, tool ->
                    val gradient = ColorfulToolGradients[idx % ColorfulToolGradients.size]
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(320, delayMillis = idx * 55)) +
                            scaleIn(
                                initialScale = 0.90f,
                                animationSpec = spring(dampingRatio = 0.72f)
                            )
                    ) {
                        ToolCard(
                            tool = tool,
                            icon = toolIcon(tool),
                            accentColors = gradient,
                            pulseDelayMillis = idx * 180,
                            onClick = { onSelectTool(tool) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolCard(
    tool: AiToolType,
    icon: ImageVector,
    accentColors: List<Color>,
    pulseDelayMillis: Int,
    onClick: () -> Unit
) {
    val extra = LocalIqEditColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberSpringPressScale(interactionSource)

    val floatAnim = rememberInfiniteTransition(label = "tool_icon_${tool.name}")
    val iconPulse by floatAnim.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = pulseDelayMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconPulse"
    )
    val iconFloat by floatAnim.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, delayMillis = pulseDelayMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconFloat"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(154.dp)
            .scale(pressScale)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .testTag("tool_card_${tool.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = extra.cardElevated.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(
            1.2.dp,
            Brush.linearGradient(
                listOf(accentColors[0].copy(alpha = 0.55f), accentColors[1].copy(alpha = 0.25f))
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = iconPulse
                        scaleY = iconPulse
                        translationY = iconFloat
                    }
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accentColors[0].copy(alpha = 0.26f), accentColors[1].copy(alpha = 0.22f))
                        )
                    )
                    .border(
                        1.dp,
                        accentColors[0].copy(alpha = 0.55f),
                        RoundedCornerShape(13.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColors[0],
                    modifier = Modifier.size(23.dp)
                )
            }
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText),
                    maxLines = 2
                )
            }
        }
    }
}

private fun toolIcon(tool: AiToolType): ImageVector = when (tool) {
    AiToolType.WRITING -> Icons.Outlined.Create
    AiToolType.CODE -> Icons.Outlined.Code
    AiToolType.TRANSLATION -> Icons.Outlined.Translate
    AiToolType.STORY -> Icons.Outlined.AutoStories
    AiToolType.SUMMARIZER -> Icons.Outlined.Compress
    AiToolType.BRAINSTORM -> Icons.Outlined.Lightbulb
    AiToolType.EDUCATIONAL -> Icons.Outlined.School
    AiToolType.IMAGE_CREATOR -> Icons.Outlined.Image
}
