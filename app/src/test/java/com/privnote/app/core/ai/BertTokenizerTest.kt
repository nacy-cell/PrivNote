package com.privnote.app.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BertTokenizerTest {
    private val vocab: Map<String, Int> by lazy {
        File("src/main/assets/ai/bge-small-zh-v1.5/vocab.txt")
            .readLines()
            .withIndex()
            .associate { (index, line) -> line to index }
    }

    private fun tokenizer() = BertTokenizer(vocab)

    private fun id(token: String): Long = vocab.getValue(token).toLong()

    @Test
    fun encodesChineseCharactersWithSpecialTokens() {
        val encoded = tokenizer().encode("面试准备")
        assertEquals(
            listOf(id("[CLS]"), id("面"), id("试"), id("准"), id("备"), id("[SEP]")),
            encoded.inputIds.toList(),
        )
        assertEquals(encoded.inputIds.size, encoded.attentionMask.size)
        assertTrue(encoded.attentionMask.all { it == 1L })
    }

    @Test
    fun lowercasesLatinWords() {
        val encoded = tokenizer().encode("Hello the")
        val pieces = encoded.inputIds.drop(1).dropLast(1).map { vocab.entries.first { entry -> entry.value == it.toInt() }.key }
        assertEquals(listOf("hello", "the"), pieces)
    }

    @Test
    fun truncatesToMaxLength() {
        val encoded = tokenizer().encode("测".repeat(600))
        assertEquals(BertTokenizer.MAX_LENGTH, encoded.inputIds.size)
        assertEquals(id("[SEP]"), encoded.inputIds.last())
    }

    @Test
    fun handlesEmptyText() {
        val encoded = tokenizer().encode("")
        assertEquals(listOf(id("[CLS]"), id("[SEP]")), encoded.inputIds.toList())
    }

    @Test
    fun splitsPunctuation() {
        val encoded = tokenizer().encode("面，试？")
        assertEquals(
            listOf(id("[CLS]"), id("面"), id("，"), id("试"), id("？"), id("[SEP]")),
            encoded.inputIds.toList(),
        )
    }
}
