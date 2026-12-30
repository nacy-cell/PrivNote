package com.privnote.app.core.ai

import com.privnote.app.core.data.ChunkDao
import com.privnote.app.core.data.ChunkEntity
import com.privnote.app.core.data.FileNoteStore
import com.privnote.app.core.data.NoteDao
import com.privnote.app.core.model.Note
import com.privnote.app.core.model.NoteText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class SemanticHit(
    val noteId: String,
    val chunk: ChunkEntity,
    val score: Float,
)

@Singleton
class SemanticIndexManager @Inject constructor(
    private val store: FileNoteStore,
    private val noteDao: NoteDao,
    private val chunkDao: ChunkDao,
    private val embeddingService: EmbeddingService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<String>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (first in queue) {
                val ids = mutableSetOf(first)
                delay(1_500)
                while (ids.size < 64) {
                    val extra = queue.tryReceive().getOrNull() ?: break
                    ids.add(extra)
                }
                for (id in ids) {
                    runCatching { indexNoteId(id) }
                }
            }
        }
    }

    fun isAvailable(): Boolean = embeddingService.isSupported

    fun requestIndex(noteId: String) {
        queue.trySend(noteId)
    }

    fun requestRemove(noteId: String) {
        scope.launch {
            runCatching { chunkDao.deleteByNote(noteId) }
        }
    }

    suspend fun rebuildAll() = withContext(Dispatchers.IO) {
        if (!embeddingService.isSupported) return@withContext
        chunkDao.clear()
        syncAll()
    }

    suspend fun syncAll() = withContext(Dispatchers.IO) {
        if (!embeddingService.isSupported) return@withContext
        val notes = store.scan()
        val currentIds = notes.map { it.meta.id }.toSet()
        val indexedIds = chunkDao.getAllNoteIds()
        (indexedIds - currentIds).forEach { chunkDao.deleteByNote(it) }
        for (note in notes) {
            runCatching { indexNoteIfChanged(note) }
        }
    }

    suspend fun search(query: String, limit: Int = 20): List<SemanticHit> = withContext(Dispatchers.Default) {
        if (!embeddingService.isSupported || query.isBlank()) return@withContext emptyList()
        val queryVector = VectorCodec.encode(embeddingService.embedQuery(query))
        val chunks = chunkDao.getAll().filter { it.modelId == EmbeddingService.MODEL_ID }
        if (chunks.isEmpty()) return@withContext emptyList()
        chunks.asSequence()
            .map { SemanticHit(it.noteId, it, VectorCodec.similarity(queryVector, it.vector)) }
            .sortedByDescending { it.score }
            .distinctBy { it.noteId }
            .take(limit)
            .toList()
    }

    private suspend fun indexNoteId(noteId: String) {
        val entity = noteDao.getById(noteId) ?: return
        val note = store.read(entity.relPath) ?: return
        indexNoteIfChanged(note)
    }

    private suspend fun indexNoteIfChanged(note: Note) {
        val chunks = NoteChunker.split(note.content)
        if (chunks.isEmpty()) {
            chunkDao.deleteByNote(note.meta.id)
            return
        }
        val hashes = chunks.map { NoteText.hash(it.embedText) }
        val existing = chunkDao.getByNote(note.meta.id)
        val upToDate = existing.size == chunks.size &&
            existing.all { it.modelId == EmbeddingService.MODEL_ID } &&
            existing.indices.all { existing[it].textHash == hashes[it] && existing[it].ordinal == it }
        if (upToDate) return
        val cachedByHash = existing
            .filter { it.modelId == EmbeddingService.MODEL_ID }
            .associateBy { it.textHash }
        val missing = hashes.distinct().filter { it !in cachedByHash }
        val firstTextByHash = chunks.indices.associate { hashes[it] to chunks[it].embedText }
        val vectorByHash = mutableMapOf<String, ByteArray>()
        if (missing.isNotEmpty()) {
            val texts = missing.map { firstTextByHash.getValue(it) }
            val vectors = embeddingService.embed(texts)
            missing.zip(vectors).forEach { (hash, vector) -> vectorByHash[hash] = VectorCodec.encode(vector) }
        }
        val entities = chunks.mapIndexed { ordinal, chunk ->
            val hash = hashes[ordinal]
            ChunkEntity(
                id = "${note.meta.id}:$ordinal",
                noteId = note.meta.id,
                ordinal = ordinal,
                headingPath = chunk.headingPath,
                startLine = chunk.startLine,
                endLine = chunk.endLine,
                text = chunk.text,
                textHash = hash,
                vector = cachedByHash[hash]?.vector ?: vectorByHash.getValue(hash),
                modelId = EmbeddingService.MODEL_ID,
            )
        }
        chunkDao.deleteByNote(note.meta.id)
        chunkDao.upsertAll(entities)
    }
}
