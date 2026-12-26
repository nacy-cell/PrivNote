package com.privnote.app.core.ai

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmbeddingService @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private var engine: OnnxEmbeddingEngine? = null

    val isSupported: Boolean by lazy {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val lowRam = activityManager?.isLowRamDevice == true
        !lowRam && assetExists(MODEL_ASSET) && assetExists(VOCAB_ASSET)
    }

    suspend fun embed(texts: List<String>): List<FloatArray> = withContext(Dispatchers.Default) {
        if (texts.isEmpty()) return@withContext emptyList()
        synchronized(lock) {
            val current = ensureEngine()
            texts.map { current.embed(it) }
        }
    }

    suspend fun embedQuery(query: String): FloatArray =
        embed(listOf("$QUERY_PREFIX$query")).first()

    fun release() {
        synchronized(lock) {
            runCatching { engine?.close() }
            engine = null
        }
    }

    private fun ensureEngine(): OnnxEmbeddingEngine {
        engine?.let { return it }
        val environment = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        options.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
        val modelBytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
        val session = environment.createSession(modelBytes, options)
        val created = OnnxEmbeddingEngine(environment, session, BertTokenizer(loadVocab()))
        engine = created
        return created
    }

    private fun loadVocab(): Map<String, Int> {
        val vocab = HashMap<String, Int>(32768)
        context.assets.open(VOCAB_ASSET).bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEachIndexed { index, line -> vocab[line.trimEnd('\r')] = index }
        }
        return vocab
    }

    private fun assetExists(path: String): Boolean = runCatching {
        context.assets.open(path).close()
        true
    }.getOrDefault(false)

    companion object {
        const val MODEL_ID = "bge-small-zh-v1.5-int8"
        const val MODEL_ASSET = "ai/bge-small-zh-v1.5/model_quantized.onnx"
        const val VOCAB_ASSET = "ai/bge-small-zh-v1.5/vocab.txt"
        const val QUERY_PREFIX = "为这个句子生成表示以用于检索相关文章："
    }
}
