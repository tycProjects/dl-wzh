package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SongEntity
import com.example.ui.theme.AppearanceStyle
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class NavChromeStyle {
  LIQUID_GLASS,
  MATERIAL_YOU,
  CLASSIC,
}

fun resolveNavChromeStyle(style: AppearanceStyle): NavChromeStyle =
  when (style) {
    AppearanceStyle.LIQUID_GLASS -> NavChromeStyle.LIQUID_GLASS
    AppearanceStyle.MATERIAL_YOU -> NavChromeStyle.MATERIAL_YOU
    AppearanceStyle.CLASSIC -> NavChromeStyle.CLASSIC
  }

@Immutable
data class NavChromeTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class NavScrollCollapseTracker(
  private val collapseThresholdPx: Float = 28f,
) {
  private var accumulatedY = 0f

  /**
   * Returns updated collapsed state given a vertical scroll delta `consumedY`.
   * Negative `consumedY` corresponds to scrolling down a feed; positive corresponds to scrolling up.
   */
  fun onScrollDelta(consumedY: Float, currentCollapsed: Boolean): Boolean {
    if (consumedY == 0f) return currentCollapsed
    // Reset accumulated distance when user reverses scroll direction
    if ((accumulatedY > 0f && consumedY < 0f) || (accumulatedY < 0f && consumedY > 0f)) {
      accumulatedY = 0f
    }
    accumulatedY += consumedY
    return when {
      accumulatedY <= -collapseThresholdPx -> {
        accumulatedY = 0f
        true
      }
      accumulatedY >= collapseThresholdPx -> {
        accumulatedY = 0f
        false
      }
      else -> currentCollapsed
    }
  }

  fun reset() {
    accumulatedY = 0f
  }
}

fun createNavScrollCollapseConnection(
  tracker: NavScrollCollapseTracker,
  isCollapsed: () -> Boolean,
  onCollapsedChanged: (Boolean) -> Unit,
): NestedScrollConnection =
  object : NestedScrollConnection {
    override fun onPostScroll(
      consumed: Offset,
      available: Offset,
      source: NestedScrollSource,
    ): Offset {
      if (source == NestedScrollSource.UserInput && consumed.y != 0f) {
        val next = tracker.onScrollDelta(consumed.y, isCollapsed())
        if (next != isCollapsed()) {
          onCollapsedChanged(next)
        }
      }
      return Offset.Zero
    }
  }

