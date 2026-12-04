package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.IslamicGeometricPattern
import com.example.ui.theme.CrescentGold
import com.example.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current

    var showCrescent by remember { mutableStateOf(reducedMotion) }
    var showLogo by remember { mutableStateOf(reducedMotion) }
    var showTagline by remember { mutableStateOf(reducedMotion) }
    var showAnvex by remember { mutableStateOf(reducedMotion) }

    val logoScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
    val glowAlpha = remember { Animatable(if (reducedMotion) 0.45f else 0f) }

    LaunchedEffect(Unit) {
        if (reducedMotion) {
            delay(700L)
            onFinished()
        } else {
            delay(180L)
            showCrescent = true
            glowAlpha.animateTo(0.55f, tween(700, easing = FastOutSlowInEasing))
            showLogo = true
            logoScale.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            delay(220L)
            showTagline = true
            delay(260L)
            showAnvex = true
            delay(1300L)
            onFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040507))
            .safeDrawingPadding()
    ) {
        // Animated Islamic geometric background
        IslamicGeometricPattern(
            modifier = Modifier.fillMaxSize(),
            tint = CrescentGold.copy(alpha = 0.14f)
        )

        // Radial gold lighting aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrescentGold.copy(alpha = glowAlpha.value * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.38f),
                    radius = size.minDimension * 0.55f
                ),
                center = Offset(size.width / 2f, size.height * 0.38f),
                radius = size.minDimension * 0.55f
            )
        }

        // Skip button for convenience
        TextButton(
            onClick = onFinished,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .testTag("splash_skip_button")
        ) {
            Text("Skip", color = Color(0xFF9CA3AF))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(
                    visible = showCrescent,
                    enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { -30 }
                ) {
                    CrescentMoonMark(modifier = Modifier.size(46.dp))
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedVisibility(
                    visible = showLogo,
                    enter = fadeIn(tween(650))
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.man_of_fajar_emblem),
                            contentDescription = "MAN OF FAJAR Brand Artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(176.dp)
                                .scale(logoScale.value)
                                .clip(RoundedCornerShape(32.dp))
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "MAN OF FAJAR™",
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            letterSpacing = 2.6.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedVisibility(
                    visible = showTagline,
                    enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { 20 }
                ) {
                    Text(
                        text = "Rise With Faith. Live With Purpose.",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrescentGold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            AnimatedVisibility(
                visible = showAnvex,
                enter = fadeIn(tween(550))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 1.dp)
                            .background(CrescentGold.copy(alpha = 0.45f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "POWERED BY ANVEX™",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD1D5DB),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CrescentMoonMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f
        val outer = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r))
        }
        val inner = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    cx - r * 0.55f,
                    cy - r * 0.95f,
                    cx + r * 1.15f,
                    cy + r * 0.75f
                )
            )
        }
        val crescent = Path().apply {
            op(outer, inner, androidx.compose.ui.graphics.PathOperation.Difference)
        }
        drawPath(crescent, color = CrescentGold)
    }
}
