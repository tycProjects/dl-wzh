package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold

@Composable
fun GoldenCrownEmblem(
  modifier: Modifier = Modifier,
  size: Dp = 180.dp,
  showAmbientAura: Boolean = true,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "crown_aura")
  val auraPulse by
    infiniteTransition.animateFloat(
      initialValue = 0.20f,
      targetValue = 0.36f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "aura_pulse",
    )

  Box(
    modifier = modifier.size(size * 1.25f),
    contentAlignment = Alignment.Center,
  ) {
    if (showAmbientAura) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  PureGold.copy(alpha = auraPulse),
                  AntiqueGold.copy(alpha = auraPulse * 0.35f),
                  Color.Transparent,
                ),
              center = Offset(this.size.width / 2f, this.size.height / 2f),
              radius = this.size.minDimension / 2f,
            )
        )
      }
    }

    // Single-pass radial vignette blends the dark backdrop seamlessly into #000000 without offscreen FBO stalls
    Image(
      painter = painterResource(id = R.drawable.crown_launcher_icon_1796527673484),
      contentDescription = stringResource(R.string.cd_golden_crown),
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(size)
          .clip(CircleShape)
          .drawWithContent {
            drawContent()
            drawRect(
              brush =
                Brush.radialGradient(
                  0.0f to Color.Transparent,
                  0.70f to Color.Transparent,
                  1.0f to ObsidianBlack,
                )
            )
          },
    )
  }
}

@Composable
fun LuxuryGoldButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = "luxury_gold_button",
) {
  val shape = RoundedCornerShape(16.dp)
  val interactionSource = remember { MutableInteractionSource() }
  val goldBrush =
    Brush.horizontalGradient(
      colors =
        if (enabled) {
          listOf(AntiqueGold, PureGold, BrightGold, PureGold)
        } else {
          listOf(AntiqueGold.copy(alpha = 0.45f), PureGold.copy(alpha = 0.45f))
        }
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .height(56.dp)
        .shadow(
          elevation = if (enabled) 16.dp else 0.dp,
          shape = shape,
          ambientColor = PureGold.copy(alpha = 0.45f),
          spotColor = PureGold.copy(alpha = 0.55f),
        )
        .clip(shape)
        .background(brush = goldBrush)
        .border(
          width = 1.dp,
          color = BrightGold.copy(alpha = 0.65f),
          shape = shape,
        )
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = ripple(color = ObsidianBlack),
          role = Role.Button,
          onClick = onClick,
        )
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style =
        MaterialTheme.typography.labelLarge.copy(
          color = ObsidianBlack,
          fontWeight = FontWeight.Bold,
          letterSpacing = 2.6.sp,
          fontSize = 15.sp,
        ),
    )
  }
}

@Composable
fun GoldOrnamentDivider(
  modifier: Modifier = Modifier,
  lineWidth: Dp = 56.dp,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.width(lineWidth)
          .height(1.dp)
          .background(
            Brush.horizontalGradient(
              colors = listOf(Color.Transparent, PureGold.copy(alpha = 0.75f))
            )
          )
    )
    Spacer(modifier = Modifier.width(10.dp))
    Box(
      modifier =
        Modifier.size(6.dp)
          .graphicsLayer { rotationZ = 45f }
          .background(PureGold)
    )
    Spacer(modifier = Modifier.width(10.dp))
    Box(
      modifier =
        Modifier.width(lineWidth)
          .height(1.dp)
          .background(
            Brush.horizontalGradient(
              colors = listOf(PureGold.copy(alpha = 0.75f), Color.Transparent)
            )
          )
    )
  }
}
