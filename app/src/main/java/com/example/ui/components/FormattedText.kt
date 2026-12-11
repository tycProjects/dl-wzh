package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily

private sealed interface TextBlock {
    data class Paragraph(val text: String) : TextBlock
    data class Bullet(val text: String) : TextBlock
    data class CodeBlock(val code: String) : TextBlock
}

@Composable
fun FormattedAiResponseText(
    rawText: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val blocks = remember(rawText) { parseResponseBlocks(rawText) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is TextBlock.Paragraph -> {
                    Text(
                        text = formatInlineMarkdown(block.text, accentColor),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = textColor,
                            lineHeight = 21.sp
                        )
                    )
                }

                is TextBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = formatInlineMarkdown(block.text, accentColor),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = textColor,
                                lineHeight = 20.sp
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is TextBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF060A12))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = block.code,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = Color(0xFFBAE6FD),
                                lineHeight = 18.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun parseResponseBlocks(rawText: String): List<TextBlock> {
    val lines = rawText.lines()
    val result = mutableListOf<TextBlock>()
    var inCodeBlock = false
    val codeBuffer = StringBuilder()

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (!inCodeBlock) {
                inCodeBlock = true
                codeBuffer.clear()
            } else {
                inCodeBlock = false
                if (codeBuffer.isNotBlank()) {
                    result.add(TextBlock.CodeBlock(codeBuffer.toString().trimEnd()))
                }
            }
            continue
        }

        if (inCodeBlock) {
            codeBuffer.appendLine(line)
            continue
        }

        if (trimmed.isEmpty()) continue

        when {
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                result.add(TextBlock.Bullet(trimmed.drop(2).trim()))
            }
            trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                val heading = trimmed.trimStart('#').trim()
                result.add(TextBlock.Paragraph("**$heading**"))
            }
            else -> {
                result.add(TextBlock.Paragraph(trimmed))
            }
        }
    }

    if (inCodeBlock && codeBuffer.isNotBlank()) {
        result.add(TextBlock.CodeBlock(codeBuffer.toString().trimEnd()))
    }
    return result
}

private fun formatInlineMarkdown(text: String, accentColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFamily,
                            color = accentColor,
                            background = Color(0xFF0A1426)
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                    continue
                }
            }
            append(text[i])
            i++
        }
    }
}
