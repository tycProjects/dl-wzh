package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.AlunCyan
import com.example.ui.theme.AlunIndigo
import com.example.ui.theme.LocalAlunBackdropLayer
import com.example.ui.theme.LocalAlunTokens

fun Modifier.bouncyTap(
  enabled: Boolean = true,
  scaleDown: Float = 0.95f,
  onClick: () -> Unit,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current
  val scale by
    animateFloatAsState(
      targetValue = if (pressed && enabled) scaleDown else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "bouncy_scale",
    )

  this
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clickable(
      interactionSource = interactionSource,
      indication = null,
      enabled = enabled,
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      },
    )
}

@Composable
fun LiquidGlassBackdrop(
  shape: Shape,
  modifier: Modifier = Modifier,
  tintAlphaBoost: Float = 0f,
) {
  val tokens = LocalAlunTokens.current
  val backdropLayer = LocalAlunBackdropLayer.current
  var offsetInRoot by remember { mutableStateOf(Offset.Zero) }
  var hasPositioned by remember { mutableStateOf(false) }

  // Strict isolation: Classic and Material You never render frosted Liquid Glass
  if (!tokens.isGlass) {
    Box(
      modifier =
        modifier
          .clip(shape)
          .background(tokens.surfaceTint)
          .border(width = 0.75.dp, color = tokens.dividerColor, shape = shape)
    )
    return
  }

  val blurFrac = tokens.glassBlurFraction.coerceIn(0f, 1f)
  val tintTop =
    if (tokens.isDark) {
      Color(0xFF1D2440).copy(alpha = (0.28f + 0.24f * blurFrac + tintAlphaBoost).coerceAtMost(0.76f))
    } else {
      Color.White.copy(alpha = (0.44f + 0.28f * blurFrac + tintAlphaBoost).coerceAtMost(0.86f))
    }
  val tintBottom =
    if (tokens.isDark) {
      Color(0xFF11172B).copy(alpha = (0.22f + 0.22f * blurFrac + tintAlphaBoost).coerceAtMost(0.70f))
    } else {
      Color(0xFFEBF1FD).copy(alpha = (0.36f + 0.26f * blurFrac + tintAlphaBoost).coerceAtMost(0.82f))
    }

  val borderBrush =
    Brush.linearGradient(
      colors = listOf(tokens.glassBorderStart, tokens.glassBorderEnd, Color.White.copy(alpha = if (tokens.isDark) 0.24f else 0.70f)),
    )
  val effectiveBlurDp = tokens.glassBlurRadius.coerceAtLeast(0.dp)
  val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

  Box(
    modifier =
      modifier
        .onGloballyPositioned { coords ->
          val pos = coords.positionInRoot()
          if (!pos.x.isNaN() && !pos.y.isNaN()) {
            offsetInRoot = pos
            hasPositioned = true
          }
        }
        .clip(shape)
  ) {
    // 1. Live backdrop blur on Android 12+ hardware RenderEffect (scales smoothly from 0% to 100%)
    if (backdropLayer != null && supportsHardwareBlur && hasPositioned) {
      val blurMod =
        if (effectiveBlurDp > 0.dp) {
          Modifier.blur(radius = effectiveBlurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else {
          Modifier
        }
      Box(
        modifier =
          Modifier.matchParentSize()
            .then(blurMod)
            .drawBehind {
              translate(left = -offsetInRoot.x, top = -offsetInRoot.y) {
                drawLayer(backdropLayer)
              }
            }
      )
    }

    // 2. Subtle chromatic refraction wash underneath the milky frost veil
    val washOpacity =
      if (supportsHardwareBlur && backdropLayer != null) {
        0.07f + 0.08f * blurFrac
      } else {
        0.16f + 0.14f * blurFrac
      }
    Box(
      modifier =
        Modifier.matchParentSize().drawBehind {
          drawRect(
            brush =
              Brush.linearGradient(
                colors =
                  listOf(
                    tokens.accentGlow.copy(alpha = washOpacity),
                    AlunIndigo.copy(alpha = washOpacity * 0.85f),
                    AlunCyan.copy(alpha = washOpacity * 0.9f),
                  )
              )
          )
        }
    )

    // 3. Smooth translucent frosted glass veil + specular top/inner rim (no noisy polka-dot artifacts)
    Box(
      modifier =
        Modifier.matchParentSize()
          .background(Brush.verticalGradient(colors = listOf(tintTop, tintBottom)))
          .background(
            Brush.linearGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = if (tokens.isDark) 0.14f + 0.08f * blurFrac else 0.36f + 0.14f * blurFrac),
                  Color.White.copy(alpha = if (tokens.isDark) 0.02f else 0.08f),
                  tokens.accentGlow.copy(alpha = if (tokens.isDark) 0.08f else 0.05f),
                )
            )
          )
          .drawBehind {
            drawLine(
              color = Color.White.copy(alpha = if (tokens.isDark) 0.34f + 0.16f * blurFrac else 0.85f),
              start = Offset(size.width * 0.06f, 1.dp.toPx()),
              end = Offset(size.width * 0.94f, 1.dp.toPx()),
              strokeWidth = 1.15.dp.toPx(),
            )
          }
          .border(width = 1.05.dp, brush = borderBrush, shape = shape)
    )
  }
}

