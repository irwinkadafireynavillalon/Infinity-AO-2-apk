package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InfinityOnlineGreen
import com.example.ui.theme.LocalInfinityTokens
import com.example.ui.theme.MonoFontFamily

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class MathFormula(val formula: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : MdBlock
}

@Composable
fun MarkdownRichRenderer(
    markdown: String,
    onCopyCode: (String) -> Unit,
    onRunInTerminal: (String, Boolean) -> Unit,
    onSendToStudio: (String, String) -> Unit,
    onSaveRecipe: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1, 2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = buildInlineAnnotated(block.text, cs.onSurface, cs.primary, tokens.cardColor),
                        style = style,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotated(block.text, cs.onSurface, cs.primary, tokens.cardColor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface
                    )
                }
                is MdBlock.Quote -> {
                    Surface(
                        color = cs.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(cs.primary, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = buildInlineAnnotated(block.text, cs.onSurfaceVariant, cs.primary, tokens.cardColor),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
                is MdBlock.MathFormula -> {
                    Surface(
                        color = cs.background,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, cs.tertiary.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Functions,
                                contentDescription = "Fórmula matemática",
                                tint = cs.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = block.formula,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = cs.onBackground
                            )
                        }
                    }
                }
                is MdBlock.TableBlock -> {
                    Surface(
                        color = cs.background,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, tokens.borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .background(tokens.cardColor, RoundedCornerShape(6.dp))
                                    .padding(vertical = 6.dp, horizontal = 8.dp)
                            ) {
                                block.headers.forEach { header ->
                                    Text(
                                        text = header,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary,
                                        modifier = Modifier.width(136.dp).padding(end = 8.dp)
                                    )
                                }
                            }
                            block.rows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = tokens.borderColor.copy(alpha = 0.5f))
                                Row(
                                    modifier = Modifier
                                        .background(if (idx % 2 == 1) cs.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent)
                                        .padding(vertical = 6.dp, horizontal = 8.dp)
                                ) {
                                    block.headers.indices.forEach { colIdx ->
                                        Text(
                                            text = row.getOrElse(colIdx) { "" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onBackground,
                                            modifier = Modifier.width(136.dp).padding(end = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is MdBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code,
                        onCopy = { onCopyCode(block.code) },
                        onRunTerminal = { useShizuku -> onRunInTerminal(block.code, useShizuku) },
                        onSendStudio = {
                            val ext = when (block.language.lowercase()) {
                                "kotlin", "kt" -> "kt"
                                "python", "py" -> "py"
                                "bash", "sh" -> "sh"
                                "json" -> "json"
                                "sql" -> "sql"
                                else -> "txt"
                            }
                            onSendToStudio("snippet_${System.currentTimeMillis() % 10000}.$ext", block.code)
                        },
                        onSaveRecipe = {
                            val ext = if (block.language.equals("python", true) || block.language.equals("py", true)) "py" else "sh"
                            onSaveRecipe("receta_${System.currentTimeMillis() % 10000}.$ext", block.code)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    onCopy: () -> Unit,
    onRunTerminal: (Boolean) -> Unit,
    onSendStudio: () -> Unit,
    onSaveRecipe: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tokens = LocalInfinityTokens.current
    val highlighted = remember(code, language) { highlightSyntax(code, language) }
    val needsShizuku = remember(code) {
        val l = code.lowercase()
        l.contains("rish") || l.contains("pm ") || l.contains("dumpsys") || l.contains("cmd ")
    }

    Surface(
        color = Color(0xFF09080D),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161320))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = language.uppercase().ifBlank { "CÓDIGO" },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = cs.primary
                )
                Text(
                    text = "${code.lines().size} líneas",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFCBD5E1)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                Text(
                    text = highlighted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = MonoFontFamily,
                        lineHeight = 18.sp
                    )
                )
            }

            HorizontalDivider(color = tokens.borderColor)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                CodeMiniAction(Icons.Outlined.ContentCopy, "Copiar", Color(0xFFF5F2FA), onCopy)
                CodeMiniAction(
                    Icons.Rounded.Terminal,
                    if (needsShizuku) "Shizuku" else "Terminal",
                    InfinityOnlineGreen
                ) { onRunTerminal(needsShizuku) }
                CodeMiniAction(Icons.Rounded.Code, "Studio", cs.primary, onSendStudio)
                CodeMiniAction(Icons.Outlined.BookmarkAdd, "Receta", Color(0xFF38BDF8), onSaveRecipe)
            }
        }
    }
}

