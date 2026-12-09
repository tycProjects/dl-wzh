package com.kiwii.browser.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.data.model.*
import com.kiwii.browser.ui.theme.LocalCustomization

@Composable
fun ExpressiveOmnibox(
    currentUrl: String,
    isLoading: Boolean,
    progress: Int,
    blockedCount: Int,
    activeEngine: SearchEngine,
    activeAccount: GoogleAccountProfile?,
    onNavigate: (String) -> Unit,
    onEngineBadgeClick: () -> Unit,
    onAccountClick: () -> Unit,
    onMenuClick: () -> Unit,
    onSwipeTab: (delta: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = LocalCustomization.current
    var text by remember(currentUrl) {
        mutableStateOf(if (currentUrl == "kiwii://newtab") "" else currentUrl)
    }

    val omniboxShape = when (cfg.omniboxStyle) {
        OmniboxStyle.PILL -> RoundedCornerShape(50)
        OmniboxStyle.SQUIRCLE -> RoundedCornerShape(cfg.cornerRadiusDp.dp)
        OmniboxStyle.SHARP -> RoundedCornerShape(2.dp)
        OmniboxStyle.GLASS_OUTLINE -> RoundedCornerShape(cfg.cornerRadiusDp.dp)
    }

    val containerColor = cfg.customOmniboxColorHex?.let { Color(it) }
        ?: if (cfg.omniboxStyle == OmniboxStyle.GLASS_OUTLINE) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }

    val border = if (cfg.borderStrokeDp > 0f || cfg.omniboxStyle == OmniboxStyle.GLASS_OUTLINE) {
        BorderStroke(
            cfg.borderStrokeDp.coerceAtLeast(1f).dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    } else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (cfg.swipeOmniboxToSwitchTabs) {
                    Modifier.pointerInput(Unit) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (totalDrag > 90f) onSwipeTab(-1)
                                else if (totalDrag < -90f) onSwipeTab(1)
                                totalDrag = 0f
                            },
                            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount }
                        )
                    }
                } else Modifier
            ),
        shape = omniboxShape,
        color = containerColor,
        border = border,
        tonalElevation = cfg.toolbarElevationDp.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = if (cfg.compactMode) 6.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cfg.showSearchEngineChipInOmnibox) {
                    Surface(
                        onClick = onEngineBadgeClick,
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = activeEngine.bangShortcut.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }

                if (cfg.showShieldBadgeInOmnibox && blockedCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text("$blockedCount")
                    }
                    Spacer(Modifier.width(6.dp))
                }

                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(
                            text = "Search ${activeEngine.name} or type URL",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onNavigate(text) }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (text.isNotEmpty()) {
                    IconButton(onClick = { text = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                    }
                }

                if (cfg.showAccountAvatarInOmnibox) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onAccountClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = activeAccount?.displayName?.firstOrNull()?.uppercase() ?: "G",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(onClick = onMenuClick, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Menu", modifier = Modifier.size(20.dp))
                }
            }

            AnimatedVisibility(visible = cfg.showProgressIndicator && isLoading) {
                LinearProgressIndicator(
                    progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }
        }
    }
}

@Composable
fun CustomizableToolbar(
    tabCount: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onAction: (ToolbarActionButton) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = LocalCustomization.current
    val isFloating = cfg.toolbarPosition == ToolbarPosition.FLOATING_PILL

    val bgColor = cfg.customToolbarColorHex?.let { Color(it) }
        ?: MaterialTheme.colorScheme.surfaceContainer

    val shape = if (isFloating) {
        RoundedCornerShape(50)
    } else {
        RoundedCornerShape(
            topStart = if (cfg.toolbarPosition == ToolbarPosition.BOTTOM) cfg.cornerRadiusDp.dp else 0.dp,
            topEnd = if (cfg.toolbarPosition == ToolbarPosition.BOTTOM) cfg.cornerRadiusDp.dp else 0.dp
        )
    }

    Surface(
        modifier = modifier
            .then(if (isFloating) Modifier.padding(horizontal = 16.dp, vertical = 10.dp) else Modifier)
            .fillMaxWidth(),
        shape = shape,
        color = bgColor,
        tonalElevation = cfg.toolbarElevationDp.dp,
        shadowElevation = if (isFloating) 8.dp else cfg.toolbarElevationDp.dp,
        border = if (cfg.borderStrokeDp > 0f) {
            BorderStroke(cfg.borderStrokeDp.dp, MaterialTheme.colorScheme.outlineVariant)
        } else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (cfg.compactMode) 4.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            cfg.visibleToolbarButtons.forEach { action ->
                val enabled = when (action) {
                    ToolbarActionButton.BACK -> canGoBack
                    ToolbarActionButton.FORWARD -> canGoForward
                    else -> true
                }
                IconButton(
                    onClick = { onAction(action) },
                    enabled = enabled
                ) {
                    if (action == ToolbarActionButton.TABS) {
                        BadgedBox(
                            badge = {
                                Badge { Text("$tabCount") }
                            }
                        ) {
                            Icon(
                                imageVector = KiWiiIconResolver.iconFor(action, cfg.iconPackStyle),
                                contentDescription = KiWiiIconResolver.labelFor(action)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = KiWiiIconResolver.iconFor(action, cfg.iconPackStyle),
                            contentDescription = KiWiiIconResolver.labelFor(action)
                        )
                    }
                }
            }
        }
    }
}