@Composable
fun AlunSurfaceCard(
  modifier: Modifier = Modifier,
  shape: Shape? = null,
  useBackdropBlur: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val tokens = LocalAlunTokens.current
  val backdropLayer = LocalAlunBackdropLayer.current
  val resolvedShape = shape ?: RoundedCornerShape(tokens.cardCornerRadius)
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current

  val pressScale by
    animateFloatAsState(
      targetValue = if (pressed && onClick != null) 0.97f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "card_press_scale",
    )

  val canUseLiveBackdropBlur = tokens.isGlass && useBackdropBlur && backdropLayer != null
  val blurFrac = tokens.glassBlurFraction.coerceIn(0f, 1f)

  val backgroundBrush =
    if (tokens.isGlass) {
      Brush.verticalGradient(
        colors =
          listOf(
            if (tokens.isDark) Color(0xFF222A45).copy(alpha = 0.38f + 0.24f * blurFrac)
            else Color.White.copy(alpha = 0.54f + 0.26f * blurFrac),
            if (tokens.isDark) Color(0xFF13192D).copy(alpha = 0.28f + 0.22f * blurFrac)
            else Color(0xFFEAF0FC).copy(alpha = 0.44f + 0.24f * blurFrac),
          )
      )
    } else {
      Brush.linearGradient(listOf(tokens.surfaceTint, tokens.surfaceTint))
    }

  val borderBrush =
    if (tokens.isGlass) {
      Brush.linearGradient(colors = listOf(tokens.glassBorderStart, tokens.glassBorderEnd))
    } else {
      Brush.linearGradient(listOf(tokens.dividerColor, tokens.dividerColor))
    }

  val clickModifier =
    if (onClick != null) {
      Modifier.clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        },
      )
    } else {
      Modifier
    }

  val shadowMod =
    when {
      tokens.isGlass ->
        Modifier.shadow(
          elevation = 10.dp,
          shape = resolvedShape,
          ambientColor = Color.Black.copy(alpha = if (tokens.isDark) 0.42f else 0.16f),
          spotColor = tokens.accentGlow.copy(alpha = 0.22f),
        )
      !tokens.isClassic ->
        Modifier.shadow(
          elevation = 2.dp,
          shape = resolvedShape,
          ambientColor = Color.Black.copy(alpha = 0.14f),
        )
      else -> Modifier
    }

  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .then(shadowMod)
        .clip(resolvedShape)
        .then(
          if (canUseLiveBackdropBlur) {
            Modifier
          } else {
            Modifier.background(backgroundBrush)
              .border(
                width = if (tokens.isGlass) 1.05.dp else 0.75.dp,
                brush = borderBrush,
                shape = resolvedShape,
              )
          }
        )
        .then(clickModifier),
  ) {
    if (canUseLiveBackdropBlur) {
      LiquidGlassBackdrop(shape = resolvedShape, modifier = Modifier.matchParentSize())
    } else if (tokens.isGlass) {
      // Smooth specular sheen + crisp top glass highlight exclusively for Liquid Glass cards
      Box(
        modifier =
          Modifier.matchParentSize()
            .drawBehind {
              drawRect(
                brush =
                  Brush.linearGradient(
                    colors =
                      listOf(
                        Color.White.copy(alpha = if (tokens.isDark) 0.10f + 0.06f * blurFrac else 0.34f + 0.10f * blurFrac),
                        Color.Transparent,
                        tokens.accentGlow.copy(alpha = if (tokens.isDark) 0.10f else 0.05f),
                      )
                  )
              )
              drawLine(
                color = Color.White.copy(alpha = if (tokens.isDark) 0.28f + 0.12f * blurFrac else 0.80f),
                start = Offset(size.width * 0.06f, 1.dp.toPx()),
                end = Offset(size.width * 0.94f, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
              )
            }
      )
    }
    content()
  }
}

