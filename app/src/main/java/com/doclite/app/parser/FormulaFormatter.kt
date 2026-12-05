package com.doclite.app.parser

/**
 * High-performance, pure-Kotlin Mathematical Formula and LaTeX Formatter.
 * Formats mathematical formulas and expressions from Word, PPTX, and plain text documents
 * into clean, standard Unicode math typography without external dependencies.
 */
object FormulaFormatter {

    private val INLINE_MATH_REGEX = Regex("""\\\\?\((.*?)\\\\?\)""")
    private val DISPLAY_MATH_REGEX = Regex("""\\\\?\[(.*?)\\\\?\]""")
    private val DOUBLE_DOLLAR_REGEX = Regex("""\$\$(.*?)\$\$""")
    private val TEXT_TAG_REGEX = Regex("""\\text\{([^}]*)\}""")
    private val FRAC_REGEX = Regex("""\\frac\{([^}]*)\}\{([^}]*)\}""")
    private val SQRT_REGEX = Regex("""\\sqrt(?:\[([^\]]*)\])?\{([^}]*)\}""")

    /**
     * Determines whether a text line or paragraph represents a standalone formula block.
     */
    fun isStandaloneFormula(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false

        // Common formula delimiters
        if (trimmed.startsWith("\\\\\\") || trimmed.startsWith("\\[") || trimmed.startsWith("$$")) return true
        if (trimmed.startsWith("\\\\") && (trimmed.contains("\\text") || trimmed.contains("="))) return true
        if (trimmed.startsWith("\\text{") && (trimmed.contains("=") || trimmed.contains("-") || trimmed.contains("+"))) return true
        if (trimmed.endsWith("\\\\") && (trimmed.contains("=") || trimmed.contains("\\text") || trimmed.contains("-"))) return true

        // Classic math function indicators
        if ((trimmed.startsWith("f(x)") || trimmed.startsWith("y =") || trimmed.startsWith("E = mc")) && trimmed.contains("=")) return true

        // Lines starting with common math operators / words followed by equation
        if (trimmed.contains("\\text{") && trimmed.contains("=") && !trimmed.contains(". ")) return true

        return false
    }

    /**
     * Checks if a string contains any LaTeX or math markup that should be formatted.
     */
    fun containsMath(text: String): Boolean {
        return text.contains("\\text{") ||
               text.contains("\\(") ||
               text.contains("\\[") ||
               text.contains("\\frac") ||
               text.contains("\\sqrt") ||
               text.contains("\\times") ||
               text.contains("\\cdot") ||
               text.contains("\\div") ||
               text.contains("\\pm") ||
               text.contains("\\sum") ||
               text.contains("\\prod") ||
               text.contains("\\int") ||
               text.contains("\\$") ||
               text.startsWith("\\\\\\") ||
               text.endsWith("\\\\")
    }

