package com.faris.island.island

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Island text, OUTLINE profile: black fill with a white outline, readable on any photo or app behind it. */
val OutlineTextFill: Color = Color.Black
val OutlineTextStroke: Color = Color.White

/**
 * STAGE 144 ink profiles (pure, unit-tested).
 *
 *  - WHITE  : white glyph + thin dark outline (the "outline" look; the old plain white is gone).
 *  - BLACK  : black glyph + thin light outline.
 *  - ADAPTIVE: ink follows the artwork (light ink on dark art, dark ink on light art), with the
 *    opposite thin outline, so one of the two edges always separates it from a bright or dark patch.
 *  - OUTLINE: unchanged black fill + white outline (slightly thinner than before).
 *
 * The edge is derived from the fill luminance, so every profile gets exactly one contrasting edge
 * plus a soft shadow instead of the previous three stacked text layers.
 */
internal fun inkNeedsDarkEdge(fillRgb: Int): Boolean {
    val r = (fillRgb shr 16) and 0xFF
    val g = (fillRgb shr 8) and 0xFF
    val b = fillRgb and 0xFF
    val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
    return luma > 0.5f
}

/** Total stroke width (dp). Half of it shows outside the glyph, so 1.4 dp reads as a 0.7 dp hairline edge. */
internal fun inkEdgeDp(fontSizeSp: Float): Float = (fontSizeSp * 0.10f).coerceIn(1.0f, 1.8f)

/** Slight tracking: opens up small glyphs so the thin edge does not fill the counters. */
internal fun inkTrackingSp(fontSizeSp: Float): Float = if (fontSizeSp <= 11f) 0.25f else 0.12f

/**
 * Two stacked text layers: a contrasting edge drawn first (with a soft shadow in adaptive/white/black
 * profiles), then the fill on top. Text-only: no offscreen layer, no bitmap, no opaque plate.
 */
@Composable
fun OutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = OutlineTextFill,
    outlineColor: Color = OutlineTextStroke,
    outlineWidth: Dp = 2.0f.dp,
    style: TextStyle = TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Start),
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    outlineEnabled: Boolean = true,
    /** Thin contrasting edge + soft shadow for WHITE/BLACK/ADAPTIVE; no opaque text plate. */
    contrastAssist: Boolean = false,
    /** Tabular figures so a running timestamp does not jitter in width. */
    tabularNumbers: Boolean = false
) {
    if (!outlineEnabled && !contrastAssist) {
        Text(
            text = text, modifier = modifier, color = color, style = style, fontSize = fontSize,
            fontWeight = fontWeight, maxLines = maxLines, overflow = overflow, onTextLayout = onTextLayout
        )
        return
    }
    val density = LocalDensity.current
    val sizeSp = if (fontSize != TextUnit.Unspecified) fontSize.value else 13f
    // Assist mode: edge colour from the fill luminance; explicit OUTLINE mode keeps its own colours.
    val darkEdge = inkNeedsDarkEdge(color.toArgb())
    val edgeColor = if (outlineEnabled) outlineColor
        else if (darkEdge) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    val strokePx = with(density) { (if (outlineEnabled) outlineWidth.toPx() else inkEdgeDp(sizeSp).dp.toPx()) }
    val refined = style.merge(
        TextStyle(
            letterSpacing = inkTrackingSp(sizeSp).sp,
            fontFeatureSettings = if (tabularNumbers) "tnum" else null
        )
    )
    val edgeStyle = refined.merge(
        TextStyle(
            drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
            // One soft contact shadow under the edge only (cheap glyph shadow, not an elevation).
            shadow = if (outlineEnabled) null else Shadow(
                color = if (darkEdge) Color.Black.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.22f),
                offset = Offset(0f, with(density) { 0.8f.dp.toPx() }),
                blurRadius = with(density) { 2.4f.dp.toPx() }
            )
        )
    )
    Box(modifier) {
        Text(
            text = text,
            color = edgeColor,
            style = edgeStyle,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
        Text(
            text = text,
            color = color,
            style = refined,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = onTextLayout
        )
    }
}