@Composable
fun AmbientMeshBackground(
  accentColor: Color,
  modifier: Modifier = Modifier,
  intense: Boolean = false,
) {
  val tokens = LocalAlunTokens.current
  val baseBg = MaterialTheme.colorScheme.background

  if (!tokens.gradientBackgroundEnabled) {
    Box(modifier = modifier.background(baseBg))
    return
  }

  val animatedAccent by
    animateColorAsState(
      targetValue = accentColor,
      animationSpec = tween(durationMillis = 700),
      label = "ambient_accent",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "mesh_drift")
  val driftX by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
      label = "drift_x",
    )
  val driftY by
    infiniteTransition.animateFloat(
      initialValue = 1f,
      targetValue = 0f,
      animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Reverse),
      label = "drift_y",
    )

  Box(modifier = modifier.background(baseBg)) {
    val blurMod =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(48.dp, BlurredEdgeTreatment.Unbounded)
      } else {
        Modifier
      }

    val styleStrength = if (tokens.isGlass || intense) 1f else 0.55f

    Box(
      modifier =
        Modifier.fillMaxSize().then(blurMod).drawBehind {
          val alphaPrimary =
            (when {
              intense && tokens.isDark -> 0.50f
              intense -> 0.34f
              tokens.isDark -> 0.40f
              else -> 0.28f
            }) * styleStrength
          val alphaSecondary =
            (when {
              intense && tokens.isDark -> 0.38f
              intense -> 0.26f
              tokens.isDark -> 0.30f
              else -> 0.20f
            }) * styleStrength

          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(animatedAccent.copy(alpha = alphaPrimary), Color.Transparent),
                center = Offset(size.width * (0.2f + 0.35f * driftX), size.height * (0.14f + 0.12f * driftY)),
                radius = size.maxDimension * 0.65f,
              ),
            radius = size.maxDimension * 0.65f,
            center = Offset(size.width * (0.2f + 0.35f * driftX), size.height * (0.14f + 0.12f * driftY)),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(AlunCyan.copy(alpha = alphaSecondary), Color.Transparent),
                center = Offset(size.width * (0.85f - 0.3f * driftX), size.height * (0.45f + 0.15f * driftY)),
                radius = size.maxDimension * 0.58f,
              ),
            radius = size.maxDimension * 0.58f,
            center = Offset(size.width * (0.85f - 0.3f * driftX), size.height * (0.45f + 0.15f * driftY)),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(AlunIndigo.copy(alpha = alphaSecondary), Color.Transparent),
                center = Offset(size.width * 0.28f, size.height * 0.86f),
                radius = size.maxDimension * 0.55f,
              ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.28f, size.height * 0.86f),
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(animatedAccent.copy(alpha = alphaSecondary * 0.85f), Color.Transparent),
                center = Offset(size.width * 0.82f, size.height * 0.90f),
                radius = size.maxDimension * 0.45f,
              ),
            radius = size.maxDimension * 0.45f,
            center = Offset(size.width * 0.82f, size.height * 0.90f),
          )
        }
    )
  }
}

