package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.media.MusicPlayerState
import com.example.data.model.AppLanguage
import com.example.data.model.MusicRepeatMode
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MemoraBlue
import com.example.ui.theme.MemoraBrandGradient
import com.example.ui.theme.MemoraGreen
import com.example.ui.theme.MemoraHeartRed
import com.example.ui.theme.MemoraOcean

@Composable
fun MeshGradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalMemoraColors.current
    val reducedMotion = LocalReducedMotion.current

    val drift by if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "meshDrift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(14000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "meshOffset"
        )
    }

    Box(modifier = modifier.fillMaxSize().background(palette.backgroundBase)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshBlue.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(w * (0.18f + 0.12f * drift), h * 0.14f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * (0.18f + 0.12f * drift), h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshOcean.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w * (0.85f - 0.10f * drift), h * 0.42f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * (0.85f - 0.10f * drift), h * 0.42f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshGreen.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * (0.30f + 0.15f * drift), h * 0.88f),
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = Offset(w * (0.30f + 0.15f * drift), h * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strongSurface: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalMemoraColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassCardScale"
    )

    val bgColor = if (strongSurface) palette.glassSurfaceStrong else palette.glassSurface
    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            palette.glassHighlight.copy(alpha = if (palette.isDark) 0.14f else 0.45f),
            Color.Transparent
        )
    )

    val baseModifier = modifier
        .scale(scale)
        .shadow(
            elevation = if (palette.isDark) 12.dp else 10.dp,
            shape = shape,
            ambientColor = MemoraBlue.copy(alpha = 0.12f),
            spotColor = MemoraOcean.copy(alpha = 0.16f)
        )
        .clip(shape)
        .background(bgColor)
        .background(sheenBrush)
        .border(1.dp, palette.glassBorder, shape)

    val finalModifier = if (onClick != null) {
        baseModifier
            .minimumInteractiveComponentSize()
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else {
        baseModifier
    }

    Column(
        modifier = finalModifier.padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val palette = LocalMemoraColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reducedMotion) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "glassButtonScale"
    )

    val shape = RoundedCornerShape(22.dp)
    val bgModifier = if (isPrimary) {
        Modifier.background(
            brush = if (enabled) MemoraBrandGradient else Brush.linearGradient(
                listOf(Color.Gray.copy(alpha = 0.4f), Color.Gray.copy(alpha = 0.4f))
            ),
            shape = shape
        )
    } else {
        Modifier
            .background(palette.glassSurfaceStrong, shape)
            .border(1.dp, palette.glassBorder, shape)
    }

    Box(
        modifier = modifier
            .scale(scale)
            .minimumInteractiveComponentSize()
            .height(50.dp)
            .clip(shape)
            .then(bgModifier)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = if (isPrimary) Color.White else MemoraOcean,
                strokeWidth = 2.2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isPrimary) Color.White else palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPrimary) Color.White else palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val palette = LocalMemoraColors.current
    val shape = RoundedCornerShape(20.dp)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = palette.inkSecondary.copy(alpha = 0.7f)) } },
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = MemoraOcean) }
        },
        trailingIcon = trailingContent,
        singleLine = singleLine,
        maxLines = maxLines,
        isError = isError,
        shape = shape,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.glassSurfaceStrong,
            unfocusedContainerColor = palette.glassSurface,
            focusedBorderColor = MemoraOcean,
            unfocusedBorderColor = palette.glassBorder,
            focusedTextColor = palette.inkPrimary,
            unfocusedTextColor = palette.inkPrimary,
            focusedLabelColor = MemoraOcean,
            unfocusedLabelColor = palette.inkSecondary
        )
    )
}

@Composable
fun GlassModal(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            strongSurface = true,
            contentPadding = PaddingValues(20.dp),
            content = content
        )
    }
}

@Composable
fun MemoraBrandLogo(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.34f))
            .background(MemoraBrandGradient),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "M",
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.56f).sp
        )
    }
}

