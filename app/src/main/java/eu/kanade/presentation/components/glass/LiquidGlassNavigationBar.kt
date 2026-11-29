package eu.kanade.presentation.components.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * One destination of [LiquidGlassNavigationBar]. Generic on purpose:
 * the caller (e.g. HomeScreen) maps its own tab model to these items.
 * Contract unchanged from round 1.
 */
data class LiquidGlassNavItem(
    val icon: Painter,
    val label: String,
    val selected: Boolean,
    val badgeCount: Int? = null,
    val onClick: () -> Unit,
)

private val LocalLiquidGlassTabScale =
    staticCompositionLocalOf { { 1f } }

/**
 * Floating Liquid Glass bottom navigation bar.
 *
 * Round 2: a faithful port of the Kyant0 Backdrop catalog
 * `LiquidBottomTabs` + `LiquidBottomTab` (library 2.0.1) — see
 * DESIGN_RULES.md. Three layers share the scene [backdrop] recorded
 * from the tab content:
 *  1. the visible bar (vibrancy + blur 8dp + lens 24/24 at full
 *     strength, so the colors of the content behind it — manga covers —
 *     bleed through the glass),
 *  2. a hidden copy of the tab row, tinted with the theme accent and
 *     recorded into its own layer backdrop,
 *  3. the sliding lens: it refracts the *combined* backdrop (scene +
 *     tab row copy) with chromatic aberration, follows drag gestures
 *     with spring physics, stretches along its velocity, and grows to
 *     78/56 scale while pressed.
 *
 * Adaptations from the catalog: the hardcoded catalog blue / bar
 * colors are replaced by `MaterialTheme` roles (accent = `primary`,
 * container = `surface` @ [GlassTokens.SurfaceAlpha]) so all 15 Mihon
 * themes stay correct, and selection is driven by the caller's
 * [LiquidGlassNavItem.selected]/[LiquidGlassNavItem.onClick] contract
 * instead of a raw index callback (see the guard in the collector
 * below — a tap must not be replayed as a reselection).
 *
 * Fallback: without render-effect support (API < 31) the bar renders
 * as a plain Material 3 capsule with a `primaryContainer` pill.
 */
@Composable
fun LiquidGlassNavigationBar(
    backdrop: Backdrop?,
    items: List<LiquidGlassNavItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    if (backdrop == null || !isRenderEffectSupported()) {
        FallbackGlassNavigationBar(
            items = items,
            modifier = modifier,
        )
        return
    }
    LiquidBottomTabsBar(
        backdrop = backdrop,
        items = items,
        modifier = modifier,
    )
}

