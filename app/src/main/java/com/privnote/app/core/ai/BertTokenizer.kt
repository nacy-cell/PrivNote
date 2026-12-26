package com.privnote.app.core.ai

class EncodedInput(
    val inputIds: LongArray,
    val attentionMask: LongArray,
)

class BertTokenizer(private val vocab: Map<String, Int>) {
    fun encode(text: String, maxLength: Int = MAX_LENGTH): EncodedInput {
        val ids = ArrayList<Int>(maxLength)
        ids.add(vocab[CLS_TOKEN] ?: CLS_ID)
        outer@ for (token in basicTokenize(text)) {
            for (piece in wordPiece(token)) {
                if (ids.size >= maxLength - 1) break@outer
                ids.add(vocab[piece] ?: UNK_ID)
            }
        }
        ids.add(vocab[SEP_TOKEN] ?: SEP_ID)
        val inputIds = LongArray(ids.size) { ids[it].toLong() }
        return EncodedInput(inputIds, LongArray(ids.size) { 1L })
    }

    private fun basicTokenize(text: String): List<String> {
        val cleaned = StringBuilder()
        for (ch in text) {
            when {
                ch == '\u0000' || ch == '\uFFFD' -> continue
                isControl(ch) -> continue
                isWhitespace(ch) -> cleaned.append(' ')
                isChinese(ch) -> cleaned.append(' ').append(ch).append(' ')
                else -> cleaned.append(ch)
            }
        }
        val tokens = mutableListOf<String>()
        for (chunk in cleaned.toString().split(' ')) {
            if (chunk.isEmpty()) continue
            val current = StringBuilder()
            for (ch in chunk.lowercase()) {
                if (isPunctuation(ch)) {
                    if (current.isNotEmpty()) {
                        tokens.add(current.toString())
                        current.clear()
                    }
                    tokens.add(ch.toString())
                } else {
                    current.append(ch)
                }
            }
            if (current.isNotEmpty()) tokens.add(current.toString())
        }
        return tokens
    }

    private fun wordPiece(token: String): List<String> {
        if (token.length > MAX_INPUT_CHARS_PER_WORD) return listOf(UNK_TOKEN)
        val subTokens = mutableListOf<String>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var matched: String? = null
            while (start < end) {
                val piece = if (start > 0) "##" + token.substring(start, end) else token.substring(start, end)
                if (vocab.containsKey(piece)) {
                    matched = piece
                    break
                }
                end--
            }
            if (matched == null) return listOf(UNK_TOKEN)
            subTokens.add(matched)
            start = end
        }
        return subTokens
    }

    private fun isWhitespace(ch: Char): Boolean =
        ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || Character.getType(ch) == Character.SPACE_SEPARATOR.toInt()

    private fun isControl(ch: Char): Boolean {
        if (ch == '\t' || ch == '\n' || ch == '\r') return false
        val type = Character.getType(ch)
        return type == Character.CONTROL.toInt() ||
            type == Character.FORMAT.toInt() ||
            type == Character.PRIVATE_USE.toInt() ||
            type == Character.SURROGATE.toInt() ||
            type == Character.UNASSIGNED.toInt()
    }

    private fun isChinese(ch: Char): Boolean {
        val code = ch.code
        return code in 0x4E00..0x9FFF ||
            code in 0x3400..0x4DBF ||
            code in 0xF900..0xFAFF
    }

    private fun isPunctuation(ch: Char): Boolean {
        val code = ch.code
        if (code in 33..47 || code in 58..64 || code in 91..96 || code in 123..126) return true
        val type = Character.getType(ch)
        return type == Character.CONNECTOR_PUNCTUATION.toInt() ||
            type == Character.DASH_PUNCTUATION.toInt() ||
            type == Character.START_PUNCTUATION.toInt() ||
            type == Character.END_PUNCTUATION.toInt() ||
            type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.FINAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.OTHER_PUNCTUATION.toInt()
    }

    companion object {
        const val MAX_LENGTH = 512
        private const val MAX_INPUT_CHARS_PER_WORD = 200
        private const val CLS_TOKEN = "[CLS]"
        private const val SEP_TOKEN = "[SEP]"
        private const val UNK_TOKEN = "[UNK]"
        private const val CLS_ID = 101
        private const val SEP_ID = 102
        private const val UNK_ID = 100
    }
}
