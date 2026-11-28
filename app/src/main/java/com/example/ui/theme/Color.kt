package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Core Brand Gradient Palette
val MemoraBlue = Color(0xFF3B82F6)
val MemoraOcean = Color(0xFF0EA5E9)
val MemoraGreen = Color(0xFF22C55E)

val MemoraBrandGradient = Brush.linearGradient(
    colors = listOf(MemoraBlue, MemoraOcean, MemoraGreen)
)

val MemoraStoryRingGradient = Brush.sweepGradient(
    colors = listOf(MemoraBlue, MemoraOcean, MemoraGreen, MemoraBlue)
)

// Light Theme Surfaces & Inks
val LightBackgroundBase = Color(0xFFF3F7FF)
val LightGlassSurface = Color(0xCCFFFFFF)
val LightGlassSurfaceStrong = Color(0xE8FFFFFF)
val LightGlassBorder = Color(0xB3FFFFFF)
val LightGlassHighlight = Color(0xFFFFFFFF)
val LightInkPrimary = Color(0xFF0F172A)
val LightInkSecondary = Color(0xFF475569)
val LightMeshBlue = Color(0xFFBFDBFE)
val LightMeshOcean = Color(0xFFBAE6FD)
val LightMeshGreen = Color(0xFFBBF7D0)

// Dark Theme Surfaces & Inks
val DarkBackgroundBase = Color(0xFF060B16)
val DarkGlassSurface = Color(0xAA0F172A)
val DarkGlassSurfaceStrong = Color(0xDD0F172A)
val DarkGlassBorder = Color(0x38E2E8F0)
val DarkGlassHighlight = Color(0x26FFFFFF)
val DarkInkPrimary = Color(0xFFF8FAFC)
val DarkInkSecondary = Color(0xFF94A3B8)
val DarkMeshBlue = Color(0xFF1D4ED8)
val DarkMeshOcean = Color(0xFF0369A1)
val DarkMeshGreen = Color(0xFF15803D)

// Semantic Accents
val MemoraDanger = Color(0xFFEF4444)
val MemoraWarning = Color(0xFFF59E0B)
val MemoraHeartRed = Color(0xFFF43F5E)