@Composable
private fun LiquidBottomTabsBar(
    backdrop: Backdrop,
    items: List<LiquidGlassNavItem>,
    modifier: Modifier = Modifier,
) {
    val isLightTheme = !isSystemInDarkTheme()
    val accentColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.surface
        .copy(alpha = GlassTokens.SurfaceAlpha)
    val tabsCount = items.size
    val selectedIndex = items.indexOfFirst { it.selected }
        .let { if (it < 0) 0 else it }
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestItems by rememberUpdatedState(items)

    val tabsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth)
                    .fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember {
            mutableIntStateOf(selectedIndex)
        }
        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt()
                        .fastCoerceIn(0, tabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f),
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat()),
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                },
            )
        }
        // External selection changes (tap handled by the tab items
        // themselves, BackHandler, openTab, shortcuts) move the lens
        // target; the catalog's selectedTabIndex snapshotFlow, adapted
        // to this component's derived index.
        LaunchedEffect(selectedIndex) {
            if (selectedIndex != currentIndex) {
                currentIndex = selectedIndex
            }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    // Guard: when the change came from a tap, the item's
                    // own onClick already ran (and latestSelected already
                    // equals index) — replaying it would turn the tap
                    // into a reselection. Only drag-driven changes, where
                    // the external selection still differs, fire onClick.
                    if (index != latestSelected) {
                        latestItems[index].onClick()
                    }
                }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) {
                            (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        } else {
                            size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        },
                        size.height / 2f,
                    )
                },
            )
        }

        val tabsContent: @Composable RowScope.(accent: Boolean) -> Unit = { accent ->
            items.forEachIndexed { index, item ->
                LiquidGlassTab(
                    item = item,
                    selected = index == currentIndex,
                    accent = accent,
                )
            }
        }

        // Layer 1 — the visible bar: full-strength vibrancy + blur +
        // lens (catalog numbers), so colorful content behind the bar
        // (manga cover grids) tints the glass.
        Row(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) },
                )
                .then(interactiveHighlight.modifier)
                .height(64f.dp)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabsContent(false)
        }

        // Layer 2 — hidden accent copy of the tab row, recorded into
        // tabsBackdrop; the lens refracts this copy, which is what
        // makes the icon + label under the lens appear tinted and
        // distorted in the catalog demo.
        CompositionLocalProvider(
            LocalLiquidGlassTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            },
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(
                                24f.dp.toPx() * progress,
                                24f.dp.toPx() * progress,
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56f.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accentColor)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabsContent(true)
            }
        }

        // Layer 3 — the sliding lens over the combined backdrop.
        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) {
                            dampedDragAnimation.value * tabWidth + panelOffset
                        } else {
                            size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                        }
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true,
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = progress)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = progress,
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) {
                                Color.Black.copy(0.1f)
                            } else {
                                Color.White.copy(0.1f)
                            },
                            alpha = 1f - progress,
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    },
                )
                .height(56f.dp)
                .fillMaxWidth(1f / tabsCount),
        )
    }
}

/**
 * Port of the catalog `LiquidBottomTab`, with Mihon tab content
 * (icon + label + badge). Geometry is identical between the visible
 * row and the accent copy so the recorded copy lines up under the
 * lens; only colors differ. The selected tab reads clearly: neutral
 * row uses `onSurface` + SemiBold label for the active tab against
 * `onSurfaceVariant` for the rest, the accent copy is all `primary`.
 */
@Composable
private fun RowScope.LiquidGlassTab(
    item: LiquidGlassNavItem,
    selected: Boolean,
    accent: Boolean,
) {
    val scale = LocalLiquidGlassTabScale.current
    val contentColor = when {
        accent -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        Modifier
            .clip(Capsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = item.onClick,
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val scale = scale()
                scaleX = scale
                scaleY = scale
            }
            .semantics { this.selected = selected },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BadgedBox(
            badge = {
                val count = item.badgeCount
                if (!accent && count != null && count > 0) {
                    Badge {
                        Text(text = count.toString())
                    }
                }
            },
        ) {
            Icon(
                painter = item.icon,
                contentDescription = null,
                modifier = Modifier.size(GlassTokens.ItemIconSize),
                tint = contentColor,
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Fallback for API < 31 (no render effects): the round-1 design —
 * a plain Material 3 glass-tinted capsule with a `primaryContainer`
 * pill behind the selected item and spring press squish.
 */
@Composable
private fun FallbackGlassNavigationBar(
    items: List<LiquidGlassNavItem>,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        backdrop = null,
        modifier = modifier
            .fillMaxWidth()
            .height(GlassTokens.BarHeight),
        shape = Capsule(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(GlassTokens.BarInnerPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                FallbackNavItem(
                    item = item,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FallbackNavItem(
    item: LiquidGlassNavItem,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (item.selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(Capsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = item.onClick,
            )
            .semantics { selected = item.selected },
        contentAlignment = Alignment.Center,
    ) {
        if (item.selected) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GlassTokens.IndicatorHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer
                            .copy(alpha = GlassTokens.IndicatorAlpha),
                        shape = Capsule(),
                    ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                GlassTokens.ItemSpacing,
                Alignment.CenterVertically,
            ),
        ) {
            BadgedBox(
                badge = {
                    val count = item.badgeCount
                    if (count != null && count > 0) {
                        Badge {
                            Text(text = count.toString())
                        }
                    }
                },
            ) {
                Icon(
                    painter = item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(GlassTokens.ItemIconSize),
                    tint = contentColor,
                )
            }
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