@Composable
fun LiquidGlassNavChrome(
  tabs: List<NavChromeTab>,
  currentRoute: String,
  searchRoute: String,
  isCollapsed: Boolean,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMs: Long,
  durationMs: Long,
  sleepTimerRemainingMs: Long?,
  onSelectRoute: (String) -> Unit,
  onExpandNav: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onExpandPlayer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedContent(
    targetState = isCollapsed,
    transitionSpec = {
      (fadeIn(tween(220)) + expandVertically(expandFrom = Alignment.Bottom, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
        (fadeOut(tween(180)) + shrinkVertically(shrinkTowards = Alignment.Bottom, animationSpec = spring(stiffness = Spring.StiffnessMedium))) using
        SizeTransform(clip = false)
    },
    label = "nav_chrome_collapse_state",
    modifier = modifier.fillMaxWidth(),
  ) { collapsed ->
    if (collapsed) {
      val activeTab = tabs.firstOrNull { it.route == currentRoute } ?: tabs.first()
      CollapsedNavCapsuleRow(
        activeTab = activeTab,
        currentSong = currentSong,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        onExpandNav = onExpandNav,
        onTogglePlayPause = onTogglePlayPause,
        onExpandPlayer = onExpandPlayer,
        onOpenSearch = {
          onExpandNav()
          onSelectRoute(searchRoute)
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )
    } else {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (currentSong != null) {
          ExpandedMiniPlayerCapsule(
            song = currentSong,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = positionMs,
            durationMs = durationMs,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            onTogglePlayPause = onTogglePlayPause,
            onSkipNext = onSkipNext,
            onExpand = onExpandPlayer,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        ExpandedLiquidGlassTabBar(
          tabs = tabs,
          currentRoute = currentRoute,
          onSelectRoute = onSelectRoute,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
fun MaterialYouBottomChrome(
  tabs: List<NavChromeTab>,
  currentRoute: String,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMs: Long,
  durationMs: Long,
  sleepTimerRemainingMs: Long?,
  onSelectRoute: (String) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onExpandPlayer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    if (currentSong != null) {
      MiniPlayerBar(
        song = currentSong,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        positionMs = positionMs,
        durationMs = durationMs,
        sleepTimerRemainingMs = sleepTimerRemainingMs,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onExpand = onExpandPlayer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }
    NavigationBar(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = 3.dp,
      windowInsets = WindowInsets.navigationBars,
      modifier = Modifier.fillMaxWidth().testTag("material_you_nav_bar"),
    ) {
      tabs.forEach { tab ->
        val selected = currentRoute == tab.route
        NavigationBarItem(
          selected = selected,
          onClick = { onSelectRoute(tab.route) },
          icon = {
            Icon(
              imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
              contentDescription = null,
            )
          },
          label = {
            Text(
              text = tab.label,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          },
          modifier = Modifier.testTag("nav_${tab.route}"),
        )
      }
    }
  }
}

@Composable
fun ClassicBottomChrome(
  tabs: List<NavChromeTab>,
  currentRoute: String,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMs: Long,
  durationMs: Long,
  sleepTimerRemainingMs: Long?,
  onSelectRoute: (String) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onExpandPlayer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  Column(modifier = modifier.fillMaxWidth()) {
    if (currentSong != null) {
      MiniPlayerBar(
        song = currentSong,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        positionMs = positionMs,
        durationMs = durationMs,
        sleepTimerRemainingMs = sleepTimerRemainingMs,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onExpand = onExpandPlayer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }
    Surface(
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
      modifier = Modifier.fillMaxWidth().testTag("classic_nav_bar"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 0.75.dp, color = tokens.dividerColor)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .navigationBarsPadding()
              .height(62.dp)
              .padding(horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          tabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val tint =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .minimumInteractiveComponentSize()
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = androidx.compose.material3.ripple(bounded = false),
                    onClick = { onSelectRoute(tab.route) },
                  )
                  .semantics {
                    role = Role.Tab
                    this.selected = selected
                    contentDescription = tab.label
                  }
                  .padding(horizontal = 2.dp, vertical = 6.dp)
                  .testTag("nav_${tab.route}"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(23.dp),
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = tab.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  ),
                color = tint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GlassCapsuleShell(
  shape: RoundedCornerShape,
  tintAlphaBoost: Float,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val tokens = LocalAlunTokens.current
  if (tokens.isGlass) {
    val rimBrush =
      Brush.verticalGradient(
        colors =
          if (tokens.isDark) {
            listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f))
          } else {
            listOf(Color.White.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.12f))
          }
      )

    Box(
      modifier =
        modifier
          .shadow(
            elevation = 14.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.50f),
            spotColor = tokens.accentGlow.copy(alpha = 0.28f),
          )
          .clip(shape)
    ) {
      LiquidGlassBackdrop(shape = shape, tintAlphaBoost = tintAlphaBoost, modifier = Modifier.matchParentSize())
      Box(modifier = Modifier.matchParentSize().border(width = 1.1.dp, brush = rimBrush, shape = shape))
      content()
    }
  } else {
    // Classic & Material You: clean non-glass opaque/tonal bar without blur or frost
    val solidBg =
      if (tokens.isClassic) MaterialTheme.colorScheme.surface
      else MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
      modifier =
        modifier
          .shadow(
            elevation = if (tokens.isClassic) 4.dp else 6.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.22f),
          )
          .clip(shape)
          .background(solidBg)
          .border(width = 0.85.dp, color = tokens.dividerColor, shape = shape)
    ) {
      content()
    }
  }
}

@Composable
private fun ExpandedMiniPlayerCapsule(
  song: SongEntity,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMs: Long,
  durationMs: Long,
  sleepTimerRemainingMs: Long?,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onExpand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  val progress =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
  val artScale by
    animateFloatAsState(
      targetValue = if (isPlaying) 1.04f else 0.97f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "glass_mini_art_scale",
    )

  GlassCapsuleShell(
    shape = RoundedCornerShape(50),
    tintAlphaBoost = if (tokens.isDark) 0.10f else 0.08f,
    modifier = modifier.height(58.dp).bouncyTap(scaleDown = 0.98f) { onExpand() }.testTag("mini_player_bar"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CoverArtImage(
          coverResName = song.coverResName,
          coverUri = song.coverUri,
          accentHex = song.accentHex,
          contentDescription = "Sampul ${song.title}",
          cornerRadius = 10.dp,
          modifier =
            Modifier.size(38.dp).graphicsLayer {
              scaleX = artScale
              scaleY = artScale
            },
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (isPlaying) {
              AnimatedEqualizerBars(
                isPlaying = true,
                barColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 5.dp),
              )
            }
            Text(
              text = song.artist,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) {
              Spacer(modifier = Modifier.width(5.dp))
              Icon(
                imageVector = Icons.Filled.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp),
              )
              Spacer(modifier = Modifier.width(2.dp))
              Text(
                text = formatSleepCountdown(sleepTimerRemainingMs),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTogglePlayPause()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_play_pause_button"),
        ) {
          if (isBuffering) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = MaterialTheme.colorScheme.onSurface,
              strokeWidth = 2.dp,
            )
          } else {
            AnimatedContent(
              targetState = isPlaying,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "expanded_mini_play_icon",
            ) { playing ->
              Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) strings.pauseDesc else strings.playDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(26.dp),
              )
            }
          }
        }
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSkipNext()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_next_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.FastForward,
            contentDescription = strings.nextSongDesc,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(25.dp),
          )
        }
      }
      if (progress > 0f) {
        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp).height(2.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
          trackColor = Color.Transparent,
          strokeCap = StrokeCap.Round,
        )
      }
    }
  }
}

