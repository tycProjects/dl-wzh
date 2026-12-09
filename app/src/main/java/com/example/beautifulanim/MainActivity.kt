package com.example.beautifulanim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { AnimScreen() }
        }
    }
}

@Composable
fun AnimScreen() {
    val scope = rememberCoroutineScope()

    // Moving gradient background
    val bgT = rememberInfiniteTransition(label = "bg")
    val shift by bgT.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift"
    )
    val top = lerp(Color(0xFF12063B), Color(0xFF3A0CA3), shift)
    val bottom = lerp(Color(0xFF4361EE), Color(0xFFF72585), shift)

    // Tap burst + counter
    val burst = remember { Animatable(0f) }
    var count by remember { mutableIntStateOf(0) }

    // Title entrance
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, bottom)))
    ) {
        Stars()

        Column(
            Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(24.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(900)) + slideInVertically(tween(900)) { -it / 2 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Beautiful Animation",
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Jetpack Compose",
                        color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp
                    )
                }
            }

            Radar(burst = burst.value, modifier = Modifier.size(320.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = count,
                    transitionSpec = {
                        (slideInVertically(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                            (slideOutVertically(tween(300)) { -it } + fadeOut(tween(300)))
                    },
                    label = "counter"
                ) { n ->
                    Text(
                        "$n", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(12.dp))
                BouncyButton("Tap me") {
                    count++
                    scope.launch {
                        burst.snapTo(0f)
                        burst.animateTo(1f, tween(1000))
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Pulsing rings + glowing core + two orbiting dot rings. */
@Composable
fun Radar(burst: Float, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "radar")
    val wave by t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "wave"
    )
    val spin by t.animateFloat(
        0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "spin"
    )
    val breathe by t.animateFloat(
        0.88f, 1.12f,
        infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "breathe"
    )

    Canvas(modifier) {
        val c = center
        val maxR = size.minDimension / 2f

        // expanding rings
        for (i in 0 until 3) {
            val p = (wave + i / 3f) % 1f
            drawCircle(
                color = Color.White.copy(alpha = (1f - p) * 0.55f),
                radius = maxR * p,
                center = c,
                style = Stroke(width = 3.dp.toPx())
            )
        }

        // tap burst ring
        if (burst > 0f && burst < 1f) {
            drawCircle(
                color = Color(0xFFFFD6F0).copy(alpha = 1f - burst),
                radius = maxR * burst,
                center = c,
                style = Stroke(width = 7.dp.toPx())
            )
        }

        // inner orbit (clockwise)
        for (i in 0 until 6) {
            val a = (spin + i * 60f) * (PI.toFloat() / 180f)
            val r = maxR * 0.5f
            val pulse = 0.6f + 0.4f * abs(sin(a * 2f))
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 6.dp.toPx() * pulse + 2.dp.toPx(),
                center = Offset(c.x + r * cos(a), c.y + r * sin(a))
            )
        }

        // outer orbit (counter-clockwise)
        for (i in 0 until 4) {
            val a = (-spin * 1.5f + i * 90f) * (PI.toFloat() / 180f)
            val r = maxR * 0.78f
            drawCircle(
                color = Color(0xFFFFC8DD).copy(alpha = 0.85f),
                radius = 5.dp.toPx(),
                center = Offset(c.x + r * cos(a), c.y + r * sin(a))
            )
        }

        // glowing core
        val coreR = maxR * 0.22f * breathe
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.75f), Color.Transparent),
                center = c, radius = coreR * 2.6f
            ),
            radius = coreR * 2.6f, center = c
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, Color(0xFFBDB2FF)),
                center = c, radius = coreR
            ),
            radius = coreR, center = c
        )
    }
}

/** Twinkling background stars. */
@Composable
fun Stars() {
    val stars = remember {
        val rnd = Random(7)
        List(40) { Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * 6f) }
    }
    val t = rememberInfiniteTransition(label = "stars")
    val phase by t.animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "phase"
    )
    Canvas(Modifier.fillMaxSize()) {
        stars.forEach { (x, y, off) ->
            val a = 0.15f + 0.75f * abs(sin(phase + off))
            drawCircle(
                color = Color.White.copy(alpha = a),
                radius = (1f + off / 4f).dp.toPx(),
                center = Offset(x * size.width, y * size.height)
            )
        }
    }
}

/** Button that squishes and springs back when pressed. */
@Composable
fun BouncyButton(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMedium),
        label = "scale"
    )
    Button(
        onClick = onClick,
        interactionSource = source,
        shape = RoundedCornerShape(32.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White, contentColor = Color(0xFF3A0CA3)
        ),
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(56.dp)
    ) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
    }
}
