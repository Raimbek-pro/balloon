package com.balloon.vault.ui.components

import java.util.LinkedHashMap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * 100% Native Jetpack Compose Mathematical Typesetting Engine.
 * - Parses LaTeX off the main thread (`Dispatchers.Default`) into an immutable `MathNode` AST
 *   cached inside a thread-safe `LruCache`.
 * - Measures and renders genuine 2D mathematical typography directly onto Compose `Canvas`
 *   (fractions with horizontal vinculum bars, nested superscripts & subscripts, hats/vectors/bars,
 *   radicals with dynamic overbars, scalable delimiters, Greek symbols, physics operators)
 *   with ZERO WebView overhead and instant 120fps scrolling inside `LazyVerticalGrid` and chat!
 */
sealed class MathNode {
    data class Row(val children: List<MathNode>) : MathNode()
    data class Symbol(
        val text: String,
        val italic: Boolean = false,
        val isOperator: Boolean = false,
        val isLargeOp: Boolean = false
    ) : MathNode()

    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode()
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode()
    data class Accent(val base: MathNode, val kind: AccentKind) : MathNode()
    data class Sqrt(val degree: MathNode?, val radicand: MathNode) : MathNode()
    data class Delimited(val left: String, val inner: MathNode, val right: String) : MathNode()
    data class Stack(val rows: List<MathNode>) : MathNode()
    data class Space(val em: Float) : MathNode()
}

enum class AccentKind { HAT, BAR, VEC, DOT, TILDE }

object LatexParser {
    private const val MAX_CACHE_ENTRIES = 256
    private val astCache = object : LinkedHashMap<String, MathNode>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MathNode>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    fun parseCached(rawLatex: String): MathNode {
        val cleaned = cleanDelimiters(rawLatex)
        synchronized(astCache) {
            astCache[cleaned]?.let { return it }
        }
        val parsed = ParserState(cleaned).parseExpression(stopChar = null)
        synchronized(astCache) {
            astCache[cleaned] = parsed
        }
        return parsed
    }

    fun cleanDelimiters(raw: String): String {
        return raw.trim()
            .removePrefix("$$").removeSuffix("$$")
            .removePrefix("\\[").removeSuffix("\\]")
            .removePrefix("\\(").removeSuffix("\\)")
            .removePrefix("$").removeSuffix("$")
            .trim()
    }

    private class ParserState(private val src: String) {
        private var pos = 0

        fun parseExpression(stopChar: Char?): MathNode {
            val rows = mutableListOf<MathNode>()
            var items = mutableListOf<MathNode>()
            while (pos < src.length) {
                skipWhitespace()
                if (pos >= src.length) break
                val ch = src[pos]
                if (stopChar != null && ch == stopChar) {
                    pos++
                    break
                }
                if (ch == '}') {
                    break
                }
                if (src.startsWith("\\right", pos) && isCommandBoundary(pos + 6)) {
                    break
                }
                if (src.startsWith("\\end", pos) && isCommandBoundary(pos + 4)) {
                    break
                }
                // Row break `\\` inside aligned/cases/matrix/multi-line equations
                if (ch == '\\' && pos + 1 < src.length && src[pos + 1] == '\\') {
                    pos += 2
                    // Skip optional [spacing]
                    skipWhitespace()
                    if (pos < src.length && src[pos] == '[') {
                        val closeBracket = src.indexOf(']', pos)
                        if (closeBracket > pos) pos = closeBracket + 1
                    }
                    rows.add(collapseRow(items))
                    items = mutableListOf()
                    continue
                }
                // Alignment tab `&` inside aligned/cases/matrix
                if (ch == '&') {
                    pos++
                    items.add(MathNode.Space(0.45f))
                    continue
                }

                val atom = parseScriptedAtom()
                if (atom != null) items.add(atom)
            }
            if (rows.isEmpty()) return collapseRow(items)
            if (items.isNotEmpty()) rows.add(collapseRow(items))
            return MathNode.Stack(rows)
        }

        private fun collapseRow(items: List<MathNode>): MathNode = when (items.size) {
            0 -> MathNode.Symbol("")
            1 -> items[0]
            else -> MathNode.Row(items)
        }

