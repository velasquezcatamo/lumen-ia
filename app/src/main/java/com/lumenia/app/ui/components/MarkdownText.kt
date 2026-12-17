package com.lumenia.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumenia.app.ui.theme.CodeBackgroundDark
import com.lumenia.app.ui.theme.CodeBackgroundLight
import com.lumenia.app.ui.theme.DarkBorder
import com.lumenia.app.ui.theme.LightBorder

sealed class MarkdownBlock {
    data class Paragraph(val text: String) : MarkdownBlock()
    data class Code(val language: String, val code: String) : MarkdownBlock()
}

@Composable
fun MarkdownText(
    content: String,
    modifier: Modifier = Modifier,
    isDark: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val blocks = parseMarkdown(content)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> {
                    val annotatedString = buildFormattedText(block.text, isDark)
                    Text(
                        text = annotatedString,
                        color = textColor,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 22.sp
                    )
                }

                is MarkdownBlock.Code -> {
                    CodeBlock(
                        language = block.language,
                        code = block.code,
                        isDark = isDark
                    )
                }
            }
        }
    }
}

@Composable
fun CodeBlock(
    language: String,
    code: String,
    isDark: Boolean
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val codeBg = if (isDark) CodeBackgroundDark else CodeBackgroundLight
    val borderColor = if (isDark) DarkBorder else LightBorder
    val codeColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(codeBg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        // Header with Language tag and Copy button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isDark) Color(0xFF141A29) else Color(0xFFE2E8F0))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "código" }.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                androidx.compose.foundation.clickable.run {
                    Text(
                        text = "Copiar",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.androidxClickable {
                            clipboardManager.setText(AnnotatedString(code))
                            Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // Code content horizontally scrollable
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = codeColor
            )
        }
    }
}

// Inline helper to avoid complex imports
private fun Modifier.androidxClickable(onClick: () -> Unit): Modifier =
    this.then(androidx.compose.foundation.clickable(onClick = onClick))

private fun parseMarkdown(raw: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = raw.lines()
    var inCode = false
    var currentLang = ""
    val codeBuilder = StringBuilder()
    val textBuilder = StringBuilder()

    for (line in lines) {
        if (line.trim().startsWith("```")) {
            if (inCode) {
                // End code block
                blocks.add(MarkdownBlock.Code(currentLang, codeBuilder.toString().trimEnd()))
                codeBuilder.clear()
                currentLang = ""
                inCode = false
            } else {
                // Flush text before code
                if (textBuilder.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Paragraph(textBuilder.toString().trimEnd()))
                    textBuilder.clear()
                }
                currentLang = line.trim().removePrefix("```").trim()
                inCode = true
            }
        } else if (inCode) {
            if (codeBuilder.isNotEmpty()) codeBuilder.append("\n")
            codeBuilder.append(line)
        } else {
            if (textBuilder.isNotEmpty()) textBuilder.append("\n")
            textBuilder.append(line)
        }
    }

    if (inCode) {
        blocks.add(MarkdownBlock.Code(currentLang, codeBuilder.toString().trimEnd()))
    } else if (textBuilder.isNotEmpty()) {
        blocks.add(MarkdownBlock.Paragraph(textBuilder.toString().trimEnd()))
    }

    return blocks.ifEmpty { listOf(MarkdownBlock.Paragraph("")) }
}

private fun buildFormattedText(text: String, isDark: Boolean): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val len = text.length

        while (i < len) {
            // Check for bold **text**
            if (i + 1 < len && text[i] == '*' && text[i + 1] == '*') {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    val boldText = text.substring(i + 2, end)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(boldText)
                    pop()
                    i = end + 2
                    continue
                }
            }

            // Check for inline code `text`
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    val inlineCode = text.substring(i + 1, end)
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            background = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                            color = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
                        )
                    )
                    append(" $inlineCode ")
                    pop()
                    i = end + 1
                    continue
                }
            }

            append(text[i])
            i++
        }
    }
}
