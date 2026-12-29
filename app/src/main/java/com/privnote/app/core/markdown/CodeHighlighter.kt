package com.privnote.app.core.markdown

object CodeHighlighter {
    enum class Kind { Keyword, String, Comment, Number }

    data class Span(val start: Int, val end: Int, val kind: Kind)

    private data class Spec(
        val keywords: Set<String>,
        val lineComment: String? = null,
        val blockCommentStart: String? = null,
        val blockCommentEnd: String? = null,
        val caseInsensitiveKeywords: Boolean = false,
    )

    private val ktKeywords = setOf(
        "abstract", "actual", "annotation", "as", "break", "by", "catch", "class", "companion", "const",
        "constructor", "continue", "crossinline", "data", "do", "else", "enum", "expect", "external", "false",
        "final", "finally", "for", "fun", "get", "if", "import", "in", "infix", "init", "inline", "inner",
        "interface", "internal", "is", "lateinit", "noinline", "null", "object", "open", "operator", "out",
        "override", "package", "private", "protected", "public", "reified", "return", "sealed", "set", "super",
        "suspend", "tailrec", "this", "throw", "true", "try", "typealias", "val", "var", "vararg", "when",
        "where", "while",
    )

    private val javaKeywords = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
        "continue", "default", "do", "double", "else", "enum", "extends", "false", "final", "finally", "float",
        "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native", "new",
        "null", "package", "private", "protected", "public", "return", "short", "static", "strictfp", "super",
        "switch", "synchronized", "this", "throw", "throws", "transient", "true", "try", "var", "void",
        "volatile", "while",
    )

    private val jsKeywords = setOf(
        "async", "await", "break", "case", "catch", "class", "const", "continue", "debugger", "default",
        "delete", "do", "else", "export", "extends", "false", "finally", "for", "from", "function", "if",
        "import", "in", "instanceof", "interface", "let", "new", "null", "of", "return", "static", "super",
        "switch", "this", "throw", "true", "try", "type", "typeof", "undefined", "var", "void", "while",
        "with", "yield",
    )

    private val pythonKeywords = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif", "else",
        "except", "False", "finally", "for", "from", "global", "if", "import", "in", "is", "lambda", "None",
        "nonlocal", "not", "or", "pass", "raise", "return", "True", "try", "while", "with", "yield",
    )

    private val bashKeywords = setOf(
        "case", "do", "done", "elif", "else", "esac", "export", "fi", "for", "function", "if", "in", "local",
        "return", "then", "until", "while", "true", "false",
    )

    private val sqlKeywords = setOf(
        "and", "as", "asc", "between", "by", "case", "create", "delete", "desc", "distinct", "drop", "else",
        "end", "from", "group", "having", "in", "index", "insert", "into", "is", "join", "left", "like", "limit",
        "not", "null", "on", "or", "order", "outer", "primary", "select", "set", "table", "then", "union",
        "update", "values", "when", "where",
    )

    private val goKeywords = setOf(
        "break", "case", "chan", "const", "continue", "default", "defer", "else", "fallthrough", "false",
        "for", "func", "go", "goto", "if", "import", "interface", "map", "nil", "package", "range", "return",
        "select", "struct", "switch", "true", "type", "var",
    )

    private val rustKeywords = setOf(
        "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum", "extern", "false",
        "fn", "for", "if", "impl", "in", "let", "loop", "match", "mod", "move", "mut", "pub", "ref", "return",
        "self", "Self", "static", "struct", "super", "trait", "true", "type", "unsafe", "use", "where", "while",
    )

    private val cKeywords = setOf(
        "auto", "bool", "break", "case", "char", "class", "const", "continue", "default", "do", "double",
        "else", "enum", "extern", "false", "float", "for", "goto", "if", "inline", "int", "long", "namespace",
        "new", "nullptr", "private", "protected", "public", "register", "return", "short", "signed", "sizeof",
        "static", "struct", "switch", "template", "this", "true", "typedef", "typename", "union", "unsigned",
        "using", "virtual", "void", "volatile", "while",
    )

    private val jsonKeywords = setOf("true", "false", "null")

    private val cLike = Spec(keywords = javaKeywords, lineComment = "//", blockCommentStart = "/*", blockCommentEnd = "*/")

    private val specs: Map<String, Spec> = buildMap {
        put("kotlin", Spec(ktKeywords, "//", "/*", "*/"))
        put("kt", Spec(ktKeywords, "//", "/*", "*/"))
        put("kts", Spec(ktKeywords, "//", "/*", "*/"))
        put("java", cLike)
        put("javascript", Spec(jsKeywords, "//", "/*", "*/"))
        put("js", Spec(jsKeywords, "//", "/*", "*/"))
        put("jsx", Spec(jsKeywords, "//", "/*", "*/"))
        put("typescript", Spec(jsKeywords + setOf("any", "boolean", "number", "string", "unknown", "never", "readonly"), "//", "/*", "*/"))
        put("ts", Spec(jsKeywords + setOf("any", "boolean", "number", "string", "unknown", "never", "readonly"), "//", "/*", "*/"))
        put("tsx", Spec(jsKeywords + setOf("any", "boolean", "number", "string", "unknown", "never", "readonly"), "//", "/*", "*/"))
        put("python", Spec(pythonKeywords, "#"))
        put("py", Spec(pythonKeywords, "#"))
        put("bash", Spec(bashKeywords, "#"))
        put("sh", Spec(bashKeywords, "#"))
        put("shell", Spec(bashKeywords, "#"))
        put("zsh", Spec(bashKeywords, "#"))
        put("yaml", Spec(setOf("true", "false", "null"), "#"))
        put("yml", Spec(setOf("true", "false", "null"), "#"))
        put("toml", Spec(setOf("true", "false"), "#"))
        put("json", Spec(jsonKeywords))
        put("sql", Spec(sqlKeywords, "--", "/*", "*/", caseInsensitiveKeywords = true))
        put("xml", Spec(emptySet(), blockCommentStart = "<!--", blockCommentEnd = "-->"))
        put("html", Spec(emptySet(), blockCommentStart = "<!--", blockCommentEnd = "-->"))
        put("css", Spec(emptySet(), blockCommentStart = "/*", blockCommentEnd = "*/"))
        put("scss", Spec(emptySet(), "//", "/*", "*/"))
        put("go", Spec(goKeywords, "//", "/*", "*/"))
        put("golang", Spec(goKeywords, "//", "/*", "*/"))
        put("rust", Spec(rustKeywords, "//", "/*", "*/"))
        put("rs", Spec(rustKeywords, "//", "/*", "*/"))
        put("c", Spec(cKeywords, "//", "/*", "*/"))
        put("cpp", Spec(cKeywords, "//", "/*", "*/"))
        put("c++", Spec(cKeywords, "//", "/*", "*/"))
        put("h", Spec(cKeywords, "//", "/*", "*/"))
        put("csharp", cLike)
        put("cs", cLike)
        put("c#", cLike)
    }

    fun highlight(code: String, language: String?): List<Span> {
        val spec = specFor(language) ?: return emptyList()
        val spans = mutableListOf<Span>()
        val length = code.length
        var index = 0
        while (index < length) {
            val current = code[index]
            val lineComment = spec.lineComment
            if (lineComment != null && code.startsWith(lineComment, index)) {
                val end = code.indexOf('\n', index).let { if (it < 0) length else it }
                spans.add(Span(index, end, Kind.Comment))
                index = end
                continue
            }
            val blockStart = spec.blockCommentStart
            val blockEnd = spec.blockCommentEnd
            if (blockStart != null && blockEnd != null && code.startsWith(blockStart, index)) {
                val close = code.indexOf(blockEnd, index + blockStart.length)
                val end = if (close < 0) length else close + blockEnd.length
                spans.add(Span(index, end, Kind.Comment))
                index = end
                continue
            }
            if (current == '"' || current == '\'' || current == '`') {
                val end = stringEnd(code, index, current)
                spans.add(Span(index, end, Kind.String))
                index = end
                continue
            }
            if (current.isDigit() && (index == 0 || !isIdentPart(code[index - 1]))) {
                val end = numberEnd(code, index)
                spans.add(Span(index, end, Kind.Number))
                index = end
                continue
            }
            if (isIdentStart(current)) {
                var end = index + 1
                while (end < length && isIdentPart(code[end])) end++
                val word = code.substring(index, end)
                val matched = if (spec.caseInsensitiveKeywords) {
                    spec.keywords.any { it.equals(word, ignoreCase = true) }
                } else {
                    word in spec.keywords
                }
                if (matched) spans.add(Span(index, end, Kind.Keyword))
                index = end
                continue
            }
            index++
        }
        return spans
    }

    private fun specFor(language: String?): Spec? {
        val normalized = language?.trim()?.lowercase()?.substringBefore(' ')?.substringBefore('{')?.trim() ?: return null
        if (normalized.isEmpty()) return null
        return specs[normalized]
    }

    private fun stringEnd(code: String, start: Int, quote: Char): Int {
        val length = code.length
        if (quote == '"' && code.startsWith("\"\"\"", start)) {
            val close = code.indexOf("\"\"\"", start + 3)
            return if (close < 0) length else close + 3
        }
        var index = start + 1
        while (index < length) {
            val current = code[index]
            if (current == '\\') {
                index += 2
                continue
            }
            if (current == quote) return index + 1
            if (current == '\n' && quote != '`') return index
            index++
        }
        return length
    }

    private fun numberEnd(code: String, start: Int): Int {
        val length = code.length
        var index = start
        if (index + 1 < length && code[index] == '0' && (code[index + 1] == 'x' || code[index + 1] == 'X')) {
            index += 2
            while (index < length && (code[index].isDigit() || code[index] in 'a'..'f' || code[index] in 'A'..'F' || code[index] == '_')) {
                index++
            }
            return index
        }
        while (index < length && (code[index].isDigit() || code[index] == '_')) index++
        if (index + 1 < length && code[index] == '.' && code[index + 1].isDigit()) {
            index++
            while (index < length && (code[index].isDigit() || code[index] == '_')) index++
        }
        if (index < length && (code[index] == 'e' || code[index] == 'E')) {
            var probe = index + 1
            if (probe < length && (code[probe] == '+' || code[probe] == '-')) probe++
            if (probe < length && code[probe].isDigit()) {
                index = probe
                while (index < length && code[index].isDigit()) index++
            }
        }
        if (index < length && code[index] in "fFlLuU") index++
        return index
    }

    private fun isIdentStart(value: Char): Boolean = value.isLetter() || value == '_'

    private fun isIdentPart(value: Char): Boolean = value.isLetterOrDigit() || value == '_'
}