        private fun parseScriptedAtom(): MathNode? {
            val base = parsePrimaryAtom() ?: return null
            var subNode: MathNode? = null
            var supNode: MathNode? = null

            while (pos < src.length) {
                skipWhitespace()
                if (pos >= src.length) break
                when (src[pos]) {
                    '_' -> {
                        pos++
                        subNode = parseGroupOrSingleAtom()
                    }
                    '^' -> {
                        pos++
                        supNode = parseGroupOrSingleAtom()
                    }
                    '\'' -> {
                        pos++
                        val prime = MathNode.Symbol("′", italic = false)
                        supNode = if (supNode == null) prime else MathNode.Row(listOf(supNode, prime))
                    }
                    else -> break
                }
            }

            return if (subNode != null || supNode != null) {
                MathNode.Script(base, subNode, supNode)
            } else {
                base
            }
        }

        private fun parseGroupOrSingleAtom(): MathNode {
            skipWhitespace()
            if (pos >= src.length) return MathNode.Symbol("")
            return if (src[pos] == '{') {
                pos++
                parseExpression(stopChar = '}')
            } else {
                parsePrimaryAtom() ?: MathNode.Symbol("")
            }
        }

        private fun parsePrimaryAtom(): MathNode? {
            skipWhitespace()
            if (pos >= src.length) return null
            val ch = src[pos]

            return when {
                ch == '{' -> {
                    pos++
                    parseExpression(stopChar = '}')
                }

                ch == '\\' -> parseCommand()

                ch in BINARY_OPERATORS -> {
                    pos++
                    val mapped = when (ch) {
                        '-' -> "−"
                        '*' -> "∗"
                        else -> ch.toString()
                    }
                    MathNode.Symbol(mapped, italic = false, isOperator = true)
                }

                ch.isDigit() || ch == '.' -> {
                    val start = pos
                    while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
                    MathNode.Symbol(src.substring(start, pos), italic = false)
                }

                ch.isLetter() -> {
                    pos++
                    MathNode.Symbol(ch.toString(), italic = true)
                }

                else -> {
                    pos++
                    MathNode.Symbol(ch.toString(), italic = false)
                }
            }
        }

        private fun parseCommand(): MathNode {
            pos++ // skip '\'
            if (pos >= src.length) return MathNode.Symbol("")

            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    ',', ';', ':' -> MathNode.Space(0.22f)
                    '!' -> MathNode.Space(0f)
                    ' ' -> MathNode.Space(0.32f)
                    '{', '}', '|', '%', '_', '#' -> MathNode.Symbol(first.toString(), italic = false)
                    else -> MathNode.Symbol(first.toString(), italic = false)
                }
            }

            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val cmd = src.substring(start, pos)

