package com.balloon.vault.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap
import kotlin.math.max

sealed class ParsedMessageBlock {
    data class Heading(val level: Int, val styled: AnnotatedString) : ParsedMessageBlock()
    data class Paragraph(val styled: AnnotatedString) : ParsedMessageBlock()
    data class BulletItem(val indentLevel: Int, val bullet: String, val styled: AnnotatedString) : ParsedMessageBlock()
    data class Divider(val id: Int) : ParsedMessageBlock()
    data class CodeBlock(
        val language: String,
        val rawCode: String,
        val highlightedCode: AnnotatedString
    ) : ParsedMessageBlock()

    data class DisplayFormula(val latex: String) : ParsedMessageBlock()
    data class MarkdownTable(val rows: List<List<AnnotatedString>>) : ParsedMessageBlock()
}

object MessageMarkdownParser {
    private const val MAX_CACHE_ENTRIES = 220
    private val cache = object : LinkedHashMap<Int, List<ParsedMessageBlock>>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Int, List<ParsedMessageBlock>>?
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    fun parse(rawMarkdown: String): List<ParsedMessageBlock> {
        val hash = rawMarkdown.hashCode()
        synchronized(cache) {
            cache[hash]?.let { return it }
        }
        val blocks = parseInternal(rawMarkdown)
        synchronized(cache) {
            cache[hash] = blocks
        }
        return blocks
    }

    fun parseInline(rawInline: String): AnnotatedString = parseInlineMarkdown(rawInline)

    private fun parseInternal(raw: String): List<ParsedMessageBlock> {
        val blocks = mutableListOf<ParsedMessageBlock>()
        val lines = raw.replace("\r\n", "\n").lines()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Horizontal rule (`---` or `***`)
            if (HR_REGEX.matches(trimmed)) {
                blocks.add(ParsedMessageBlock.Divider(i))
                i++
                continue
            }

            // 1. Fenced Code Block (```lang ... ```) — never show raw markdown backticks!
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++
                val rawCode = codeLines.joinToString("\n").trimEnd()
                blocks.add(
                    ParsedMessageBlock.CodeBlock(
                        language = lang,
                        rawCode = rawCode,
                        highlightedCode = highlightCodeSyntax(rawCode)
                    )
                )
                continue
            }

