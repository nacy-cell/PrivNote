package com.privnote.app.core.ai

import kotlin.math.roundToInt

object VectorCodec {
    const val SCALE = 127f

    fun encode(vector: FloatArray): ByteArray = ByteArray(vector.size) { index ->
        (vector[index] * SCALE).roundToInt().coerceIn(-127, 127).toByte()
    }

    fun dot(a: ByteArray, b: ByteArray): Int {
        val size = minOf(a.size, b.size)
        var sum = 0
        for (index in 0 until size) sum += a[index] * b[index]
        return sum
    }

    fun similarity(a: ByteArray, b: ByteArray): Float = dot(a, b) / (SCALE * SCALE)
}
