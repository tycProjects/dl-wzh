package com.hoangsub.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Charcoal = Color(0xFF121212)
val CharcoalElevated = Color(0xFF1B1B22)
val CharcoalCard = Color(0xFF202029)
val CharcoalBorder = Color(0xFF2E2E3A)
val Purple = Color(0xFF7C4DFF)
val PurpleDeep = Color(0xFF5E35B1)
val Blue = Color(0xFF2979FF)
val BlueDeep = Color(0xFF1565C0)
val TextPrimary = Color(0xFFEDEDF2)
val TextSecondary = Color(0xFFA6A6B8)
val Success = Color(0xFF37C978)
val Warning = Color(0xFFFFB74D)
val Danger = Color(0xFFFF5370)

val AccentGradient = Brush.linearGradient(listOf(Purple, Blue))
val PurpleGradient = Brush.linearGradient(listOf(Purple, PurpleDeep))
val BlueGradient = Brush.linearGradient(listOf(Blue, BlueDeep))

object StageColors {
    val video = Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFF4527A0)))
    val tts = Brush.linearGradient(listOf(Color(0xFF2979FF), Color(0xFF0D47A1)))
    val srt = Brush.linearGradient(listOf(Color(0xFF00BFA5), Color(0xFF00695C)))
    val tools = Brush.linearGradient(listOf(Color(0xFFFF7043), Color(0xFFBF360C)))
    val ocr = Brush.linearGradient(listOf(Color(0xFFEC407A), Color(0xFF880E4F)))
    val ai = Brush.linearGradient(listOf(Color(0xFFAB47BC), Color(0xFF4A148C)))
}