            return when (cmd) {
                "frac", "dfrac", "tfrac" -> {
                    val num = parseGroupOrSingleAtom()
                    val den = parseGroupOrSingleAtom()
                    MathNode.Fraction(num, den)
                }

                "sqrt" -> {
                    skipWhitespace()
                    val degree = if (pos < src.length && src[pos] == '[') {
                        pos++
                        parseExpression(stopChar = ']')
                    } else {
                        null
                    }
                    val radicand = parseGroupOrSingleAtom()
                    MathNode.Sqrt(degree, radicand)
                }

                "hat", "widehat" -> MathNode.Accent(parseGroupOrSingleAtom(), AccentKind.HAT)
                "bar", "overline" -> MathNode.Accent(parseGroupOrSingleAtom(), AccentKind.BAR)
                "vec", "overrightarrow" -> MathNode.Accent(parseGroupOrSingleAtom(), AccentKind.VEC)
                "dot" -> MathNode.Accent(parseGroupOrSingleAtom(), AccentKind.DOT)
                "tilde", "widetilde" -> MathNode.Accent(parseGroupOrSingleAtom(), AccentKind.TILDE)

                "left" -> {
                    val leftDelim = readDelimiterToken()
                    val inner = parseExpression(stopChar = null)
                    var rightDelim = ")"
                    skipWhitespace()
                    if (src.startsWith("\\right", pos) && isCommandBoundary(pos + 6)) {
                        pos += 6
                        rightDelim = readDelimiterToken()
                    }
                    MathNode.Delimited(leftDelim, inner, rightDelim)
                }

                "begin" -> {
                    val envName = readRawBraceContent().trim()
                    val inner = parseExpression(stopChar = null)
                    skipWhitespace()
                    if (src.startsWith("\\end", pos) && isCommandBoundary(pos + 4)) {
                        pos += 4
                        readRawBraceContent()
                    }
                    when (envName) {
                        "pmatrix" -> MathNode.Delimited("(", inner, ")")
                        "bmatrix" -> MathNode.Delimited("[", inner, "]")
                        "vmatrix" -> MathNode.Delimited("|", inner, "|")
                        "cases" -> MathNode.Delimited("{", inner, "")
                        else -> inner
                    }
                }

                "mathbb" -> {
                    val rawText = readRawBraceContent()
                    val mapped = rawText.map { ch -> BLACKBOARD_BOLD[ch] ?: ch.toString() }.joinToString("")
                    MathNode.Symbol(mapped, italic = false)
                }

                "mathcal" -> {
                    val rawText = readRawBraceContent()
                    val mapped = rawText.map { ch -> CALLIGRAPHIC[ch] ?: ch.toString() }.joinToString("")
                    MathNode.Symbol(mapped, italic = true)
                }

                "ket" -> {
                    val inner = parseGroupOrSingleAtom()
                    MathNode.Delimited("|", inner, "⟩")
                }

                "bra" -> {
                    val inner = parseGroupOrSingleAtom()
                    MathNode.Delimited("⟨", inner, "|")
                }

                "text", "mathrm", "mathbf", "boldsymbol", "textbf", "operatorname", "mathit", "textit", "textrm" -> {
                    val rawText = readRawBraceContent()
                    MathNode.Symbol(rawText, italic = cmd == "mathit" || cmd == "textit")
                }

                "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits",
                "nonumber", "notag", "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr" -> {
                    MathNode.Space(0f)
                }

                "tag" -> {
                    readRawBraceContent()
                    MathNode.Space(0f)
                }

                "quad" -> MathNode.Space(0.8f)
                "qquad" -> MathNode.Space(1.4f)

                in UPRIGHT_FUNCTIONS -> MathNode.Symbol(cmd, italic = false)
                in LARGE_OPERATORS.keys -> MathNode.Symbol(
                    LARGE_OPERATORS.getValue(cmd),
                    italic = false,
                    isLargeOp = true
                )
                in OPERATOR_COMMANDS.keys -> MathNode.Symbol(
                    OPERATOR_COMMANDS.getValue(cmd),
                    italic = false,
                    isOperator = true
                )
                in GREEK_ITALIC.keys -> MathNode.Symbol(
                    GREEK_ITALIC.getValue(cmd),
                    italic = true
                )
                in SYMBOL_COMMANDS.keys -> MathNode.Symbol(
                    SYMBOL_COMMANDS.getValue(cmd),
                    italic = false
                )
                else -> MathNode.Symbol(cmd, italic = false)
            }
        }

        private fun readDelimiterToken(): String {
            skipWhitespace()
            if (pos >= src.length) return ""
            if (src[pos] == '\\') {
                pos++
                if (pos >= src.length) return ""
                if (!src[pos].isLetter()) {
                    val c = src[pos].toString()
                    pos++
                    return if (c == "|") "‖" else c
                }
                val s = pos
                while (pos < src.length && src[pos].isLetter()) pos++
                return when (src.substring(s, pos)) {
                    "langle" -> "⟨"
                    "rangle" -> "⟩"
                    "lfloor" -> "⌊"
                    "rfloor" -> "⌋"
                    "lceil" -> "⌈"
                    "rceil" -> "⌉"
                    "vert" -> "|"
                    "Vert" -> "‖"
                    else -> "("
                }
            }
            val ch = src[pos]
            pos++
            return if (ch == '.') "" else ch.toString()
        }

        private fun readRawBraceContent(): String {
            skipWhitespace()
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

        private fun isCommandBoundary(idx: Int): Boolean {
            return idx >= src.length || !src[idx].isLetter()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private val BINARY_OPERATORS = setOf('+', '-', '=', '<', '>')

    private val UPRIGHT_FUNCTIONS = setOf(
        "ln", "log", "exp", "sin", "cos", "tan", "cot", "sec", "csc",
        "sinh", "cosh", "tanh", "min", "max", "sup", "inf", "lim", "det", "tr", "dim", "ker"
    )

    private val LARGE_OPERATORS = mapOf(
        "sum" to "∑",
        "prod" to "∏",
        "int" to "∫",
        "oint" to "∮",
        "iint" to "∬"
    )

    private val OPERATOR_COMMANDS = mapOf(
        "cdot" to "·",
        "times" to "×",
        "div" to "÷",
        "pm" to "±",
        "mp" to "∓",
        "ge" to "≥",
        "geq" to "≥",
        "le" to "≤",
        "leq" to "≤",
        "neq" to "≠",
        "ne" to "≠",
        "approx" to "≈",
        "equiv" to "≡",
        "sim" to "∼",
        "simeq" to "≃",
        "propto" to "∝",
        "to" to "→",
        "rightarrow" to "→",
        "leftarrow" to "←",
        "leftrightarrow" to "↔",
        "Rightarrow" to "⇒",
        "implies" to "⇒",
        "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔",
        "iff" to "⇔",
        "mapsto" to "↦",
        "in" to "∈",
        "notin" to "∉",
        "subset" to "⊂",
        "subseteq" to "⊆",
        "supset" to "⊃",
        "supseteq" to "⊇",
        "cup" to "∪",
        "cap" to "∩",
        "oplus" to "⊕",
        "otimes" to "⊗",
        "wedge" to "∧",
        "land" to "∧",
        "vee" to "∨",
        "lor" to "∨",
        "circ" to "∘",
        "star" to "⋆",
        "ast" to "∗"
    )

    private val BLACKBOARD_BOLD = mapOf(
        'R' to "ℝ", 'C' to "ℂ", 'Z' to "ℤ", 'N' to "ℕ", 'Q' to "ℚ", 'E' to "𝔼", 'P' to "ℙ"
    )

    private val CALLIGRAPHIC = mapOf(
        'H' to "ℋ", 'L' to "ℒ", 'O' to "𝒪", 'F' to "ℱ", 'N' to "𝒩", 'D' to "𝒟"
    )

    private val GREEK_ITALIC = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
        "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
        "phi" to "ϕ", "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω"
    )

    private val SYMBOL_COMMANDS = mapOf(
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        "hbar" to "ℏ", "partial" to "∂", "nabla" to "∇", "infty" to "∞",
        "forall" to "∀", "exists" to "∃", "emptyset" to "∅", "ell" to "ℓ",
        "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ", "dagger" to "†",
        "perp" to "⊥", "parallel" to "∥", "angle" to "∠", "dots" to "…",
        "cdots" to "⋯", "ldots" to "…", "neg" to "¬", "lnot" to "¬",
        "langle" to "⟨", "rangle" to "⟩", "degree" to "°", "triangle" to "△",
        "therefore" to "∴", "because" to "∵", "propto" to "∝"
    )
}

