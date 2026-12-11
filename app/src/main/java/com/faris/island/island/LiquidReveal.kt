package com.faris.island.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntSize

/**
 * Liquid content switch, modelled on the behaviour of the liquid expansion in Akira's Dynamic Island
 * (MIT-style reference only; this is our own implementation, no code copied).
 *
 * - Both the outgoing and the incoming content live during the change (AnimatedContent).
 * - The incoming content grows out of the outgoing content's size and fades in; the outgoing one
 *   shrinks toward the new width and fades out. Both use the island's own spring for position.
 * - Fading uses a stiffer, bounce-free spring so new content is visible early in the move.
 * - Once the outgoing copy has faded to zero, its content is no longer composed while its
 *   position spring finishes. An empty placeholder keeps its last measured size, so the
 *   container and the incoming scale do not change.
 *
 * All per-frame values are read in the layer phase, so switching content does not recompose the island.
 */
@Composable
fun <T> LiquidReveal(
    state: T,
    contentKey: (T) -> Any,
    enabled: Boolean,
    shapeSpec: FiniteAnimationSpec<Float>,
    fadeSpec: FiniteAnimationSpec<Float>,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    val sizes = remember { HashMap<Any, IntSize>() }
    val transition = updateTransition(state, label = "liquidReveal")
    val sizeSpec = remember { spring<IntSize>(dampingRatio = 1f, stiffness = 380f) }

    transition.AnimatedContent(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
        contentKey = contentKey,
        transitionSpec = {
            (EnterTransition.None togetherWith ExitTransition.None).using(
                SizeTransform(clip = false) { _, _ -> sizeSpec }
            )
        }
    ) { s ->
        val key = contentKey(s)
        // Outgoing = this child is no longer the target of the change.
        val outgoing = key != contentKey(transition.targetState)
        // Explicit receiver: the local `transition` above is the outer Transition<T>.
        val fade = this.transition.animateFloat({ fadeSpec }, label = "fade") {
            if (it == EnterExitState.Visible) 1f else 0f
        }
        // Flips once when the outgoing copy becomes invisible, so only this child recomposes.
        val hidden by remember(outgoing) {
            derivedStateOf { outgoing && fade.value < 0.001f }
        }
        Box(liquidFlow(key, transition, contentKey, sizes, enabled, shapeSpec, fade)) {
            if (!hidden) {
                content(s)
            } else {
                val last = sizes[key]
                Box(Modifier.layout { _, c ->
                    // Batasi ukuran terakhir ke batas constraint (Constraints punya minWidth/maxWidth;
                    // tidak ada fungsi constrainWidth/constrainHeight di API ini).
                    val w = (last?.width ?: 0).coerceIn(c.minWidth, c.maxWidth)
                    val h = (last?.height ?: 0).coerceIn(c.minHeight, c.maxHeight)
                    layout(w, h) {}
                })
            }
        }
    }
}

@Composable
private fun <T> AnimatedVisibilityScope.liquidFlow(
    key: Any,
    states: Transition<T>,
    contentKey: (T) -> Any,
    sizes: HashMap<Any, IntSize>,
    enabled: Boolean,
    shapeSpec: FiniteAnimationSpec<Float>,
    fade: State<Float>
): Modifier {
    // The other content in this change: for the incoming one it is the outgoing one, and vice versa.
    val target = contentKey(states.targetState)
    val other = if (key == target) contentKey(states.currentState) else target
    val from = remember { arrayOfNulls<Any>(1) }
    if (other != key) from[0] = other

    // Scale-morph progress exists only while the liquid scale is on; otherwise no child animation runs.
    val presence = if (enabled) transition.animateFloat({ shapeSpec }, label = "presence") {
        if (it == EnterExitState.Visible) 1f else 0f
    } else null
    DisposableEffect(key) { onDispose { sizes.remove(key) } }

    return Modifier.layout { measurable, constraints ->
        val content = measurable.measure(constraints)
        // Empty (hidden) content measures 0: keep the last real size instead of overwriting it.
        if (content.width > 0) sizes[key] = IntSize(content.width, content.height)
        layout(content.width, content.height) {
            content.placeWithLayer(0, 0) {
                val p = presence?.value ?: 1f
                alpha = fade.value.coerceIn(0f, 1f)
                val otherWidth = from[0]?.let { sizes[it]?.width }
                if (enabled && otherWidth != null && content.width > 0) {
                    val k = (otherWidth.toFloat() / content.width).coerceIn(0.25f, 3f)
                    scaleX = k + (1f - k) * p
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
            }
        }
    }
}