internal fun pointerXToTabFraction(
  pointerX: Float,
  barWidthPx: Float,
  tabCount: Int,
): Float {
  if (barWidthPx <= 0f || tabCount <= 1) return 0f
  val slotWidth = barWidthPx / tabCount.toFloat()
  return ((pointerX / slotWidth) - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
}

@Composable
private fun ExpandedLiquidGlassTabBar(
  tabs: List<NavChromeTab>,
  currentRoute: String,
  onSelectRoute: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val haptic = LocalHapticFeedback.current
  val density = androidx.compose.ui.platform.LocalDensity.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()

  val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
  var barWidthPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
  var isHoldingLens by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
  var hoveredIndex by androidx.compose.runtime.remember(selectedIndex) { androidx.compose.runtime.mutableIntStateOf(selectedIndex) }
  val lensFraction = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(selectedIndex.toFloat()) }

  androidx.compose.runtime.LaunchedEffect(selectedIndex, isHoldingLens) {
    if (!isHoldingLens) {
      lensFraction.animateTo(
        targetValue = selectedIndex.toFloat(),
        animationSpec =
          spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium,
          ),
      )
    }
  }

  val lensActiveScale by
    animateFloatAsState(
      targetValue = if (isHoldingLens) 1f else 0f,
      animationSpec =
        spring(
          dampingRatio = 0.72f,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "liquid_lens_lift",
    )

  val barHeight = 66.dp
  val tabCount = tabs.size.coerceAtLeast(1)
  val slotWidthPx = if (barWidthPx > 0f) barWidthPx / tabCount.toFloat() else 0f
  val baseLensWidthPx = (slotWidthPx - with(density) { 6.dp.toPx() }).coerceAtLeast(1f)
  val expandedLensWidthPx = maxOf(slotWidthPx * 1.16f, with(density) { 82.dp.toPx() })
  val currentLensWidthPx =
    baseLensWidthPx + (expandedLensWidthPx - baseLensWidthPx) * (if (tokens.isGlass) lensActiveScale else 0.05f * lensActiveScale)
  val currentLensHeight =
    if (tokens.isGlass) 58.dp + (18.dp * lensActiveScale)
    else 54.dp
  val currentLensWidthDp = with(density) { currentLensWidthPx.toDp() }
  val lensCenterX = (lensFraction.value + 0.5f) * slotWidthPx
  val maxEdgeOverflowPx = with(density) { (4f * lensActiveScale).dp.toPx() }
  val lensOffsetX =
    if (barWidthPx > 0f) {
      (lensCenterX - (currentLensWidthPx / 2f)).coerceIn(
        -maxEdgeOverflowPx,
        (barWidthPx - currentLensWidthPx + maxEdgeOverflowPx).coerceAtLeast(-maxEdgeOverflowPx),
      )
    } else {
      0f
    }

  val lensRimBrush =
    Brush.verticalGradient(
      colors =
        if (tokens.isDark) {
          listOf(
            Color.White.copy(alpha = 0.48f + 0.34f * lensActiveScale),
            Color.White.copy(alpha = 0.16f + 0.16f * lensActiveScale),
          )
        } else {
          listOf(
            Color.White.copy(alpha = 0.94f),
            Color.Black.copy(alpha = 0.14f),
          )
        }
    )

  val lensGlowBrush =
    Brush.radialGradient(
      colors =
        if (tokens.isDark) {
          listOf(
            Color.White.copy(alpha = 0.18f + 0.14f * lensActiveScale),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f + 0.10f * lensActiveScale),
            Color.White.copy(alpha = 0.06f + 0.08f * lensActiveScale),
          )
        } else {
          listOf(
            Color.White.copy(alpha = 0.68f + 0.18f * lensActiveScale),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f + 0.08f * lensActiveScale),
          )
        }
    )

  Box(
    modifier =
      modifier
        .height(barHeight)
        .onSizeChanged { barWidthPx = it.width.toFloat() }
        .pointerInput(tabs, currentRoute) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startX = down.position.x
            var lastX = startX
            val holdTimeoutMs = 110L
            val touchSlopPx = 8f
            var engagedHold = false
            var pointerDown = true
            var activeLensJob: kotlinx.coroutines.Job? = null

            val holdTimerJob =
              scope.launch {
                kotlinx.coroutines.delay(holdTimeoutMs)
                if (pointerDown && !engagedHold) {
                  engagedHold = true
                  isHoldingLens = true
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  val initialFrac = pointerXToTabFraction(lastX, barWidthPx, tabs.size)
                  hoveredIndex = initialFrac.roundToInt().coerceIn(0, tabs.lastIndex)
                  activeLensJob?.cancel()
                  activeLensJob =
                    scope.launch {
                      lensFraction.animateTo(
                        targetValue = initialFrac,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessHigh),
                      )
                    }
                }
              }

            var cancelled = false
            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
              if (change == null || !change.pressed) {
                if (change?.isConsumed == true && !engagedHold) {
                  cancelled = true
                }
                break
              }
              lastX = change.position.x
              if (!engagedHold && kotlin.math.abs(lastX - startX) > touchSlopPx) {
                engagedHold = true
                holdTimerJob.cancel()
                isHoldingLens = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              if (engagedHold) {
                change.consume()
                val frac = pointerXToTabFraction(lastX, barWidthPx, tabs.size)
                val targetIdx = frac.roundToInt().coerceIn(0, tabs.lastIndex)
                if (targetIdx != hoveredIndex) {
                  hoveredIndex = targetIdx
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                activeLensJob?.cancel()
                activeLensJob =
                  scope.launch {
                    lensFraction.snapTo(frac)
                  }
              }
            }

            pointerDown = false
            holdTimerJob.cancel()
            activeLensJob?.cancel()
            val finalIdx =
              if (engagedHold) {
                pointerXToTabFraction(lastX, barWidthPx, tabs.size).roundToInt().coerceIn(0, tabs.lastIndex)
              } else {
                pointerXToTabFraction(startX, barWidthPx, tabs.size).roundToInt().coerceIn(0, tabs.lastIndex)
              }

            isHoldingLens = false
            if (!cancelled) {
              if (!engagedHold) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              val destination = tabs[finalIdx].route
              if (destination != currentRoute) {
                onSelectRoute(destination)
              } else {
                scope.launch {
                  lensFraction.animateTo(
                    targetValue = finalIdx.toFloat(),
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                  )
                }
              }
            }
          }
        },
    contentAlignment = Alignment.CenterStart,
  ) {
    // Base translucent Liquid Glass capsule bar
    GlassCapsuleShell(
      shape = RoundedCornerShape(50),
      tintAlphaBoost = if (tokens.isDark) 0.06f else 0.04f,
      modifier = Modifier.fillMaxSize(),
    ) {}

    // Floating / blooming Liquid Glass sliding lens in LIQUID_GLASS
    if (barWidthPx > 0f) {
      val lensShape = RoundedCornerShape(50.dp)
      Box(
        modifier =
          Modifier.offset { IntOffset(lensOffsetX.roundToInt(), 0) }
            .width(currentLensWidthDp)
            .requiredHeight(currentLensHeight)
            .shadow(
              elevation = (12f * lensActiveScale).dp,
              shape = lensShape,
              ambientColor = Color.Black.copy(alpha = 0.45f),
              spotColor = tokens.accentGlow.copy(alpha = 0.30f),
            )
            .clip(lensShape)
      ) {
        if (lensActiveScale > 0.05f) {
          LiquidGlassBackdrop(
            shape = lensShape,
            tintAlphaBoost = if (tokens.isDark) 0.04f * lensActiveScale else 0.04f * lensActiveScale,
            modifier = Modifier.matchParentSize(),
          )
        }
        Box(
          modifier =
            Modifier.matchParentSize()
              .background(lensGlowBrush)
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color.White.copy(alpha = if (tokens.isDark) 0.16f + 0.12f * lensActiveScale else 0.40f + 0.20f * lensActiveScale),
                      Color.Transparent,
                      Color.Black.copy(alpha = if (tokens.isDark) 0.10f * lensActiveScale else 0.03f),
                    )
                )
              )
              .border(
                width = (0.9f + 0.55f * lensActiveScale).dp,
                brush = lensRimBrush,
                shape = lensShape,
              )
        )
      }
    }

    // Foreground 5-tab icons & labels
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEachIndexed { index, tab ->
        val selected = currentRoute == tab.route
        val distanceFromLens = kotlin.math.abs(lensFraction.value - index.toFloat())
        val proximity = (1f - distanceFromLens).coerceIn(0f, 1f)
        val isHighlighted = proximity > 0.5f || (selected && !isHoldingLens && distanceFromLens < 0.5f)
        val itemScale = 1f + (0.09f * proximity * lensActiveScale)

        val itemTint by
          animateColorAsState(
            targetValue =
              when {
                isHighlighted && tokens.isGlass ->
                  if (tokens.isDark) Color.White else MaterialTheme.colorScheme.onSurface
                isHighlighted && tokens.isClassic -> MaterialTheme.colorScheme.primary
                isHighlighted -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
              },
            animationSpec = tween(120),
            label = "tab_tint_${tab.route}",
          )

        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
              }
              .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = tab.label
                onClick(label = tab.label) {
                  onSelectRoute(tab.route)
                  true
                }
              }
              .padding(horizontal = 2.dp, vertical = 4.dp)
              .testTag("nav_${tab.route}"),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = if (isHighlighted) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = itemTint,
            modifier = Modifier.size(23.dp),
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = tab.label,
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Medium,
              ),
            color = itemTint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun CollapsedNavCapsuleRow(
  activeTab: NavChromeTab,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isBuffering: Boolean,
  onExpandNav: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onExpandPlayer: () -> Unit,
  onOpenSearch: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  val boost = if (tokens.isDark) 0.14f else 0.10f

  Row(
    modifier = modifier.height(56.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left circle: Active tab icon (tap expands back to full Photo 1 nav bar)
    GlassCapsuleShell(
      shape = RoundedCornerShape(50),
      tintAlphaBoost = boost,
      modifier = Modifier.size(56.dp).bouncyTap(scaleDown = 0.90f) { onExpandNav() }.testTag("collapsed_nav_active_tab"),
    ) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
          imageVector = activeTab.selectedIcon,
          contentDescription = activeTab.label,
          tint = if (tokens.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(25.dp),
        )
      }
    }

    // Center capsule: Compact MiniPlayer (cover + title/artist + Play/Pause)
    GlassCapsuleShell(
      shape = RoundedCornerShape(50),
      tintAlphaBoost = boost,
      modifier =
        Modifier.weight(1f)
          .height(56.dp)
          .bouncyTap(scaleDown = 0.97f) {
            if (currentSong != null) onExpandPlayer() else onExpandNav()
          }
          .testTag("collapsed_mini_player_bar"),
    ) {
      if (currentSong != null) {
        Row(
          modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CoverArtImage(
            coverResName = currentSong.coverResName,
            coverUri = currentSong.coverUri,
            accentHex = currentSong.accentHex,
            contentDescription = "Sampul ${currentSong.title}",
            cornerRadius = 9.dp,
            modifier = Modifier.size(36.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
              text = currentSong.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = currentSong.artist,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onTogglePlayPause()
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("collapsed_play_pause_button"),
          ) {
            if (isBuffering) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = MaterialTheme.colorScheme.onSurface,
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) strings.pauseDesc else strings.playDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(25.dp),
              )
            }
          }
        }
      } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = "Wavely • ${activeTab.label}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Right circle: Quick Search icon
    GlassCapsuleShell(
      shape = RoundedCornerShape(50),
      tintAlphaBoost = boost,
      modifier = Modifier.size(56.dp).bouncyTap(scaleDown = 0.90f) { onOpenSearch() }.testTag("collapsed_nav_search"),
    ) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = strings.navSearch,
          tint = if (tokens.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(25.dp),
        )
      }
    }
  }
}