@Composable
private fun CodeMiniAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1D1829))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.SemiBold)
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val result = mutableListOf<MdBlock>()
    val lines = raw.replace("\r\n", "\n").lines()
    var i = 0
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            val joined = paragraphBuffer.joinToString("\n").trim()
            if (joined.isNotBlank()) result.add(MdBlock.Paragraph(joined))
            paragraphBuffer.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.startsWith("```")) {
            flushParagraph()
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            result.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        if (trimmed.contains("$$")) {
            val cleaned = trimmed.replace("`", "").trim()
            val extracted = cleaned.substringAfter("$$").substringBeforeLast("$$").trim()
            if (extracted.isNotBlank()) {
                flushParagraph()
                result.add(MdBlock.MathFormula(extracted))
                i++
                continue
            }
        }

        if (trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().contains("---")) {
            flushParagraph()
            val headers = trimmed.trim('|').split("|").map { it.trim() }
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(lines[i].trim().trim('|').split("|").map { it.trim() })
                i++
            }
            result.add(MdBlock.TableBlock(headers, rows))
            continue
        }

        if (trimmed.startsWith("#")) {
            flushParagraph()
            val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 4)
            result.add(MdBlock.Heading(level, trimmed.drop(level).trim()))
            i++
            continue
        }

        if (trimmed.startsWith(">")) {
            flushParagraph()
            result.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            i++
            continue
        }

        if (trimmed.isBlank()) {
            flushParagraph()
        } else {
            paragraphBuffer.add(line)
        }
        i++
    }
    flushParagraph()
    return result
}

private fun buildInlineAnnotated(
    text: String,
    boldColor: Color,
    codeFg: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append(text[i]); i++
                }
            }
            text.startsWith("`", i) -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = codeFg, background = codeBg))
                    append(" ${text.substring(i + 1, end)} ")
                    pop()
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            text.startsWith("*", i) && !text.startsWith("* ", i) -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

private fun highlightSyntax(code: String, lang: String): AnnotatedString {
    val keywords = setOf(
        "fun", "val", "var", "class", "object", "interface", "return", "if", "else", "when", "for",
        "while", "import", "package", "suspend", "private", "public", "def", "from", "select",
        "where", "insert", "update", "delete", "sudo", "rish", "dumpsys", "pm", "am", "echo", "cd", "ls"
    )
    val kwColor = Color(0xFFFFD400)
    val strColor = Color(0xFF4ADE80)
    val commentColor = Color(0xFF94A3B8)
    val numColor = Color(0xFF38BDF8)

    return buildAnnotatedString {
        code.lines().forEachIndexed { lineIdx, line ->
            if (lineIdx > 0) append('\n')
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || (trimmed.startsWith("#") && !lang.equals("markdown", true))) {
                pushStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
                append(line)
                pop()
            } else {
                var i = 0
                while (i < line.length) {
                    val ch = line[i]
                    when {
                        ch == '"' || ch == '\'' -> {
                            val end = line.indexOf(ch, i + 1)
                            val stop = if (end > i) end + 1 else line.length
                            pushStyle(SpanStyle(color = strColor))
                            append(line.substring(i, stop))
                            pop()
                            i = stop
                        }
                        ch.isLetter() || ch == '_' -> {
                            var end = i + 1
                            while (end < line.length && (line[end].isLetterOrDigit() || line[end] == '_')) end++
                            val word = line.substring(i, end)
                            if (word in keywords) {
                                pushStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.SemiBold))
                                append(word)
                                pop()
                            } else {
                                pushStyle(SpanStyle(color = Color(0xFFF5F2FA)))
                                append(word)
                                pop()
                            }
                            i = end
                        }
                        ch.isDigit() -> {
                            var end = i + 1
                            while (end < line.length && (line[end].isDigit() || line[end] == '.')) end++
                            pushStyle(SpanStyle(color = numColor))
                            append(line.substring(i, end))
                            pop()
                            i = end
                        }
                        else -> {
                            pushStyle(SpanStyle(color = Color(0xFFCBD5E1)))
                            append(ch)
                            pop()
                            i++
                        }
                    }
                }
            }
        }
    }
}
