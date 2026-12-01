package com.aeronotes.app.math

object LatexParser {

    private val symbols: Map<String, String> = mapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
        "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
        "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
        "phi" to "φ", "varphi" to "ϕ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        "cdot" to "·", "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
        "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
        "sim" to "∼", "simeq" to "≃", "cong" to "≅", "propto" to "∝",
        "infty" to "∞", "partial" to "∂", "nabla" to "∇",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←",
        "Rightarrow" to "⇒", "Leftarrow" to "⇐", "leftrightarrow" to "↔",
        "Leftrightarrow" to "⇔", "mapsto" to "↦",
        "in" to "∈", "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆",
        "cup" to "∪", "cap" to "∩", "emptyset" to "∅",
        "forall" to "∀", "exists" to "∃",
        "circ" to "∘", "degree" to "°", "perp" to "⊥", "parallel" to "∥", "angle" to "∠",
        "sum" to "∑", "int" to "∫", "iint" to "∬", "iiint" to "∭",
        "oint" to "∮", "prod" to "∏", "cdots" to "⋯", "ldots" to "…", "vdots" to "⋮",
        "ddots" to "⋱", "star" to "★", "ast" to "*", "dagger" to "†",
        "langle" to "⟨", "rangle" to "⟩", "lvert" to "|", "rvert" to "|",
        "lVert" to "‖", "rVert" to "‖", "{" to "{", "}" to "}"
    )

    private val romanFunctions: Set<String> = setOf(
        "sin", "cos", "tan", "csc", "sec", "cot",
        "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
        "ln", "log", "exp", "det", "dim", "ker", "rank", "tr", "trace",
        "lim", "max", "min", "sup", "inf", "arg", "deg", "gcd"
    )

    fun parse(input: String): MathNode {
        val cleaned = input.trim()
            .removeSurrounding("$$", "$$")
            .removeSurrounding("\\[", "\\]")
            .removeSurrounding("$", "$")
            .removeSurrounding("\\(", "\\)")
            .trim()
        if (cleaned.isEmpty()) return MathNode.Text("")
        return try {
            ParserState(cleaned).parseExpression(stopTokens = emptySet())
        } catch (_: Throwable) {
            MathNode.Text(cleaned)
        }
    }

    fun parseMixedContent(input: String): List<RichMathSegment> {
        if (input.isEmpty()) return emptyList()
        val segments = mutableListOf<RichMathSegment>()
        var i = 0
        val proseBuf = StringBuilder()

        fun flushProse() {
            if (proseBuf.isNotEmpty()) {
                segments.add(RichMathSegment.Prose(proseBuf.toString()))
                proseBuf.clear()
            }
        }

        while (i < input.length) {
            when {
                input.startsWith("$$", i) -> {
                    val end = input.indexOf("$$", i + 2)
                    if (end != -1) {
                        flushProse()
                        segments.add(RichMathSegment.DisplayMath(parse(input.substring(i + 2, end))))
                        i = end + 2
                    } else {
                        proseBuf.append(input[i])
                        i++
                    }
                }
                input.startsWith("\\[", i) -> {
                    val end = input.indexOf("\\]", i + 2)
                    if (end != -1) {
                        flushProse()
                        segments.add(RichMathSegment.DisplayMath(parse(input.substring(i + 2, end))))
                        i = end + 2
                    } else {
                        proseBuf.append(input[i])
                        i++
                    }
                }
                input.startsWith("\\(", i) -> {
                    val end = input.indexOf("\\)", i + 2)
                    if (end != -1) {
                        flushProse()
                        segments.add(RichMathSegment.InlineMath(parse(input.substring(i + 2, end))))
                        i = end + 2
                    } else {
                        proseBuf.append(input[i])
                        i++
                    }
                }
                input[i] == '$' && (i == 0 || input[i - 1] != '\\') -> {
                    val end = findClosingSingleDollar(input, i + 1)
                    if (end != -1) {
                        flushProse()
                        segments.add(RichMathSegment.InlineMath(parse(input.substring(i + 1, end))))
                        i = end + 1
                    } else {
                        proseBuf.append(input[i])
                        i++
                    }
                }
                else -> {
                    proseBuf.append(input[i])
                    i++
                }
            }
        }
        flushProse()
        return segments
    }

    private fun findClosingSingleDollar(text: String, start: Int): Int {
        var j = start
        while (j < text.length) {
            if (text[j] == '$' && text[j - 1] != '\\') {
                return j
            }
            j++
        }
        return -1
    }

    private class ParserState(private val src: String) {
        var pos = 0

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseExpression(stopTokens: Set<String>): MathNode {
            val items = mutableListOf<MathNode>()
            while (pos < src.length) {
                skipWhitespace()
                if (pos >= src.length) break
                if (stopTokens.any { src.startsWith(it, pos) }) break
                if (src[pos] == '}') break

                val atom = parseScriptedAtom(stopTokens)
                if (atom != null) items.add(atom) else break
            }
            return when (items.size) {
                0 -> MathNode.Text("")
                1 -> items[0]
                else -> MathNode.Row(items)
            }
        }

        private fun parseScriptedAtom(stopTokens: Set<String>): MathNode? {
            var base = parseAtom(stopTokens) ?: return null
            var sub: MathNode? = null
            var sup: MathNode? = null

            while (true) {
                skipWhitespace()
                if (pos >= src.length) break
                val ch = src[pos]
                if (ch == '_' && sub == null) {
                    pos++
                    sub = parseRequiredArgOrAtom()
                } else if (ch == '^' && sup == null) {
                    pos++
                    sup = parseRequiredArgOrAtom()
                } else {
                    break
                }
            }

            if (sub != null || sup != null) {
                base = MathNode.Script(base = base, sub = sub, sup = sup)
            }
            return base
        }

        private fun parseAtom(stopTokens: Set<String>): MathNode? {
            skipWhitespace()
            if (pos >= src.length) return null
            if (stopTokens.any { src.startsWith(it, pos) }) return null

            val ch = src[pos]
            return when {
                ch == '{' -> {
                    pos++
                    val inner = parseExpression(emptySet())
                    if (pos < src.length && src[pos] == '}') pos++
                    inner
                }
                ch == '\\' -> parseCommand()
                ch.isDigit() -> {
                    val start = pos
                    while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
                    MathNode.Text(src.substring(start, pos), italic = false)
                }
                ch.isLetter() -> {
                    pos++
                    MathNode.Text(ch.toString(), italic = true)
                }
                ch in setOf('+', '-', '=', '<', '>', ',', ';', ':', '!', '(', ')', '[', ']', '|', '/') -> {
                    pos++
                    val spaced = when (ch) {
                        '+', '-', '=' -> " $ch "
                        ',' -> ", "
                        else -> ch.toString()
                    }
                    MathNode.Text(spaced, italic = false)
                }
                else -> {
                    pos++
                    MathNode.Text(ch.toString(), italic = false)
                }
            }
        }

        private fun parseCommand(): MathNode {
            pos++ // consume '\'
            if (pos >= src.length) return MathNode.Text("\\")

            // Single-char escaped symbols like \{, \}, \\, \, \; \: \! \quad
            val first = src[pos]
            if (!first.isLetter()) {
                pos++
                return when (first) {
                    ',', ':', ';' -> MathNode.Space(0.22f)
                    '!' -> MathNode.Space(0.0f)
                    ' ' -> MathNode.Space(0.25f)
                    '{' -> MathNode.Text("{")
                    '}' -> MathNode.Text("}")
                    '\\' -> MathNode.Text(" ")
                    else -> MathNode.Text(first.toString())
                }
            }

            val start = pos
            while (pos < src.length && src[pos].isLetter()) pos++
            val cmd = src.substring(start, pos)

            return when (cmd) {
                "frac", "dfrac", "tfrac" -> {
                    val num = parseRequiredArgOrAtom()
                    val den = parseRequiredArgOrAtom()
                    MathNode.Fraction(num, den)
                }
                "sqrt" -> {
                    skipWhitespace()
                    val index = if (pos < src.length && src[pos] == '[') {
                        pos++
                        val idxNode = parseExpression(setOf("]"))
                        if (pos < src.length && src[pos] == ']') pos++
                        idxNode
                    } else null
                    val radicand = parseRequiredArgOrAtom()
                    MathNode.Sqrt(radicand, index)
                }
                "begin" -> parseEnvironment()
                "left" -> parseLeftRight()
                "vec" -> MathNode.Accent(parseRequiredArgOrAtom(), AccentKind.VEC)
                "hat" -> MathNode.Accent(parseRequiredArgOrAtom(), AccentKind.HAT)
                "bar", "overline" -> MathNode.Accent(parseRequiredArgOrAtom(), AccentKind.BAR)
                "dot" -> MathNode.Accent(parseRequiredArgOrAtom(), AccentKind.DOT)
                "ddot" -> MathNode.Accent(parseRequiredArgOrAtom(), AccentKind.DDOT)
                "mathbf", "boldsymbol" -> MathNode.Styled(parseRequiredArgOrAtom(), TextStyleKind.BOLD)
                "mathrm", "text", "textrm", "operatorname" -> {
                    val textArg = readBracedRawText()
                    if (textArg != null) {
                        MathNode.Text(textArg, italic = false)
                    } else {
                        MathNode.Styled(parseRequiredArgOrAtom(), TextStyleKind.ROMAN)
                    }
                }
                "mathcal" -> MathNode.Styled(parseRequiredArgOrAtom(), TextStyleKind.CALLIGRAPHIC)
                "quad" -> MathNode.Space(0.75f)
                "qquad" -> MathNode.Space(1.4f)
                "\\" -> MathNode.Space(0.2f)
                in romanFunctions -> MathNode.Text(cmd, italic = false)
                in symbols -> {
                    val sym = symbols.getValue(cmd)
                    val padded = if (cmd in setOf("cdot", "times", "div", "pm", "mp", "leq", "le", "geq", "ge", "neq", "ne", "approx", "equiv", "to", "rightarrow", "Rightarrow", "leftrightarrow", "in")) {
                        " $sym "
                    } else sym
                    MathNode.Text(padded, italic = false)
                }
                else -> MathNode.Text(cmd, italic = false)
            }
        }

        private fun parseLeftRight(): MathNode {
            skipWhitespace()
            val leftDelim = readDelimiterToken()
            val inner = parseExpression(setOf("\\right"))
            if (src.startsWith("\\right", pos)) {
                pos += 6
                skipWhitespace()
                val rightDelim = readDelimiterToken()
                return MathNode.Delimited(leftDelim, inner, rightDelim)
            }
            return MathNode.Delimited(leftDelim, inner, "")
        }

        private fun readDelimiterToken(): String {
            if (pos >= src.length) return ""
            return when {
                src[pos] == '.' -> {
                    pos++; ""
                }
                src.startsWith("\\{", pos) -> {
                    pos += 2; "{"
                }
                src.startsWith("\\}", pos) -> {
                    pos += 2; "}"
                }
                src.startsWith("\\|", pos) -> {
                    pos += 2; "‖"
                }
                src.startsWith("\\langle", pos) -> {
                    pos += 7; "⟨"
                }
                src.startsWith("\\rangle", pos) -> {
                    pos += 7; "⟩"
                }
                else -> {
                    val c = src[pos]; pos++; c.toString()
                }
            }
        }

        private fun parseEnvironment(): MathNode {
            val envName = readBracedRawText() ?: return MathNode.Text("")
            val endTag = "\\end{$envName}"
            val endIdx = src.indexOf(endTag, pos)
            val body = if (endIdx != -1) {
                val sub = src.substring(pos, endIdx)
                pos = endIdx + endTag.length
                sub
            } else {
                val sub = src.substring(pos)
                pos = src.length
                sub
            }

            val delimiter = when (envName) {
                "bmatrix", "bmatrix*" -> MatrixDelimiter.BRACKET
                "pmatrix", "pmatrix*" -> MatrixDelimiter.PAREN
                "vmatrix", "vmatrix*" -> MatrixDelimiter.VBAR
                "Vmatrix", "Vmatrix*" -> MatrixDelimiter.DOUBLE_VBAR
                "Bmatrix", "cases" -> MatrixDelimiter.BRACE
                else -> MatrixDelimiter.NONE
            }

            val rawRows = body.split("\\\\").map { it.trim() }.filter { it.isNotEmpty() }
            if (rawRows.isEmpty()) return MathNode.Text("")
            val parsedRows = rawRows.map { rowStr ->
                rowStr.split("&").map { cellStr ->
                    ParserState(cellStr.trim()).parseExpression(emptySet())
                }
            }
            return MathNode.Matrix(rows = parsedRows, delimiter = delimiter)
        }

        private fun readBracedRawText(): String? {
            skipWhitespace()
            if (pos >= src.length || src[pos] != '{') return null
            pos++
            var depth = 1
            val start = pos
            while (pos < src.length && depth > 0) {
                if (src[pos] == '{') depth++
                else if (src[pos] == '}') depth--
                pos++
            }
            val end = if (depth == 0) pos - 1 else pos
            return src.substring(start, end)
        }

        private fun parseRequiredArgOrAtom(): MathNode {
            skipWhitespace()
            if (pos >= src.length) return MathNode.Text("")
            return if (src[pos] == '{') {
                pos++
                val inner = parseExpression(emptySet())
                if (pos < src.length && src[pos] == '}') pos++
                inner
            } else {
                parseAtom(emptySet()) ?: MathNode.Text("")
            }
        }
    }
}
