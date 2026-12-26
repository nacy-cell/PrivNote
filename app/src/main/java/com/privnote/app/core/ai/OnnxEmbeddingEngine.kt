package com.privnote.app.core.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.LongBuffer
import kotlin.math.sqrt

class OnnxEmbeddingEngine(
    private val environment: OrtEnvironment,
    private val session: OrtSession,
    private val tokenizer: BertTokenizer,
) : AutoCloseable {
    private val inputNames: Set<String> = session.inputNames

    override fun close() {
        session.close()
    }

    fun embed(text: String): FloatArray {
        val encoded = tokenizer.encode(text)
        val shape = longArrayOf(1L, encoded.inputIds.size.toLong())
        val tensors = mutableListOf<OnnxTensor>()
        val inputs = mutableMapOf<String, OnnxTensor>()
        try {
            fun put(name: String, values: LongArray) {
                if (name in inputNames) {
                    val tensor = OnnxTensor.createTensor(environment, LongBuffer.wrap(values), shape)
                    tensors.add(tensor)
                    inputs[name] = tensor
                }
            }
            put("input_ids", encoded.inputIds)
            put("attention_mask", encoded.attentionMask)
            put("token_type_ids", LongArray(encoded.inputIds.size))
            session.run(inputs).use { result ->
                val output = result.get(0) as OnnxTensor
                val dimension = output.info.shape.last().toInt()
                val vector = FloatArray(dimension)
                val buffer = output.floatBuffer
                buffer.position(0)
                buffer.get(vector)
                normalize(vector)
                return vector
            }
        } finally {
            tensors.forEach { it.close() }
        }
    }

    private fun normalize(vector: FloatArray) {
        var sum = 0f
        for (value in vector) sum += value * value
        val norm = sqrt(sum)
        if (norm > 0f) {
            for (index in vector.indices) vector[index] /= norm
        }
    }
}