    /**
     * Formats a raw formula or LaTeX expression into clean, human-readable Unicode math.
     * Example:
     *   "\\\text{BOT} = \text{Value of Exports} - \text{Value of Imports}\\"
     *   -> "BOT = Value of Exports − Value of Imports"
     */
    fun formatFormula(latex: String): String {
        return try {
            var s = latex.trim()

            // Strip leading delimiters
            while (s.startsWith("\\\\\\")) s = s.removePrefix("\\\\\\").trim()
            while (s.startsWith("\\\\[")) s = s.removePrefix("\\\\[").trim()
            while (s.startsWith("\\[")) s = s.removePrefix("\\[").trim()
            while (s.startsWith("\\\\(")) s = s.removePrefix("\\\\(").trim()
            while (s.startsWith("\\(")) s = s.removePrefix("\\(").trim()
            while (s.startsWith("$$")) s = s.removePrefix("$$").trim()
            if (s.startsWith("$") && s.endsWith("$") && s.length > 2) {
                s = s.substring(1, s.length - 1).trim()
            }

            // Strip trailing delimiters
            while (s.endsWith("\\\\\\")) s = s.removeSuffix("\\\\\\").trim()
            while (s.endsWith("\\\\")) s = s.removeSuffix("\\\\").trim()
            while (s.endsWith("\\]")) s = s.removeSuffix("\\]").trim()
            while (s.endsWith("\\\\]")) s = s.removeSuffix("\\\\]").trim()
            while (s.endsWith("\\)")) s = s.removeSuffix("\\)").trim()
            while (s.endsWith("\\\\)")) s = s.removeSuffix("\\\\)").trim()
            while (s.endsWith("$$")) s = s.removeSuffix("$$").trim()

            // Replace \text{...} with inner content
            s = TEXT_TAG_REGEX.replace(s) { it.groupValues[1] }

            // Fractions: \frac{a}{b} -> (a) / (b)
            s = FRAC_REGEX.replace(s) { match ->
                val num = match.groupValues[1].trim()
                val den = match.groupValues[2].trim()
                if (num.contains(" ") || den.contains(" ")) "($num) / ($den)" else "$num / $den"
            }

            // Roots: \sqrt{x} -> √(x), \sqrt[n]{x} -> ⁿ√(x)
            s = SQRT_REGEX.replace(s) { match ->
                val degree = match.groupValues[1].trim()
                val radicand = match.groupValues[2].trim()
                val degPrefix = when (degree) {
                    "2", "" -> ""
                    "3" -> "³"
                    "4" -> "⁴"
                    "n" -> "ⁿ"
                    else -> if (degree.isNotEmpty()) "[$degree]" else ""
                }
                "${degPrefix}√($radicand)"
            }

            // Standard Mathematical Operators & Symbols
            s = s.replace("\\times", "×")
                .replace("\\cdot", "·")
                .replace("\\div", "÷")
                .replace("\\pm", "±")
                .replace("\\mp", "∓")
                .replace("\\neq", "≠")
                .replace("\\approx", "≈")
                .replace("\\le", "≤")
                .replace("\\leq", "≤")
                .replace("\\ge", "≥")
                .replace("\\geq", "≥")
                .replace("\\infty", "∞")
                .replace("\\sum", "∑")
                .replace("\\prod", "∏")
                .replace("\\int", "∫")
                .replace("\\partial", "∂")
                .replace("\\nabla", "∇")
                .replace("\\in", "∈")
                .replace("\\notin", "∉")
                .replace("\\subset", "⊂")
                .replace("\\subseteq", "⊆")
                .replace("\\cup", "∪")
                .replace("\\cap", "∩")
                .replace("\\to", "→")
                .replace("\\rightarrow", "→")
                .replace("\\leftarrow", "←")
                .replace("\\leftrightarrow", "↔")
                .replace("\\Rightarrow", "⇒")
                .replace("\\Leftarrow", "⇐")
                .replace("\\Leftrightarrow", "⇔")
                .replace("\\alpha", "α")
                .replace("\\beta", "β")
                .replace("\\gamma", "γ")
                .replace("\\delta", "δ")
                .replace("\\Delta", "Δ")
                .replace("\\theta", "θ")
                .replace("\\lambda", "λ")
                .replace("\\mu", "μ")
                .replace("\\pi", "π")
                .replace("\\sigma", "σ")
                .replace("\\Sigma", "Σ")
                .replace("\\phi", "φ")
                .replace("\\omega", "ω")
                .replace("\\Omega", "Ω")
                .replace("\\quad", "   ")
                .replace("\\qquad", "     ")
                .replace("\\,", " ")
                .replace("\\;", " ")
                .replace("\\:", " ")
                .replace("\\left(", "(")
                .replace("\\right)", ")")
                .replace("\\left[", "[")
                .replace("\\right]", "]")
                .replace("\\left\\{", "{")
                .replace("\\right\\}", "}")
                .replace("\\{", "{")
                .replace("\\}", "}")
                .replace("\\$", "$")
                .replace("\\%", "%")
                .replace("\\_", "_")
                .replace("\\&", "&")

            // Superscripts
            s = s.replace("^0", "⁰")
                .replace("^1", "¹")
                .replace("^2", "²")
                .replace("^3", "³")
                .replace("^4", "⁴")
                .replace("^5", "⁵")
                .replace("^6", "⁶")
                .replace("^7", "⁷")
                .replace("^8", "⁸")
                .replace("^9", "⁹")
                .replace("^+", "⁺")
                .replace("^-", "⁻")
                .replace("^n", "ⁿ")
                .replace("^x", "ˣ")

            // Subscripts
            s = s.replace("_0", "₀")
                .replace("_1", "₁")
                .replace("_2", "₂")
                .replace("_3", "₃")
                .replace("_4", "₄")
                .replace("_5", "₅")
                .replace("_6", "₆")
                .replace("_7", "₇")
                .replace("_8", "₈")
                .replace("_9", "₉")

            // Clean up remaining raw backslashes before plain words
            s = s.replace(Regex("""\\([a-zA-Z]+)""")) { it.groupValues[1] }
            s = s.replace(Regex("""\\\\+"""), "")

            // Normalize spaces around '=' and '+' and '-'
            s = s.replace(Regex("""\s*=\s*"""), " = ")
            s = s.replace(Regex("""\s*\+\s*"""), " + ")
            // Format subtraction/hyphen between alphanumeric words or numbers as clean minus
            s = s.replace(Regex("""(?<=\w|\d)\s*-\s*(?=\w|\d)"""), " − ")

            s.trim()
        } catch (_: Throwable) {
            latex.trim()
        }
    }

    /**
     * Formats inline math embedded within a regular text paragraph or run.
     * Example:
     *   "then \\(\text{BOT} = 500 - 700 = -₹200\text{ crore}\\) ("
     *   -> "then BOT = 500 − 700 = -₹200 crore ("
     */
    fun formatInlineMath(text: String): String {
        if (!containsMath(text)) return text

        return try {
            var result = text

            // Replace \\( ... \\) or \( ... \)
            result = INLINE_MATH_REGEX.replace(result) { match ->
                formatFormula(match.groupValues[1])
            }

            // Replace \\[ ... \\] or \[ ... \]
            result = DISPLAY_MATH_REGEX.replace(result) { match ->
                formatFormula(match.groupValues[1])
            }

            // Replace $$ ... $$
            result = DOUBLE_DOLLAR_REGEX.replace(result) { match ->
                formatFormula(match.groupValues[1])
            }

            // Replace remaining \text{...}
            result = TEXT_TAG_REGEX.replace(result) { match ->
                match.groupValues[1]
            }

            // Clean escaped characters like \$
            result = result.replace("\\$", "$")
                .replace("\\%", "%")
                .replace("\\_", "_")

            result
        } catch (_: Throwable) {
            text
        }
    }
}

