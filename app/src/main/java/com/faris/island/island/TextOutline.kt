package com.faris.island.island

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
 *
 *  - WHITE  : white glyph + thin dark outline (the "outline" look; the old plain white is gone).
 *  - BLACK  : black glyph + thin light outline.
 *  - ADAPTIVE: ink follows the artwork (light ink on dark art, dark ink on light art), with the
 *    opposite thin outline, so one of the two edges always separates it from a bright or dark patch.
 *  - OUTLINE: unchanged black fill + white outline (slightly thinner than before).
 *
 * The edge is derived from the fill luminance, so every profile gets exactly one contrasting edge
 * and no shadow: one thin edge keeps the text readable on bright artwork.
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
 * Two stacked text layers: a crisp contrasting edge drawn first, then the fill on top. Text-only: no offscreen layer, no bitmap, no opaque plate.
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
    tabularNumbers: Boolean = false,
    /** Polaritas tepi dari tinta pulau (true = tepi hitam). Null = dihitung dari warna isi. */
    edgeDark: Boolean? = null,
    /** Teks berwarna (gaya lirik kode). Null = pakai [text] polos. */
    annotated: androidx.compose.ui.text.AnnotatedString? = null,
) {
    val shown = annotated ?: androidx.compose.ui.text.AnnotatedString(text)
    if (!outlineEnabled && !contrastAssist) {
        Text(
            text = shown, modifier = modifier, color = color, style = style, fontSize = fontSize,
            fontWeight = fontWeight, maxLines = maxLines, overflow = overflow, onTextLayout = onTextLayout
        )
        return
    }
    val density = LocalDensity.current
    val sizeSp = if (fontSize != TextUnit.Unspecified) fontSize.value else 13f
    // Assist mode: edge colour from the fill luminance; explicit OUTLINE mode keeps its own colours.
    val darkEdge = edgeDark ?: inkNeedsDarkEdge(color.toArgb())
    val edgeColor = if (outlineEnabled) outlineColor
        else if (darkEdge) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    // Syntax-coloured/code lyrics need a lighter edge: the extra stroke otherwise fills the
    // counters of monospace glyphs and makes the whole line look heavier than its font weight.
    val edgeWidth = if (outlineEnabled) outlineWidth else inkEdgeDp(sizeSp).dp
    val strokePx = with(density) { edgeWidth.toPx() }
    val trackingSp = if (annotated != null) 0.04f else inkTrackingSp(sizeSp)
    val refined = style.merge(
        TextStyle(
            letterSpacing = trackingSp.sp,
            fontFeatureSettings = if (tabularNumbers) "tnum" else null
        )
    )
    val edgeStyle = refined.merge(
        TextStyle(
            drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
            // Tanpa bayangan/glow: satu tepi kontras tajam, sama untuk semua teks pulau.
            shadow = null
        )
    )
    // Tepi digambar dari teks polos yang sama, supaya warna sintaks tidak menimpa warna tepi.
    val edgeText = androidx.compose.ui.text.AnnotatedString(shown.text)
    Box(modifier) {
        Text(
            text = edgeText,
            color = edgeColor,
            style = edgeStyle,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
        Text(
            text = shown,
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