@Composable
fun AnimatedEqualizerBars(
  isPlaying: Boolean,
  barColor: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "eq")
  val h1 by
    infiniteTransition.animateFloat(
      initialValue = 0.25f,
      targetValue = 0.95f,
      animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq1",
    )
  val h2 by
    infiniteTransition.animateFloat(
      initialValue = 0.85f,
      targetValue = 0.2f,
      animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq2",
    )
  val h3 by
    infiniteTransition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(tween(510, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq3",
    )
  val h4 by
    infiniteTransition.animateFloat(
      initialValue = 0.7f,
      targetValue = 0.25f,
      animationSpec = infiniteRepeatable(tween(390, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq4",
    )

  val bars = if (isPlaying) listOf(h1, h2, h3, h4) else listOf(0.28f, 0.42f, 0.28f, 0.36f)

  Row(
    modifier = modifier.height(18.dp),
    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
    verticalAlignment = Alignment.Bottom,
  ) {
    bars.forEach { frac ->
      Box(
        modifier =
          Modifier
            .width(3.dp)
            .height(18.dp * frac)
            .clip(RoundedCornerShape(50))
            .background(barColor)
      )
    }
  }
}

@Composable
fun HeartBurstButton(
  isFavorite: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
  tint: Color = MaterialTheme.colorScheme.primary,
) {
  val haptic = LocalHapticFeedback.current
  val scaleAnim = remember { Animatable(1f) }
  val ringAnim = remember { Animatable(0f) }

  LaunchedEffect(isFavorite) {
    if (isFavorite) {
      scaleAnim.snapTo(0.75f)
      ringAnim.snapTo(0.2f)
      scaleAnim.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
      )
      ringAnim.animateTo(1f, tween(380))
      ringAnim.snapTo(0f)
    }
  }

  Box(modifier = modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
    if (ringAnim.value > 0f && ringAnim.value < 1f) {
      Canvas(modifier = Modifier.size(38.dp)) {
        drawCircle(
          color = tint.copy(alpha = (1f - ringAnim.value) * 0.55f),
          radius = size.minDimension * 0.5f * ringAnim.value,
          style = Stroke(width = 2.5.dp.toPx()),
        )
      }
    }
    IconButton(
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle()
      }
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        contentDescription = if (isFavorite) "Hapus dari Favorit" else "Tambah ke Favorit",
        tint = if (isFavorite) tint else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.scale(scaleAnim.value),
      )
    }
  }
}

@Composable
fun CoverArtImage(
  coverResName: String?,
  coverUri: String?,
  accentHex: Long,
  contentDescription: String,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 14.dp,
) {
  val context = LocalContext.current
  val resId =
    remember(coverResName) {
      if (!coverResName.isNullOrBlank()) {
        context.resources.getIdentifier(coverResName, "drawable", context.packageName)
      } else 0
    }
  val shape = RoundedCornerShape(cornerRadius)

  Box(
    modifier =
      modifier
        .clip(shape)
        .background(
          Brush.linearGradient(
            listOf(Color(accentHex).copy(alpha = 0.8f), Color(accentHex).copy(alpha = 0.35f))
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    when {
      !coverUri.isNullOrBlank() -> {
        AsyncImage(
          model = coverUri,
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      resId != 0 -> {
        Image(
          painter = painterResource(id = resId),
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      else -> {
        Icon(
          imageVector = Icons.Filled.MusicNote,
          contentDescription = contentDescription,
          tint = Color.White.copy(alpha = 0.9f),
          modifier = Modifier.size(32.dp),
        )
      }
    }
  }
}