@Composable
fun LanguageTogglePill(
    language: AppLanguage,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(50),
        color = palette.glassSurfaceStrong,
        border = BorderStroke(1.dp, palette.glassBorder),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("language_toggle_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(AppLanguage.VI, AppLanguage.EN).forEach { lang ->
                val active = language == lang
                val bg by animateColorAsState(
                    targetValue = if (active) MemoraOcean else Color.Transparent,
                    label = "langChip"
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(bg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lang.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else palette.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun GlassTopBar(
    language: AppLanguage,
    unreadNotifications: Int,
    isAdmin: Boolean,
    onToggleLanguage: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            strongSurface = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemoraBrandLogo(size = 32.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = s.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageTogglePill(
                        language = language,
                        onToggle = onToggleLanguage
                    )
                    IconButton(
                        onClick = onOpenMusic,
                        modifier = Modifier.size(40.dp).minimumInteractiveComponentSize().testTag("top_music_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = s.musicLibrary,
                            tint = MemoraOcean
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.size(40.dp).minimumInteractiveComponentSize().testTag("top_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = s.adminPanel,
                                tint = MemoraGreen
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.size(40.dp).minimumInteractiveComponentSize().testTag("top_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge(containerColor = MemoraHeartRed) {
                                        Text(
                                            text = if (unreadNotifications > 9) "9+" else unreadNotifications.toString(),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = s.notifications,
                                tint = palette.inkPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenMessages,
                        modifier = Modifier.size(40.dp).minimumInteractiveComponentSize().testTag("top_messages_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = s.messages,
                            tint = palette.inkPrimary
                        )
                    }
                }
            }
        }
    }
}

enum class MainNavTab(val tag: String, val icon: ImageVector) {
    HOME("nav_home", Icons.Rounded.Home),
    EXPLORE("nav_explore", Icons.Rounded.Explore),
    CREATE("nav_create", Icons.Rounded.Add),
    FRIENDS("nav_friends", Icons.Rounded.Group),
    PROFILE("nav_profile", Icons.Rounded.Person)
}

@Composable
fun FloatingGlassBottomBar(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    fun labelFor(tab: MainNavTab): String = when (tab) {
        MainNavTab.HOME -> s.navHome
        MainNavTab.EXPLORE -> s.navExplore
        MainNavTab.CREATE -> s.navCreate
        MainNavTab.FRIENDS -> s.navFriends
        MainNavTab.PROFILE -> s.navProfile
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            strongSurface = true,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainNavTab.entries.forEach { tab ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (tab == MainNavTab.CREATE) {
                            Box(
                                modifier = Modifier
                                    .testTag(tab.tag)
                                    .minimumInteractiveComponentSize()
                                    .size(50.dp)
                                    .shadow(8.dp, CircleShape, spotColor = MemoraOcean)
                                    .clip(CircleShape)
                                    .background(MemoraBrandGradient)
                                    .clickable { onSelectTab(tab) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = labelFor(tab),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        } else {
                            val active = selectedTab == tab
                            Column(
                                modifier = Modifier
                                    .testTag(tab.tag)
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (active) MemoraOcean.copy(alpha = 0.14f) else Color.Transparent
                                    )
                                    .clickable { onSelectTab(tab) }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = labelFor(tab),
                                    tint = if (active) MemoraOcean else palette.inkSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = labelFor(tab),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MemoraOcean else palette.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingMusicMiniPlayer(
    playerState: MusicPlayerState,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleShuffle: () -> Unit = {},
    onCycleRepeatMode: () -> Unit = {},
    onOpenLibrary: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playerState.currentTrack ?: return
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val progress = if (playerState.durationMs > 0L) {
        (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("floating_music_mini_player"),
            shape = RoundedCornerShape(22.dp),
            strongSurface = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            onClick = onOpenLibrary
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MemoraBrandGradient),
                    contentAlignment = Alignment.Center
                ) {
                    if (playerState.isLoadingTrack) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist.ifBlank { s.nowPlaying },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.size(34.dp).testTag("mini_player_shuffle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = s.shuffleModeLabel,
                        tint = if (playerState.shuffleEnabled) MemoraOcean else palette.inkSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCycleRepeatMode,
                    modifier = Modifier.size(34.dp).testTag("mini_player_repeat")
                ) {
                    val repeatIcon = if (playerState.repeatMode == MusicRepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    }
                    val repeatDesc = when (playerState.repeatMode) {
                        MusicRepeatMode.OFF -> s.repeatOffLabel
                        MusicRepeatMode.ALL -> s.repeatAllLabel
                        MusicRepeatMode.ONE -> s.repeatOneLabel
                    }
                    Icon(
                        imageVector = repeatIcon,
                        contentDescription = repeatDesc,
                        tint = if (playerState.repeatMode != MusicRepeatMode.OFF) MemoraOcean else palette.inkSecondary.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(38.dp).testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) s.pauseLabel else s.playLabel,
                        tint = MemoraOcean
                    )
                }
                IconButton(
                    onClick = onNextTrack,
                    modifier = Modifier.size(38.dp).testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = s.nextTrack,
                        tint = palette.inkPrimary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(34.dp).testTag("mini_player_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = s.close,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)),
                color = MemoraOcean,
                trackColor = palette.glassBorder
            )
        }
    }
}

@Composable
fun GlassNavigationRail(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current

    fun labelFor(tab: MainNavTab): String = when (tab) {
        MainNavTab.HOME -> s.navHome
        MainNavTab.EXPLORE -> s.navExplore
        MainNavTab.CREATE -> s.navCreate
        MainNavTab.FRIENDS -> s.navFriends
        MainNavTab.PROFILE -> s.navProfile
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 8.dp, bottom = 12.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxHeight().width(86.dp),
            shape = RoundedCornerShape(28.dp),
            strongSurface = true,
            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MemoraBrandLogo(size = 38.dp)
                Spacer(Modifier.height(8.dp))
                MainNavTab.entries.forEach { tab ->
                    if (tab == MainNavTab.CREATE) {
                        Box(
                            modifier = Modifier
                                .testTag(tab.tag)
                                .minimumInteractiveComponentSize()
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(MemoraBrandGradient)
                                .clickable { onSelectTab(tab) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tab.icon, contentDescription = labelFor(tab), tint = Color.White)
                        }
                    } else {
                        val active = selectedTab == tab
                        Column(
                            modifier = Modifier
                                .testTag(tab.tag)
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) MemoraOcean.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { onSelectTab(tab) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = labelFor(tab),
                                tint = if (active) MemoraOcean else palette.inkSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = labelFor(tab),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MemoraOcean else palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateGlassCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalMemoraColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MemoraBlue.copy(alpha = 0.16f),
                                MemoraOcean.copy(alpha = 0.16f),
                                MemoraGreen.copy(alpha = 0.16f)
                            )
                        )
                    )
                    .border(1.dp, palette.glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MemoraOcean,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(20.dp))
                GlassButton(
                    text = actionLabel,
                    onClick = onAction,
                    icon = Icons.Rounded.AutoAwesome
                )
            }
        }
    }
}

@Composable
fun GlassSkeletonCard(modifier: Modifier = Modifier) {
    val palette = LocalMemoraColors.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.inkSecondary.copy(alpha = alpha * 0.4f))
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.inkSecondary.copy(alpha = alpha * 0.4f))
                )
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.inkSecondary.copy(alpha = alpha * 0.3f))
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.inkSecondary.copy(alpha = alpha * 0.3f))
        )
    }
}

@Composable
fun HeartBurstOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (visible) 1.15f else 0f,
        animationSpec = if (reducedMotion) tween(100) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "heartBurst"
    )
    if (scale > 0.02f) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = MemoraHeartRed.copy(alpha = 0.92f),
            modifier = modifier.size(86.dp).scale(scale)
        )
    }
}