            // 2. Display LaTeX Block ($$...$$ or \[...\])
            if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
                val closeToken = if (trimmed.startsWith("$$")) "$$" else "\\]"
                val openToken = if (trimmed.startsWith("$$")) "$$" else "\\["
                if (trimmed.length > openToken.length + closeToken.length && trimmed.endsWith(closeToken)) {
                    val inner = trimmed.removePrefix(openToken).removeSuffix(closeToken).trim()
                    if (inner.isNotEmpty()) blocks.add(ParsedMessageBlock.DisplayFormula(inner))
                    i++
                    continue
                } else {
                    val formulaBuilder = StringBuilder(trimmed.removePrefix(openToken))
                    i++
                    while (i < lines.size) {
                        val cur = lines[i]
                        if (cur.trim().endsWith(closeToken)) {
                            formulaBuilder.append("\n").append(cur.trim().removeSuffix(closeToken))
                            i++
                            break
                        } else {
                            formulaBuilder.append("\n").append(cur)
                            i++
                        }
                    }
                    val inner = formulaBuilder.toString().trim()
                    if (inner.isNotEmpty()) blocks.add(ParsedMessageBlock.DisplayFormula(inner))
                    continue
                }
            }

            // 3. Markdown Table
            if (trimmed.startsWith("|") && trimmed.endsWith("|") && trimmed.count { it == '|' } >= 3) {
                val tableRows = mutableListOf<List<AnnotatedString>>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    val rowStr = lines[i].trim().removePrefix("|").removeSuffix("|")
                    val cells = rowStr.split("|").map { it.trim() }
                    val isSeparator = cells.all { cell -> cell.all { ch -> ch == '-' || ch == ':' || ch == ' ' } }
                    if (!isSeparator) {
                        tableRows.add(cells.map { parseInlineMarkdown(it) })
                    }
                    i++
                }
                if (tableRows.isNotEmpty()) {
                    blocks.add(ParsedMessageBlock.MarkdownTable(tableRows))
                }
                continue
            }

            // 4. Headings (# .. ######)
            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val text = headingMatch.groupValues[2].trim()
                blocks.add(ParsedMessageBlock.Heading(level, parseInlineMarkdown(text)))
                i++
                continue
            }

            // 5. Bullet or Numbered List Item (splitting out any embedded $$...$$ or \[...\] display math!)
            val leadingSpaces = line.takeWhile { it == ' ' || it == '\t' }.length
            val bulletMatch = LIST_ITEM_REGEX.matchEntire(trimmed)
            if (bulletMatch != null) {
                val rawMarker = bulletMatch.groupValues[1]
                val bullet = if (rawMarker == "-" || rawMarker == "*" || rawMarker == "+") "•" else rawMarker
                val itemText = bulletMatch.groupValues[2]
                val mathMatches = EMBEDDED_DISPLAY_MATH_REGEX.findAll(itemText).toList()
                if (mathMatches.isEmpty()) {
                    blocks.add(
                        ParsedMessageBlock.BulletItem(
                            indentLevel = (leadingSpaces / 2).coerceIn(0, 3),
                            bullet = bullet,
                            styled = parseInlineMarkdown(itemText)
                        )
                    )
                } else {
                    var cursor = 0
                    var emittedBullet = false
                    for (m in mathMatches) {
                        if (m.range.first > cursor) {
                            val before = itemText.substring(cursor, m.range.first).trim()
                            if (before.isNotEmpty()) {
                                if (!emittedBullet) {
                                    blocks.add(
                                        ParsedMessageBlock.BulletItem(
                                            indentLevel = (leadingSpaces / 2).coerceIn(0, 3),
                                            bullet = bullet,
                                            styled = parseInlineMarkdown(before)
                                        )
                                    )
                                    emittedBullet = true
                                } else {
                                    blocks.add(ParsedMessageBlock.Paragraph(parseInlineMarkdown(before)))
                                }
                            }
                        }
                        val latex = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
                        if (latex.isNotEmpty()) blocks.add(ParsedMessageBlock.DisplayFormula(latex))
                        cursor = m.range.last + 1
                    }
                    if (cursor < itemText.length) {
                        val tail = itemText.substring(cursor).trim()
                        if (tail.isNotEmpty()) {
                            blocks.add(ParsedMessageBlock.Paragraph(parseInlineMarkdown(tail)))
                        }
                    }
                }
                i++
                continue
            }

            // 6. Regular Paragraph
            val paraBuilder = StringBuilder(trimmed)
            i++
            while (i < lines.size) {
                val nextTrimmed = lines[i].trim()
                if (nextTrimmed.isEmpty() ||
                    HR_REGEX.matches(nextTrimmed) ||
                    nextTrimmed.startsWith("```") ||
                    nextTrimmed.startsWith("$$") ||
                    nextTrimmed.startsWith("\\[") ||
                    HEADING_REGEX.matches(nextTrimmed) ||
                    nextTrimmed.startsWith("|") ||
                    LIST_ITEM_REGEX.matches(nextTrimmed)
                ) {
                    break
                }
                paraBuilder.append(" ").append(nextTrimmed)
                i++
            }

            val fullPara = paraBuilder.toString()
            var cursor = 0
            for (match in EMBEDDED_DISPLAY_MATH_REGEX.findAll(fullPara)) {
                if (match.range.first > cursor) {
                    val before = fullPara.substring(cursor, match.range.first).trim()
                    if (before.isNotEmpty()) {
                        blocks.add(ParsedMessageBlock.Paragraph(parseInlineMarkdown(before)))
                    }
                }
                val latex = (match.groupValues[1].ifEmpty { match.groupValues[2] }).trim()
                if (latex.isNotEmpty()) {
                    blocks.add(ParsedMessageBlock.DisplayFormula(latex))
                }
                cursor = match.range.last + 1
            }
            if (cursor < fullPara.length) {
                val tail = fullPara.substring(cursor).trim()
                if (tail.isNotEmpty()) {
                    blocks.add(ParsedMessageBlock.Paragraph(parseInlineMarkdown(tail)))
                }
            }
        }
        return blocks
    }

    private fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            when {
                // Inline code `...`
                text[idx] == '`' -> {
                    val end = text.indexOf('`', idx + 1)
                    if (end > idx) {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF93C5FD),
                                background = Color(0xFF1A1D26),
                                fontSize = 13.5.sp
                            )
                        ) {
                            append(" ")
                            append(text.substring(idx + 1, end))
                            append(" ")
                        }
                        idx = end + 1
                    } else {
                        append('`')
                        idx++
                    }
                }

                // Inline LaTeX \( ... \)
                text.startsWith("\\(", idx) -> {
                    val end = text.indexOf("\\)", idx + 2)
                    if (end > idx + 2) {
                        val rawMath = text.substring(idx + 2, end).trim()
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                color = Color(0xFFE0F2FE)
                            )
                        ) {
                            append(formatReadableInlineLatex(rawMath))
                        }
                        idx = end + 2
                    } else {
                        append("\\(")
                        idx += 2
                    }
                }

                // Inline LaTeX $...$ (supports $1$, $L$, padded $ x + 1 $, while avoiding currency spans like "$10 and $20")
                text[idx] == '$' && (idx + 1 < text.length && text[idx + 1] != '$') -> {
                    val end = findClosingInlineDollar(text, idx + 1)
                    if (end > idx + 1) {
                        val rawMath = text.substring(idx + 1, end).trim()
                        if (rawMath.isNotEmpty() && !looksLikeCurrencySpan(rawMath)) {
                            withStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic,
                                    color = Color(0xFFE0F2FE)
                                )
                            ) {
                                append(formatReadableInlineLatex(rawMath))
                            }
                            idx = end + 1
                        } else {
                            append('$')
                            idx++
                        }
                    } else {
                        append('$')
                        idx++
                    }
                }

                // Bold + Italic ***...***
                text.startsWith("***", idx) -> {
                    val end = text.indexOf("***", idx + 3)
                    if (end > idx) {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.SemiBold,
                                fontStyle = FontStyle.Italic,
                                color = Color.White
                            )
                        ) {
                            append(parseInlineMarkdown(text.substring(idx + 3, end)))
                        }
                        idx = end + 3
                    } else {
                        append("***")
                        idx += 3
                    }
                }

                // Bold **...**
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx) {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color.White)) {
                            append(parseInlineMarkdown(text.substring(idx + 2, end)))
                        }
                        idx = end + 2
                    } else {
                        append("**")
                        idx += 2
                    }
                }

                // Italic *...*
                text[idx] == '*' && (idx + 1 < text.length && text[idx + 1] != ' ' && text[idx + 1] != '*') -> {
                    val end = text.indexOf('*', idx + 1)
                    if (end > idx) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color(0xFFE5E7EB))) {
                            append(parseInlineMarkdown(text.substring(idx + 1, end)))
                        }
                        idx = end + 1
                    } else {
                        append('*')
                        idx++
                    }
                }

                else -> {
                    append(text[idx])
                    idx++
                }
            }
        }
    }

    private fun looksLikeCurrencySpan(rawInsideDollars: String): Boolean {
        // Pure numbers like "$1$" or "$0$" are valid LaTeX math, NOT currency spans.
        // Only treat as currency if it starts with a digit followed by prose words (e.g. "50 and ") without LaTeX/math ops.
        if (rawInsideDollars.isEmpty() || !rawInsideDollars[0].isDigit()) return false
        if (rawInsideDollars.contains('\\') || rawInsideDollars.any { it in "=<>^_{}()" }) return false
        return CURRENCY_PROSE_SPAN_REGEX.containsMatchIn(rawInsideDollars)
    }

    private fun findClosingInlineDollar(text: String, startIdx: Int): Int {
        var i = startIdx
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                i += 2
                continue
            }
            if (ch == '\n') return -1
            if (ch == '$' && (i + 1 >= text.length || text[i + 1] != '$')) {
                return i
            }
            i++
        }
        return -1
    }

    /**
     * Recursive inline LaTeX-to-Unicode-Math formatter that handles \frac, \sqrt, \hat/\vec/\bar,
     * \ket/\bra, \mathbb/\mathcal, \text/\mathrm/\mathbf, arbitrary ^{...}/_{...} scripts,
     * and 100+ Greek/math symbols so raw LaTeX backslashes NEVER appear in chat.
     */
    fun formatReadableInlineLatex(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("$$").removeSuffix("$$")
            .removePrefix("\\[").removeSuffix("\\]")
            .removePrefix("\\(").removeSuffix("\\)")
            .removePrefix("$").removeSuffix("$")
            .trim()
        return InlineLatexConverter(cleaned).convert()
    }

    private class InlineLatexConverter(private val src: String) {
        private var pos = 0

        fun convert(stopAtBrace: Boolean = false): String {
            val out = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos]
                if (stopAtBrace && ch == '}') {
                    pos++
                    break
                }
                when (ch) {
                    '\\' -> out.append(parseCommand())
                    '^' -> {
                        pos++
                        val content = readGroupConverted()
                        out.append(toSuperscript(content))
                    }
                    '_' -> {
                        pos++
                        val content = readGroupConverted()
                        out.append(toSubscript(content))
                    }
                    '{' -> {
                        pos++
                        out.append(convert(stopAtBrace = true))
                    }
                    '}' -> pos++
                    '~' -> {
                        pos++
                        out.append(' ')
                    }
                    else -> {
                        out.append(ch)
                        pos++
                    }
                }
            }
            return out.toString().replace(Regex("\\s{2,}"), " ")
        }

        private fun readGroupConverted(): String {
            while (pos < src.length && src[pos] == ' ') pos++
            if (pos >= src.length) return ""
            return if (src[pos] == '{') {
                pos++
                convert(stopAtBrace = true)
            } else if (src[pos] == '\\') {
                parseCommand()
            } else {
                val c = src[pos].toString()
                pos++
                c
            }
        }

        private fun readRawGroup(): String {
            while (pos < src.length && src[pos] == ' ') pos++
            if (pos >= src.length) return ""
            if (src[pos] != '{') {
                val c = src[pos].toString()
                pos++
                return c
            }
            pos++
            val start = pos
            var depth = 1
            while (pos < src.length && depth > 0) {
                if (src[pos] == '{') depth++
                else if (src[pos] == '}') depth--
                if (depth > 0) pos++
            }
            val res = src.substring(start, pos)
            if (pos < src.length && src[pos] == '}') pos++
            return res
        }

        private fun parseCommand(): String {
            pos++ // skip '\'
            if (pos >= src.length) return ""
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    ',', ';', ':', ' ' -> " "
                    '!' -> ""
                    '\\' -> " "
                    '|' -> "‖"
                    '{', '}', '%', '_', '&', '#', '$' -> first.toString()
                    else -> first.toString()
                }
            }
            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val cmd = src.substring(start, pos)

            return when (cmd) {
                "frac", "dfrac", "tfrac" -> {
                    val num = readGroupConverted().trim()
                    val den = readGroupConverted().trim()
                    val fmtNum = if (num.length > 2 && num.any { it == '+' || it == '-' || it == ' ' }) "($num)" else num
                    val fmtDen = if (den.length > 2 && den.any { it == '+' || it == '-' || it == ' ' }) "($den)" else den
                    "$fmtNum/$fmtDen"
                }
                "sqrt" -> {
                    while (pos < src.length && src[pos] == ' ') pos++
                    var deg = ""
                    if (pos < src.length && src[pos] == '[') {
                        pos++
                        val endB = src.indexOf(']', pos)
                        if (endB >= pos) {
                            deg = toSuperscript(src.substring(pos, endB))
                            pos = endB + 1
                        }
                    }
                    val rad = readGroupConverted().trim()
                    if (rad.length <= 2) "${deg}√$rad" else "${deg}√($rad)"
                }
                "hat", "widehat" -> "${readGroupConverted()}\u0302"
                "bar", "overline" -> "${readGroupConverted()}\u0304"
                "vec", "overrightarrow" -> "${readGroupConverted()}\u20D7"
                "dot" -> "${readGroupConverted()}\u0307"
                "ddot" -> "${readGroupConverted()}\u0308"
                "tilde", "widetilde" -> "${readGroupConverted()}\u0303"
                "ket" -> "|${readGroupConverted()}⟩"
                "bra" -> "⟨${readGroupConverted()}|"
                "braket" -> {
                    val a = readGroupConverted()
                    val b = readGroupConverted()
                    "⟨$a|$b⟩"
                }
                "mathbb" -> readRawGroup().map { INLINE_BB[it] ?: it.toString() }.joinToString("")
                "mathcal" -> readRawGroup().map { INLINE_CAL[it] ?: it.toString() }.joinToString("")
                "text", "mathrm", "mathbf", "boldsymbol", "textbf", "textit", "mathit", "operatorname", "textrm" -> {
                    readRawGroup()
                }
                "left", "right", "displaystyle", "textstyle", "scriptstyle",
                "limits", "nolimits", "nonumber", "notag", "big", "Big", "bigg", "Bigg",
                "bigl", "bigr", "Bigl", "Bigr" -> ""
                "quad", "qquad" -> " "
                "begin", "end" -> {
                    readRawGroup()
                    ""
                }
                else -> INLINE_SYMBOLS[cmd] ?: cmd
            }
        }

        private fun toSuperscript(s: String): String {
            if (s.isEmpty()) return ""
            val mapped = s.map { SUP_MAP[it] }
            return if (mapped.all { it != null }) mapped.joinToString("") else "^($s)"
        }

        private fun toSubscript(s: String): String {
            if (s.isEmpty()) return ""
            val mapped = s.map { SUB_MAP[it] }
            return if (mapped.all { it != null }) mapped.joinToString("") else "_$s"
        }
    }

    private val SUP_MAP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾', '/' to 'ᐟ',
        'a' to 'ᵃ', 'b' to 'ᵇ', 'c' to 'ᶜ', 'd' to 'ᵈ', 'e' to 'ᵉ', 'f' to 'ᶠ',
        'g' to 'ᵍ', 'h' to 'ʰ', 'i' to 'ⁱ', 'j' to 'ʲ', 'k' to 'ᵏ', 'l' to 'ˡ',
        'm' to 'ᵐ', 'n' to 'ⁿ', 'o' to 'ᵒ', 'p' to 'ᵖ', 'r' to 'ʳ', 's' to 'ˢ',
        't' to 'ᵗ', 'u' to 'ᵘ', 'v' to 'ᵛ', 'w' to 'ʷ', 'x' to 'ˣ', 'y' to 'ʸ', 'z' to 'ᶻ',
        'A' to 'ᴬ', 'B' to 'ᴮ', 'D' to 'ᴰ', 'E' to 'ᴱ', 'G' to 'ᴳ', 'H' to 'ᴴ',
        'I' to 'ᴵ', 'J' to 'ᴶ', 'K' to 'ᴷ', 'L' to 'ᴸ', 'M' to 'ᴹ', 'N' to 'ᴺ',
        'O' to 'ᴼ', 'P' to 'ᴾ', 'R' to 'ᴿ', 'T' to 'ᵀ', 'U' to 'ᵁ', 'V' to 'ⱽ', 'W' to 'ᵂ',
        '*' to '∗'
    )

    private val SUB_MAP = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
        'a' to 'ₐ', 'e' to 'ₑ', 'o' to 'ₒ', 'x' to 'ₓ', 'h' to 'ₕ',
        'i' to 'ᵢ', 'j' to 'ⱼ', 'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ',
        'n' to 'ₙ', 'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ',
        'u' to 'ᵤ', 'v' to 'ᵥ'
    )

    private val INLINE_BB = mapOf(
        'R' to "ℝ", 'C' to "ℂ", 'Z' to "ℤ", 'N' to "ℕ", 'Q' to "ℚ", 'E' to "𝔼", 'P' to "ℙ"
    )

    private val INLINE_CAL = mapOf(
        'H' to "ℋ", 'L' to "ℒ", 'O' to "𝒪", 'F' to "ℱ", 'N' to "𝒩", 'D' to "𝒟"
    )

    private val INLINE_SYMBOLS = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "rho" to "ρ", "sigma" to "σ", "tau" to "τ",
        "upsilon" to "υ", "phi" to "φ", "varphi" to "φ", "chi" to "χ",
        "psi" to "ψ", "omega" to "ω",
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Phi" to "Φ",
        "Psi" to "Ψ", "Omega" to "Ω",
        "hbar" to "ℏ", "partial" to "∂", "nabla" to "∇", "infty" to "∞",
        "cdot" to "·", "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓",
        "ge" to "≥", "geq" to "≥", "le" to "≤", "leq" to "≤",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "∼", "simeq" to "≃", "propto" to "∝",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←",
        "leftrightarrow" to "↔", "Rightarrow" to "⇒", "implies" to "⇒",
        "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "iff" to "⇔", "mapsto" to "↦",
        "in" to "∈", "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆",
        "supset" to "⊃", "supseteq" to "⊇", "cup" to "∪", "cap" to "∩",
        "forall" to "∀", "exists" to "∃", "emptyset" to "∅", "neg" to "¬",
        "lnot" to "¬", "wedge" to "∧", "land" to "∧", "vee" to "∨", "lor" to "∨",
        "oplus" to "⊕", "otimes" to "⊗", "dagger" to "†", "perp" to "⊥",
        "parallel" to "∥", "mid" to "∣", "nmid" to "∤", "divides" to "∣",
        "square" to "□", "blacksquare" to "∎", "qed" to "∎", "Box" to "□",
        "angle" to "∠", "degree" to "°", "circ" to "∘",
        "star" to "⋆", "ast" to "∗", "ell" to "ℓ", "triangle" to "△",
        "langle" to "⟨", "rangle" to "⟩", "sum" to "∑", "prod" to "∏",
        "int" to "∫", "oint" to "∮", "dots" to "…", "cdots" to "⋯", "ldots" to "…",
        "therefore" to "∴", "because" to "∵",
        "sin" to "sin", "cos" to "cos", "tan" to "tan", "ln" to "ln",
        "log" to "log", "exp" to "exp", "max" to "max", "min" to "min",
        "lim" to "lim", "det" to "det", "sup" to "sup", "inf" to "inf",
        "gcd" to "gcd", "lcm" to "lcm", "mod" to "mod", "bmod" to "mod",
        "pmod" to "mod", "ker" to "ker", "dim" to "dim", "deg" to "deg", "arg" to "arg"
    )

    private fun highlightCodeSyntax(code: String): AnnotatedString = buildAnnotatedString {
        val defaultColor = Color(0xFFE5E7EB)
        append(code)
        addStyle(SpanStyle(color = defaultColor, fontFamily = FontFamily.Monospace), 0, code.length)

        NUMBER_TOKEN_REGEX.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = BalloonColors.SyntaxNumber), m.range.first, m.range.last + 1)
        }
        TYPE_TOKEN_REGEX.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = BalloonColors.SyntaxType), m.range.first, m.range.last + 1)
        }
        KEYWORD_TOKEN_REGEX.findAll(code).forEach { m ->
            addStyle(
                SpanStyle(color = BalloonColors.SyntaxKeyword, fontWeight = FontWeight.Medium),
                m.range.first,
                m.range.last + 1
            )
        }
        STRING_TOKEN_REGEX.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = BalloonColors.SyntaxString), m.range.first, m.range.last + 1)
        }
        COMMENT_TOKEN_REGEX.findAll(code).forEach { m ->
            addStyle(SpanStyle(color = BalloonColors.SyntaxComment, fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
    }

    private val HR_REGEX = Regex("^(-{3,}|\\*{3,}|_{3,})$")
    private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
    private val LIST_ITEM_REGEX = Regex("^([-*+]|\\d+\\.)\\s+(.+)$")
    private val EMBEDDED_DISPLAY_MATH_REGEX = Regex("\\$\\$([\\s\\S]+?)\\$\\$|\\\\\\[([\\s\\S]+?)\\\\\\]")
    private val CURRENCY_PROSE_SPAN_REGEX = Regex("^\\d[\\d,.]*\\s+\\p{L}{2,}")

    private val KEYWORD_TOKEN_REGEX = Regex(
        "\\b(CREATE|TABLE|PRIMARY|KEY|AUTOINCREMENT|NOT|NULL|DEFAULT|FOREIGN|REFERENCES|ON|DELETE|CASCADE|SELECT|FROM|WHERE|JOIN|LEFT|GROUP|BY|ORDER|ASC|DESC|LIMIT|INSERT|INTO|VALUES|UPDATE|SET|INDEX|IF|EXISTS|" +
            "fun|val|var|suspend|class|object|interface|data|sealed|enum|when|if|else|for|while|return|private|internal|override|import|package|try|catch|finally|launch|async|withContext|collect|def|self|const|let|export|function|await)\\b"
    )
    private val TYPE_TOKEN_REGEX = Regex(
        "\\b(INTEGER|TEXT|REAL|BLOB|DATETIME|BOOLEAN|CURRENT_TIMESTAMP|" +
            "String|Int|Long|Float|Double|Boolean|Unit|List|Map|Set|Flow|StateFlow|MutableStateFlow|Modifier|Composable|Dispatchers|StringBuilder)\\b"
    )
    private val NUMBER_TOKEN_REGEX = Regex("\\b\\d+(\\.\\d+)?L?\\b")
    private val STRING_TOKEN_REGEX = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
    private val COMMENT_TOKEN_REGEX = Regex("(//|--).*$", RegexOption.MULTILINE)
}

/**
 * 120fps Gemini-Style Progressive Fade-In Streaming Renderer:
 * - NO SelectionContainer overhead during active streaming (zero SelectionRegistrar layout lag!).
 * - Smooth animated Gemini sparkle + shimmer while Gemini Helium is thinking.
 * - Frame-paced character/word reveal (`withFrameNanos`) so large bursts glide in smoothly
 *   instead of snapping in abruptly, with a multi-stop soft alpha-fade gradient along the
 *   leading edge and per-paragraph fade-in entrance — matching the official Gemini app's
 *   fading text loading animation!
 */
@Composable
fun StreamingAiMessageBody(
    streamingMarkdown: String
) {
    val latestTarget by rememberUpdatedState(streamingMarkdown)
    var revealedFloat by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                val dtSec = if (lastFrameNs == 0L) 0.016f else ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                lastFrameNs = nowNs
                val targetLen = latestTarget.length.toFloat()
                if (revealedFloat < targetLen) {
                    val remaining = targetLen - revealedFloat
                    // Smooth adaptive velocity: glides gently on short streams, accelerates smoothly on large bursts
                    val charsPerSec = max(95f, remaining * 8.5f)
                    revealedFloat = (revealedFloat + charsPerSec * dtSec).coerceAtMost(targetLen)
                } else if (targetLen < revealedFloat) {
                    revealedFloat = targetLen
                }
            }
        }
    }

    val revealedChars = revealedFloat.toInt().coerceIn(0, streamingMarkdown.length)

    if (streamingMarkdown.isEmpty() || revealedChars == 0) {
        GeminiThinkingIndicator()
        return
    }

    val visibleSlice = streamingMarkdown.substring(0, revealedChars)
    // Split into immutable settled blocks (separated by blank line) + active live tail
    val lastBreak = findSafeParagraphSplit(visibleSlice)
    val settledPart = if (lastBreak > 0) visibleSlice.substring(0, lastBreak) else ""
    val liveTail = if (lastBreak > 0) visibleSlice.substring(lastBreak).trimStart('\n') else visibleSlice

    var settledBlocks by remember { mutableStateOf<List<ParsedMessageBlock>>(emptyList()) }
    LaunchedEffect(settledPart) {
        settledBlocks = if (settledPart.isBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                MessageMarkdownParser.parse(settledPart)
            }
        }
    }

    val realClipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Already-completed paragraphs never re-parse or re-measure while the tail streams!
        settledBlocks.forEachIndexed { idx, block ->
            key("settled_stream_block_$idx") {
                FadeInBlockEntrance {
                    RenderSingleMessageBlock(
                        block = block,
                        onCopyCode = { code -> realClipboard.setText(AnnotatedString(code)) },
                        onTapFormula = null
                    )
                }
            }
        }

        // Active trailing block with Gemini soft trailing-edge alpha fade!
        if (liveTail.isNotBlank()) {
            val isStillAdvancing = revealedChars < streamingMarkdown.length || true
            FadingTailParagraph(
                tailText = liveTail,
                applyTrailingFade = isStillAdvancing
            )
        }
    }
}

