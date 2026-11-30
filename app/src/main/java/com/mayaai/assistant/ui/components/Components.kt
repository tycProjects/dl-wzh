package com.mayaai.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mayaai.assistant.ui.theme.MayaBackground
import com.mayaai.assistant.ui.theme.MayaColors
import com.mayaai.assistant.ui.theme.MayaGradient

/** Glassmorphism card: translucent fill with a glowing gradient border. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = MayaColors.Cyan,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color(0x0AFFFFFF))))
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.7f), MayaColors.Purple.copy(alpha = 0.35f))), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GradientTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.headlineMedium.copy(brush = MayaGradient)
    )
}

/** Round glowing icon button used for the voice controls. */
@Composable
fun NeonIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 56.dp,
    accent: Color = MayaColors.Cyan,
    filled: Boolean = false
) {
    val alpha = if (enabled) 1f else 0.35f
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) accent.copy(alpha = 0.28f * alpha) else Color(0x14FFFFFF))
            .border(1.5.dp, accent.copy(alpha = alpha), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size)) {
            Icon(icon, contentDescription = contentDescription, tint = accent.copy(alpha = alpha), modifier = Modifier.size(size * 0.45f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize().background(MayaBackground)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MayaColors.TextPrimary,
                        navigationIconContentColor = MayaColors.Cyan
                    )
                )
            }
        ) { padding ->
            val base = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)
            Column(
                modifier = if (scrollable) base.verticalScroll(rememberScrollState()) else base,
                content = content
            )
        }
    }
}

@Composable
fun mayaFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MayaColors.TextPrimary,
    unfocusedTextColor = MayaColors.TextPrimary,
    focusedBorderColor = MayaColors.Cyan,
    unfocusedBorderColor = MayaColors.Cyan.copy(alpha = 0.35f),
    cursorColor = MayaColors.Cyan,
    focusedLabelColor = MayaColors.Cyan,
    unfocusedLabelColor = MayaColors.TextSecondary
)

@Composable
fun StatusMessage(message: String?, isError: Boolean, modifier: Modifier = Modifier) {
    if (message.isNullOrBlank()) return
    Text(
        text = message,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MayaColors.Danger else MayaColors.Ok
    )
}
