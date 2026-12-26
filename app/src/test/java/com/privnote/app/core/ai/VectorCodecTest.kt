package com.privnote.app.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VectorCodecTest {
    @Test
    fun encodeQuantizesToSignedBytes() {
        val encoded = VectorCodec.encode(floatArrayOf(1f, -1f, 0f, 0.5f))
        assertEquals(127.toByte(), encoded[0])
        assertEquals((-127).toByte(), encoded[1])
        assertEquals(0.toByte(), encoded[2])
        assertEquals(64.toByte(), encoded[3])
    }

    @Test
    fun similarityIsNearOneForIdenticalUnitVectors() {
        val encoded = VectorCodec.encode(floatArrayOf(0.70710678f, -0.70710678f))
        assertEquals(1f, VectorCodec.similarity(encoded, encoded), 0.01f)
    }

    @Test
    fun similarityOfOppositeVectorsIsNegative() {
        val a = VectorCodec.encode(floatArrayOf(0.6f, 0.8f))
        val b = VectorCodec.encode(floatArrayOf(-0.6f, -0.8f))
        assertTrue(abs(VectorCodec.similarity(a, b) + 1f) < 0.01f)
    }
}
