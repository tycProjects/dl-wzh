package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GoldOrnamentDivider
import com.example.ui.components.GoldenCrownEmblem
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureGold
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  onSplashComplete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var revealed by remember { mutableStateOf(false) }

  val crownScale by
    animateFloatAsState(
      targetValue = if (revealed) 1f else 0.92f,
      animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
      label = "splash_crown_scale",
    )
  val contentAlpha by
    animateFloatAsState(
      targetValue = if (revealed) 1f else 0.72f,
      animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
      label = "splash_content_alpha",
    )

  LaunchedEffect(Unit) {
    revealed = true
    delay(2100)
    onSplashComplete()
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ObsidianBlack)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onSplashComplete,
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("splash_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                PureGold.copy(alpha = 0.09f),
                AntiqueGold.copy(alpha = 0.03f),
                Color.Transparent,
              ),
            center = Offset(size.width / 2f, size.height * 0.44f),
            radius = size.minDimension * 0.62f,
          )
      )
    }

    Column(
      modifier =
        Modifier.padding(horizontal = 32.dp).graphicsLayer {
          alpha = contentAlpha
        },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      GoldenCrownEmblem(
        size = 196.dp,
        showAmbientAura = true,
        modifier =
          Modifier.graphicsLayer {
              scaleX = crownScale
              scaleY = crownScale
            }
            .testTag("splash_crown_logo"),
      )

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.brand_title),
        style =
          MaterialTheme.typography.displayLarge.copy(
            brush =
              Brush.linearGradient(
                colors = listOf(AntiqueGold, PureGold, BrightGold, PureGold)
              ),
            fontWeight = FontWeight.Bold,
            letterSpacing = 5.sp,
          ),
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("splash_brand_title"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      GoldOrnamentDivider(lineWidth = 44.dp)

      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = stringResource(R.string.brand_tagline),
        style =
          MaterialTheme.typography.labelLarge.copy(
            color = ChampagneGold.copy(alpha = 0.90f),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = 3.5.sp,
          ),
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("splash_tagline"),
      )
    }
  }
}