private fun findSafeParagraphSplit(text: String): Int {
    // Only split outside unclosed ``` code fences
    val idx = text.lastIndexOf("\n\n")
    if (idx <= 0) return -1
    val before = text.substring(0, idx)
    val fenceCount = Regex("```").findAll(before).count()
    return if (fenceCount % 2 == 0) idx else -1
}

@Composable
private fun FadeInBlockEntrance(content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0.35f) }
    val offsetY = remember { Animatable(6f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(240, easing = LinearOutSlowInEasing)) }
        launch { offsetY.animateTo(0f, tween(240, easing = FastOutSlowInEasing)) }
    }
    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}

/**
 * Renders the actively-growing paragraph with a smooth multi-stop alpha gradient across the
 * newly-revealed trailing ~64 characters so words fade in like liquid light on OLED black!
 */
@Composable
private fun FadingTailParagraph(
    tailText: String,
    applyTrailingFade: Boolean
) {
    val styled = remember(tailText, applyTrailingFade) {
        val base = MessageMarkdownParser.parseInline(
            tailText
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
        )
        if (!applyTrailingFade || base.length < 6) {
            base
        } else {
            val fadeSpanLen = 64.coerceAtMost(base.length)
            val fadeStart = (base.length - fadeSpanLen).coerceAtLeast(0)
            buildAnnotatedString {
                append(base)
                val bands = 6
                val step = (fadeSpanLen / bands).coerceAtLeast(1)
                for (b in 0 until bands) {
                    val s = (fadeStart + b * step).coerceAtMost(base.length)
                    val e = if (b == bands - 1) base.length else (fadeStart + (b + 1) * step).coerceAtMost(base.length)
                    if (s < e) {
                        val bandAlpha = (1f - ((b + 1).toFloat() / (bands + 0.8f)) * 0.82f).coerceIn(0.16f, 0.95f)
                        addStyle(SpanStyle(color = Color(0xFFE5E7EB).copy(alpha = bandAlpha)), s, e)
                    }
                }
            }
        }
    }

    Text(
        text = styled,
        color = Color(0xFFECEEF2),
        fontSize = 16.5.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp
    )
}