private class MeasuredMathBox(
    val width: Float,
    val ascent: Float, // Distance above baseline
    val descent: Float, // Distance below baseline
    val drawBlock: DrawScope.(x: Float, baselineY: Float) -> Unit
) {
    val height: Float get() = ascent + descent
}

private fun measureMathNode(
    node: MathNode,
    fontSizeSp: Float,
    color: Color,
    measurer: TextMeasurer,
    densityPxPerSp: Float
): MeasuredMathBox {
    val emPx = fontSizeSp * densityPxPerSp
    val axisOffset = emPx * 0.28f // Mathematical fraction axis height above baseline

    return when (node) {
        is MathNode.Space -> {
            MeasuredMathBox(width = emPx * node.em, ascent = emPx * 0.5f, descent = 0f) { _, _ -> }
        }

        is MathNode.Symbol -> {
            if (node.text.isEmpty()) {
                return MeasuredMathBox(0f, emPx * 0.4f, 0f) { _, _ -> }
            }
            val effectiveSp = if (node.isLargeOp) fontSizeSp * 1.32f else fontSizeSp
            val layout: TextLayoutResult = measurer.measure(
                text = node.text,
                style = TextStyle(
                    color = color,
                    fontSize = effectiveSp.sp,
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = FontWeight.Normal
                )
            )
            val horizPad = when {
                node.isOperator -> emPx * 0.20f
                node.isLargeOp -> emPx * 0.10f
                else -> 0f
            }
            val baseline = layout.firstBaseline.takeIf { it > 0f } ?: (layout.size.height * 0.78f)
            val asc = baseline
            val desc = (layout.size.height - baseline).coerceAtLeast(0f)
            val italicCorrection = if (node.italic) emPx * 0.05f else 0f

            MeasuredMathBox(
                width = layout.size.width + horizPad * 2f + italicCorrection,
                ascent = asc,
                descent = desc
            ) { x, baselineY ->
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x + horizPad, baselineY - asc)
                )
            }
        }

        is MathNode.Row -> {
            val measured = node.children.map { measureMathNode(it, fontSizeSp, color, measurer, densityPxPerSp) }
            val totalW = measured.sumOf { it.width.toDouble() }.toFloat()
            val maxAsc = measured.maxOfOrNull { it.ascent } ?: (emPx * 0.6f)
            val maxDesc = measured.maxOfOrNull { it.descent } ?: (emPx * 0.2f)
            MeasuredMathBox(totalW, maxAsc, maxDesc) { x, baselineY ->
                var curX = x
                for (child in measured) {
                    child.drawBlock(this, curX, baselineY)
                    curX += child.width
                }
            }
        }

        is MathNode.Fraction -> {
            val childSp = (fontSizeSp * 0.80f).coerceAtLeast(10f)
            val numBox = measureMathNode(node.numerator, childSp, color, measurer, densityPxPerSp)
            val denBox = measureMathNode(node.denominator, childSp, color, measurer, densityPxPerSp)
            val padX = emPx * 0.18f
            val gapTop = emPx * 0.14f
            val gapBottom = emPx * 0.16f
            val ruleThickness = (emPx * 0.055f).coerceAtLeast(1.3f)

            val contentW = max(numBox.width, denBox.width) + padX * 2f
            val totalAsc = axisOffset + ruleThickness / 2f + gapTop + numBox.height
            val totalDesc = (denBox.height + gapBottom + ruleThickness / 2f - axisOffset).coerceAtLeast(emPx * 0.2f)

            MeasuredMathBox(contentW + emPx * 0.12f, totalAsc, totalDesc) { x, baselineY ->
                val fracX = x + emPx * 0.06f
                val barY = baselineY - axisOffset
                // Horizontal vinculum bar
                drawLine(
                    color = color,
                    start = Offset(fracX, barY),
                    end = Offset(fracX + contentW, barY),
                    strokeWidth = ruleThickness,
                    cap = StrokeCap.Round
                )
                val numX = fracX + (contentW - numBox.width) / 2f
                val numBaseline = barY - ruleThickness / 2f - gapTop - numBox.descent
                numBox.drawBlock(this, numX, numBaseline)

                val denX = fracX + (contentW - denBox.width) / 2f
                val denBaseline = barY + ruleThickness / 2f + gapBottom + denBox.ascent
                denBox.drawBlock(this, denX, denBaseline)
            }
        }

        is MathNode.Script -> {
            val baseBox = measureMathNode(node.base, fontSizeSp, color, measurer, densityPxPerSp)
            val scriptSp = (fontSizeSp * 0.66f).coerceAtLeast(9f)
            val subBox = node.sub?.let { measureMathNode(it, scriptSp, color, measurer, densityPxPerSp) }
            val supBox = node.sup?.let { measureMathNode(it, scriptSp, color, measurer, densityPxPerSp) }

            val scriptW = max(subBox?.width ?: 0f, supBox?.width ?: 0f)
            val gap = emPx * 0.04f

            val supBaselineOffset = max(baseBox.ascent * 0.55f, emPx * 0.38f)
            val subBaselineOffset = max(baseBox.descent * 0.60f + emPx * 0.20f, emPx * 0.24f)

            val totalAsc = max(
                baseBox.ascent,
                if (supBox != null) supBaselineOffset + supBox.ascent else 0f
            )
            val totalDesc = max(
                baseBox.descent,
                if (subBox != null) subBaselineOffset + subBox.descent else 0f
            )

            MeasuredMathBox(baseBox.width + gap + scriptW + emPx * 0.04f, totalAsc, totalDesc) { x, baselineY ->
                baseBox.drawBlock(this, x, baselineY)
                val sx = x + baseBox.width + gap
                supBox?.drawBlock(this, sx, baselineY - supBaselineOffset)
                subBox?.drawBlock(this, sx, baselineY + subBaselineOffset)
            }
        }

        is MathNode.Accent -> {
            val baseBox = measureMathNode(node.base, fontSizeSp, color, measurer, densityPxPerSp)
            val accentH = emPx * 0.24f
            val strokeW = (emPx * 0.055f).coerceAtLeast(1.3f)

            MeasuredMathBox(baseBox.width, baseBox.ascent + accentH, baseBox.descent) { x, baselineY ->
                baseBox.drawBlock(this, x, baselineY)
                val topY = baselineY - baseBox.ascent - emPx * 0.05f
                val cx = x + baseBox.width * 0.52f
                val halfSpan = (baseBox.width * 0.36f).coerceAtLeast(emPx * 0.16f)

                when (node.kind) {
                    AccentKind.HAT -> {
                        val hat = Path().apply {
                            moveTo(cx - halfSpan, topY)
                            lineTo(cx, topY - emPx * 0.15f)
                            lineTo(cx + halfSpan, topY)
                        }
                        drawPath(hat, color, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    AccentKind.BAR -> {
                        drawLine(color, Offset(cx - halfSpan, topY - emPx * 0.05f), Offset(cx + halfSpan, topY - emPx * 0.05f), strokeW, StrokeCap.Round)
                    }
                    AccentKind.VEC -> {
                        val ay = topY - emPx * 0.06f
                        drawLine(color, Offset(cx - halfSpan, ay), Offset(cx + halfSpan, ay), strokeW, StrokeCap.Round)
                        drawLine(color, Offset(cx + halfSpan - emPx * 0.11f, ay - emPx * 0.08f), Offset(cx + halfSpan, ay), strokeW, StrokeCap.Round)
                    }
                    AccentKind.DOT -> {
                        drawCircle(color, radius = strokeW * 0.9f, center = Offset(cx, topY - emPx * 0.08f))
                    }
                    AccentKind.TILDE -> {
                        val tilde = Path().apply {
                            moveTo(cx - halfSpan, topY - emPx * 0.04f)
                            quadraticTo(cx - halfSpan * 0.4f, topY - emPx * 0.14f, cx, topY - emPx * 0.06f)
                            quadraticTo(cx + halfSpan * 0.4f, topY + emPx * 0.02f, cx + halfSpan, topY - emPx * 0.09f)
                        }
                        drawPath(tilde, color, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    }
                }
            }
        }

        is MathNode.Sqrt -> {
            val radBox = measureMathNode(node.radicand, fontSizeSp, color, measurer, densityPxPerSp)
            val hookW = emPx * 0.52f
            val topGap = emPx * 0.14f
            val strokeW = (emPx * 0.055f).coerceAtLeast(1.3f)
            val totalAsc = radBox.ascent + topGap + strokeW * 2f

            MeasuredMathBox(hookW + radBox.width + emPx * 0.10f, totalAsc, radBox.descent) { x, baselineY ->
                val topBarY = baselineY - radBox.ascent - topGap
                val bottomY = baselineY + radBox.descent * 0.85f
                val radStartX = x + hookW
                val radEndX = radStartX + radBox.width + emPx * 0.06f

                val path = Path().apply {
                    moveTo(x + emPx * 0.04f, baselineY - radBox.ascent * 0.35f)
                    lineTo(x + hookW * 0.42f, bottomY)
                    lineTo(radStartX, topBarY)
                    lineTo(radEndX, topBarY)
                }
                drawPath(path, color, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                radBox.drawBlock(this, radStartX + emPx * 0.03f, baselineY)
            }
        }

        is MathNode.Stack -> {
            val measuredRows = node.rows.map { measureMathNode(it, fontSizeSp, color, measurer, densityPxPerSp) }
            val lineGap = emPx * 0.28f
            val totalW = measuredRows.maxOfOrNull { it.width } ?: 0f
            val totalH = measuredRows.sumOf { it.height.toDouble() }.toFloat() +
                lineGap * (measuredRows.size - 1).coerceAtLeast(0)
            val asc = totalH / 2f + axisOffset
            val desc = (totalH - asc).coerceAtLeast(0f)

            MeasuredMathBox(totalW, asc, desc) { x, baselineY ->
                var curTop = baselineY - asc
                for (rowBox in measuredRows) {
                    val rowX = x + (totalW - rowBox.width) / 2f
                    rowBox.drawBlock(this, rowX, curTop + rowBox.ascent)
                    curTop += rowBox.height + lineGap
                }
            }
        }

        is MathNode.Delimited -> {
            val innerBox = measureMathNode(node.inner, fontSizeSp, color, measurer, densityPxPerSp)
            val delimW = emPx * 0.32f
            val strokeW = (emPx * 0.055f).coerceAtLeast(1.3f)
            val leftW = if (node.left.isEmpty()) 0f else delimW
            val rightW = if (node.right.isEmpty()) 0f else delimW
            val asc = innerBox.ascent + emPx * 0.06f
            val desc = innerBox.descent + emPx * 0.06f

            MeasuredMathBox(leftW + innerBox.width + rightW, asc, desc) { x, baselineY ->
                val topY = baselineY - asc
                val botY = baselineY + desc
                if (node.left.isNotEmpty()) {
                    drawScalableDelimiter(node.left, x, topY, botY, delimW, color, strokeW, isLeft = true)
                }
                innerBox.drawBlock(this, x + leftW, baselineY)
                if (node.right.isNotEmpty()) {
                    drawScalableDelimiter(node.right, x + leftW + innerBox.width, topY, botY, delimW, color, strokeW, isLeft = false)
                }
            }
        }
    }
}

private fun DrawScope.drawScalableDelimiter(
    token: String,
    x: Float,
    topY: Float,
    botY: Float,
    w: Float,
    color: Color,
    strokeW: Float,
    isLeft: Boolean
) {
    when (token) {
        "(", ")" -> {
            val p = Path().apply {
                if (isLeft) {
                    moveTo(x + w * 0.78f, topY)
                    quadraticTo(x + w * 0.08f, (topY + botY) / 2f, x + w * 0.78f, botY)
                } else {
                    moveTo(x + w * 0.22f, topY)
                    quadraticTo(x + w * 0.92f, (topY + botY) / 2f, x + w * 0.22f, botY)
                }
            }
            drawPath(p, color, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        }
        "[", "]" -> {
            val p = Path().apply {
                if (isLeft) {
                    moveTo(x + w * 0.78f, topY)
                    lineTo(x + w * 0.25f, topY)
                    lineTo(x + w * 0.25f, botY)
                    lineTo(x + w * 0.78f, botY)
                } else {
                    moveTo(x + w * 0.22f, topY)
                    lineTo(x + w * 0.75f, topY)
                    lineTo(x + w * 0.75f, botY)
                    lineTo(x + w * 0.22f, botY)
                }
            }
            drawPath(p, color, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "|" -> {
            drawLine(color, Offset(x + w * 0.5f, topY), Offset(x + w * 0.5f, botY), strokeW, StrokeCap.Round)
        }
        else -> {
            drawLine(color, Offset(x + w * 0.5f, topY), Offset(x + w * 0.5f, botY), strokeW, StrokeCap.Round)
        }
    }
}

/**
 * Renders a LaTeX math formula crisply in pure Compose Canvas, parsing AST off the main thread
 * and automatically scaling down cleanly if wider than the available container (e.g., 2x2 Formula Grid cards).
 */
@Composable
fun LatexMathView(
    latex: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 19.sp,
    color: Color = Color.White,
    centerHorizontally: Boolean = true
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val densityPxPerSp = with(density) { 1.sp.toPx() }

    // Fast lookup from LRU cache if already parsed; otherwise parse on Dispatchers.Default
    var ast by remember(latex) { mutableStateOf<MathNode?>(null) }
    LaunchedEffect(latex) {
        ast = withContext(Dispatchers.Default) {
            LatexParser.parseCached(latex)
        }
    }

    val currentAst = ast ?: return

    val measuredBox = remember(currentAst, fontSize, color, densityPxPerSp) {
        measureMathNode(
            node = currentAst,
            fontSizeSp = fontSize.value,
            color = color,
            measurer = measurer,
            densityPxPerSp = densityPxPerSp
        )
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = if (centerHorizontally) Alignment.Center else Alignment.CenterStart
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val rawW = measuredBox.width.coerceAtLeast(1f)
        val rawH = measuredBox.height.coerceAtLeast(1f)
        val fitScale = if (rawW > maxWidthPx) (maxWidthPx / rawW).coerceAtLeast(0.45f) else 1f

        val finalWidthDp = with(density) { (rawW * fitScale).toDp() }
        val finalHeightDp = with(density) { (rawH * fitScale).toDp() }

        Canvas(
            modifier = if (centerHorizontally) {
                Modifier
                    .width(finalWidthDp)
                    .height(finalHeightDp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(finalHeightDp)
            }
        ) {
            withTransform({
                if (fitScale < 1f) {
                    scale(scaleX = fitScale, scaleY = fitScale, pivot = Offset.Zero)
                }
            }) {
                measuredBox.drawBlock(this, 0f, measuredBox.ascent)
            }
        }
    }
}