@Composable
private fun GeminiThinkingIndicator() {
    val infinite = rememberInfiniteTransition(label = "gemini_thinking")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_spin"
    )
    val pulseScale by infinite.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sparkle_pulse"
    )
    val textAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinking_alpha"
    )

    Row(
        modifier = Modifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                }
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.46f
            val inner = r * 0.26f
            rotate(degrees = spinDeg * 0.25f, pivot = c) {
                val star = Path().apply {
                    moveTo(c.x, c.y - r)
                    quadraticTo(c.x + inner * 0.4f, c.y - inner * 0.4f, c.x + r, c.y)
                    quadraticTo(c.x + inner * 0.4f, c.y + inner * 0.4f, c.x, c.y + r)
                    quadraticTo(c.x - inner * 0.4f, c.y + inner * 0.4f, c.x - r, c.y)
                    quadraticTo(c.x - inner * 0.4f, c.y - inner * 0.4f, c.x, c.y - r)
                    close()
                }
                drawPath(
                    path = star,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF60A5FA), Color(0xFFA78BFA), Color(0xFF38BDF8))
                    )
                )
            }
        }

        Text(
            text = "Thinking...",
            color = BalloonColors.TextSecondary.copy(alpha = textAlpha),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Completed AI Message Renderer with:
 * - Animated floating `Save to folder | Copy` pill on text selection (spring scale + fade).
 * - Immediate dismissal whenever `dismissSignal` increments (e.g. tapping outside, tapping another
 *   message, or scrolling) or when another message becomes the active selection owner!
 */
@Composable
fun SelectableAiMessageBody(
    messageId: Long,
    markdown: String,
    activeSelectionOwnerId: Long?,
    dismissSignal: Int,
    suppressSelectionToolbar: Boolean = false,
    temporaryHighlightText: String? = null,
    onClaimSelectionOwner: (Long?) -> Unit,
    onGoogleExcerpt: (selectedText: String, anchorRectInRoot: Rect) -> Unit = { _, _ -> },
    onReplyToExcerpt: (selectedText: String) -> Unit,
    onSaveExcerptToFolder: (selectedText: String, explicitType: String?) -> Unit
) {
    val realClipboard = LocalClipboardManager.current
    val density = LocalDensity.current

    // Soft text-selection-style highlight when jumping from a saved folder card, fading out cleanly!
    val highlightAlpha = remember(messageId) { Animatable(0f) }
    var activeHighlightNeedle by remember(messageId) { mutableStateOf<String?>(null) }

    LaunchedEffect(temporaryHighlightText) {
        val needle = temporaryHighlightText?.trim()?.takeIf { it.isNotEmpty() }
        if (needle != null) {
            activeHighlightNeedle = needle
            highlightAlpha.snapTo(0.34f)
            delay(1750L)
            highlightAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
            activeHighlightNeedle = null
        }
    }

    var parsedBlocks by remember(markdown) {
        mutableStateOf<List<ParsedMessageBlock>?>(null)
    }

    LaunchedEffect(markdown) {
        parsedBlocks = withContext(Dispatchers.Default) {
            MessageMarkdownParser.parse(markdown)
        }
    }

    var interceptNextCopyForVault by remember { mutableStateOf(false) }
    var capturedSelectionText by remember { mutableStateOf<String?>(null) }

    val proxyClipboard = remember(realClipboard) {
        object : ClipboardManager {
            override fun setText(annotatedString: AnnotatedString) {
                if (interceptNextCopyForVault) {
                    capturedSelectionText = annotatedString.text
                    interceptNextCopyForVault = false
                } else {
                    realClipboard.setText(annotatedString)
                }
            }

            override fun getText(): AnnotatedString? = realClipboard.getText()
            override fun hasText(): Boolean = realClipboard.hasText()
        }
    }

    var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
    var selectionMenuRect by remember { mutableStateOf<Rect?>(null) }
    var lastValidRect by remember { mutableStateOf(Rect.Zero) }
    var pendingCopyCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Dismiss immediately if user tapped elsewhere, scrolled, or selected text in another message!
    LaunchedEffect(dismissSignal) {
        if (dismissSignal > 0) {
            selectionMenuRect = null
            pendingCopyCallback = null
        }
    }
    LaunchedEffect(activeSelectionOwnerId) {
        if (activeSelectionOwnerId != null && activeSelectionOwnerId != messageId) {
            selectionMenuRect = null
            pendingCopyCallback = null
        }
    }

    val customTextToolbar = remember(messageId) {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = if (selectionMenuRect != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?
            ) {
                if (onCopyRequested != null) {
                    lastValidRect = rect
                    selectionMenuRect = rect
                    pendingCopyCallback = onCopyRequested
                    onClaimSelectionOwner(messageId)
                }
            }

            override fun hide() {
                selectionMenuRect = null
                pendingCopyCallback = null
            }
        }
    }

    // Reset key forces SelectionContainer to clear stale highlight handles cleanly when dismissed externally
    var selectionResetNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(dismissSignal) {
        if (dismissSignal > 0 && selectionMenuRect != null) {
            selectionResetNonce++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                containerRootOffset = coords.positionInRoot()
            }
    ) {
        CompositionLocalProvider(
            LocalClipboardManager provides proxyClipboard,
            LocalTextToolbar provides customTextToolbar
        ) {
            key(selectionResetNonce) {
                SelectionContainer {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val blocks = parsedBlocks
                        if (blocks == null) {
                            Text(
                                text = markdown,
                                color = Color(0xFFECEEF2),
                                fontSize = 16.5.sp,
                                lineHeight = 26.sp,
                                letterSpacing = 0.1.sp
                            )
                        } else {
                            blocks.forEach { block ->
                                RenderSingleMessageBlock(
                                    block = block,
                                    onCopyCode = { raw -> realClipboard.setText(AnnotatedString(raw)) },
                                    onTapFormula = { latex -> onSaveExcerptToFolder(latex, "formula") },
                                    highlightNeedle = activeHighlightNeedle,
                                    highlightAlpha = highlightAlpha.value
                                )
                            }
                        }
                    }
                }
            }
        }

        // Animated Neutral-Dark Floating Selection Bar ("Google" | "Reply" | "Save" | "Copy")
        // Suppressed whenever the floating Google Mini-Window or Clip & Edit modal is active so they never conflict!
        val isToolbarVisible = !suppressSelectionToolbar &&
            selectionMenuRect != null &&
            pendingCopyCallback != null &&
            (activeSelectionOwnerId == null || activeSelectionOwnerId == messageId)

        val anchorRect = selectionMenuRect ?: lastValidRect
        if (isToolbarVisible && anchorRect != Rect.Zero) {
            val localX = (anchorRect.center.x - containerRootOffset.x - with(density) { 156.dp.toPx() })
                .toInt()
                .coerceAtLeast(0)
            val localY = (anchorRect.top - containerRootOffset.y - with(density) { 54.dp.toPx() })
                .toInt()

            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(localX, localY),
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = false
                ),
                onDismissRequest = {
                    selectionMenuRect = null
                    pendingCopyCallback = null
                }
            ) {
                var enterTrigger by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { enterTrigger = true }

                val menuShape = RoundedCornerShape(18.dp)

                AnimatedVisibility(
                    visible = enterTrigger,
                    enter = scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeIn(tween(130)),
                    exit = scaleOut(
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                        animationSpec = tween(90)
                    ) + fadeOut(tween(90))
                ) {
                    Row(
                        modifier = Modifier
                            .graphicsLayer()
                            .clip(menuShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xEA1E2028), Color(0xF5121318))
                                )
                            )
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.24f),
                                        Color.White.copy(alpha = 0.07f),
                                        Color.White.copy(alpha = 0.14f)
                                    )
                                ),
                                shape = menuShape
                            )
                            .padding(horizontal = 5.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Google Quick Mini-Window
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val copyFn = pendingCopyCallback
                                    val rectSnapshot = anchorRect
                                    interceptNextCopyForVault = true
                                    capturedSelectionText = null
                                    copyFn?.invoke()
                                    interceptNextCopyForVault = false
                                    val snippet = capturedSelectionText?.trim().orEmpty()
                                    selectionMenuRect = null
                                    pendingCopyCallback = null
                                    if (snippet.isNotEmpty()) {
                                        onGoogleExcerpt(snippet, rectSnapshot)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Google selected text",
                                tint = Color(0xFF60A5FA),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Google",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color(0xFF2C2E36))
                        )

                        // 2. Reply on selected text
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val copyFn = pendingCopyCallback
                                    interceptNextCopyForVault = true
                                    capturedSelectionText = null
                                    copyFn?.invoke()
                                    interceptNextCopyForVault = false
                                    val snippet = capturedSelectionText?.trim().orEmpty()
                                    selectionMenuRect = null
                                    pendingCopyCallback = null
                                    selectionResetNonce++
                                    if (snippet.isNotEmpty()) {
                                        onReplyToExcerpt(snippet)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Reply,
                                contentDescription = "Reply to selected text",
                                tint = Color(0xFFE5E7EB),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Reply",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color(0xFF2C2E36))
                        )

                        // 3. Save to folder
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val copyFn = pendingCopyCallback
                                    interceptNextCopyForVault = true
                                    capturedSelectionText = null
                                    copyFn?.invoke()
                                    interceptNextCopyForVault = false
                                    val snippet = capturedSelectionText?.trim().orEmpty()
                                    selectionMenuRect = null
                                    pendingCopyCallback = null
                                    selectionResetNonce++
                                    if (snippet.isNotEmpty()) {
                                        onSaveExcerptToFolder(snippet, null)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = "Save to folder",
                                tint = Color(0xFFE5E7EB),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Save",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color(0xFF2C2E36))
                        )

                        // 4. Copy
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    interceptNextCopyForVault = false
                                    pendingCopyCallback?.invoke()
                                    selectionMenuRect = null
                                    pendingCopyCallback = null
                                    selectionResetNonce++
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy",
                                tint = BalloonColors.TextSecondary,
                                modifier = Modifier.size(13.5.dp)
                            )
                            Text(
                                text = "Copy",
                                color = Color(0xFFD1D5DB),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderSingleMessageBlock(
    block: ParsedMessageBlock,
    onCopyCode: (String) -> Unit,
    onTapFormula: ((String) -> Unit)?,
    highlightNeedle: String? = null,
    highlightAlpha: Float = 0f
) {
    when (block) {
        is ParsedMessageBlock.Divider -> {
            HorizontalDivider(
                color = BalloonColors.DividerSubtle,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        is ParsedMessageBlock.Heading -> {
            val size = when (block.level) {
                1 -> 20.sp
                2 -> 18.sp
                3 -> 17.sp
                else -> 16.5.sp
            }
            Text(
                text = applyTemporaryQuoteHighlight(block.styled, highlightNeedle, highlightAlpha),
                color = BalloonColors.TextPrimary,
                fontSize = size,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 26.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        is ParsedMessageBlock.Paragraph -> {
            Text(
                text = applyTemporaryQuoteHighlight(block.styled, highlightNeedle, highlightAlpha),
                color = Color(0xFFECEEF2),
                fontSize = 16.5.sp,
                lineHeight = 26.sp,
                letterSpacing = 0.1.sp
            )
        }

        is ParsedMessageBlock.BulletItem -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (block.indentLevel * 14).dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = block.bullet,
                    color = BalloonColors.TextSecondary,
                    fontSize = 16.5.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = applyTemporaryQuoteHighlight(block.styled, highlightNeedle, highlightAlpha),
                    color = Color(0xFFECEEF2),
                    fontSize = 16.5.sp,
                    lineHeight = 26.sp,
                    letterSpacing = 0.1.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is ParsedMessageBlock.CodeBlock -> {
            NativeDarkCodeCard(
                codeBlock = block,
                onCopyCode = { onCopyCode(block.rawCode) }
            )
        }

        is ParsedMessageBlock.DisplayFormula -> {
            // Clean borderless centered LaTeX matching official Gemini app (tappable to save!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (onTapFormula != null) {
                            Modifier.clickable { onTapFormula(block.latex) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                LatexMathView(
                    latex = block.latex,
                    fontSize = 20.sp,
                    color = Color.White,
                    centerHorizontally = true
                )
            }
        }

        is ParsedMessageBlock.MarkdownTable -> {
            MarkdownTableView(block.rows)
        }
    }
}

@Composable
private fun NativeDarkCodeCard(
    codeBlock: ParsedMessageBlock.CodeBlock,
    onCopyCode: () -> Unit
) {
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(BalloonShapes.CodeCard)
            .background(BalloonColors.SurfaceCodeBlock)
            .border(1.dp, BalloonColors.BorderHairline, BalloonShapes.CodeCard)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 64.dp, top = 14.dp, bottom = 14.dp)
        ) {
            Text(
                text = codeBlock.highlightedCode,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF23252F))
                .border(1.dp, Color(0xFF323542), RoundedCornerShape(8.dp))
                .clickable {
                    onCopyCode()
                    copied = true
                    scope.launch {
                        delay(1600)
                        copied = false
                    }
                }
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (copied) "Copied" else "Copy",
                color = if (copied) BalloonColors.ValidatedGreen else Color(0xFFD1D5DB),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MarkdownTableView(rows: List<List<AnnotatedString>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BalloonColors.SurfaceDark)
            .border(1.dp, BalloonColors.BorderHairline, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier
                    .background(if (rowIdx == 0) Color(0xFF191B22) else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                row.forEach { cell ->
                    Text(
                        text = cell,
                        color = if (rowIdx == 0) Color.White else Color(0xFFD1D5DB),
                        fontWeight = if (rowIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.sp,
                        modifier = Modifier.width(120.dp)
                    )
                }
            }
            if (rowIdx < rows.lastIndex) {
                HorizontalDivider(color = BalloonColors.DividerSubtle, thickness = 1.dp)
            }
        }
    }
}

private fun applyTemporaryQuoteHighlight(
    styled: AnnotatedString,
    needle: String?,
    alpha: Float
): AnnotatedString {
    if (needle.isNullOrBlank() || alpha <= 0.01f) return styled
    val haystack = styled.text
    if (haystack.isEmpty()) return styled

    val cleanNeedle = needle
        .replace(Regex("[*_`#]+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (cleanNeedle.length < 2) return styled

    // Try exact match first, then first line, then leading 48-char phrase so multi-paragraph quotes still highlight!
    val candidates = buildList {
        add(cleanNeedle)
        val firstSentence = cleanNeedle.lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstSentence.length >= 4 && firstSentence != cleanNeedle) add(firstSentence)
        if (cleanNeedle.length > 48) add(cleanNeedle.take(48).trim())
    }

    var matchStart = -1
    var matchLen = 0
    for (candidate in candidates) {
        val idx = haystack.indexOf(candidate, ignoreCase = true)
        if (idx >= 0) {
            matchStart = idx
            matchLen = candidate.length
            break
        }
    }
    if (matchStart < 0 || matchLen <= 0) return styled

    val matchEnd = (matchStart + matchLen).coerceAtMost(haystack.length)
    return buildAnnotatedString {
        append(styled)
        addStyle(
            style = SpanStyle(
                background = Color(0xFF3B82F6).copy(alpha = alpha)
            ),
            start = matchStart,
            end = matchEnd
        )
    }
}
