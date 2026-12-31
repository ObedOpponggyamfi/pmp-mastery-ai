package com.pmpmastery.ai.ai_engine

import android.content.Context
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Optional. Runs an open-weight model file (.litertlm) that the learner downloads and adds themselves.
 * It runs entirely on the phone. The app has no network permission, so nothing here can cost money or send data out.
 */
class LocalModel(private val c: Context) {
    private val dir get() = File(c.filesDir, "model").apply { mkdirs() }
    val file: File? get() = dir.listFiles()?.firstOrNull { it.name.endsWith(".litertlm") }
    private val lock = Mutex(); private var engine: Engine? = null; private var loaded: String? = null

    /** The runtime ships for 64-bit phones only. */
    val supported: Boolean get() = Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" || it == "x86_64" }
    val memoryGb: Double get() { val m = android.app.ActivityManager.MemoryInfo(); (c.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(m); return m.totalMem / 1e9 }

    suspend fun add(name: String, input: InputStream, size: Long, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        require(name.endsWith(".litertlm")) { "Choose a file ending in .litertlm" }
        require(size <= 0 || dir.usableSpace > size + 200_000_000) { "Not enough free space on this phone" }
        val part = File(dir, "incoming.part"); part.delete()
        try {
            input.use { i -> part.outputStream().use { o -> val b = ByteArray(1 shl 20); var t = 0L; while (true) { val n = i.read(b); if (n < 0) break; o.write(b, 0, n); t += n; if (size > 0) progress(t.toFloat() / size) } } }
            val head = part.inputStream().use { s -> ByteArray(8).also { s.read(it) } }
            require(String(head, Charsets.ISO_8859_1) == "LITERTLM") { "This file is not a LiteRT-LM model" }
            remove(); part.renameTo(File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_")))
        } finally { part.delete() }
    }
    suspend fun remove() = lock.withLock { withContext(Dispatchers.IO) { close(); dir.listFiles()?.filter { it.name.endsWith(".litertlm") }?.forEach { it.delete() } } }
    private fun close() { runCatching { engine?.close() }; engine = null; loaded = null }

    /** Streams the reply piece by piece. Throws with a plain message when the model cannot run. */
    fun reply(system: String, prompt: String): Flow<String> = flow {
        val f = file ?: throw IllegalStateException("No model has been added")
        lock.withLock {
            if (loaded != f.name) { close(); engine = try { Engine(EngineConfig(modelPath = f.path, backend = Backend.CPU(), cacheDir = c.cacheDir.path)).also { it.initialize() } } catch (e: Throwable) { throw IllegalStateException("The model could not start on this phone. It may need more memory.", e) }; loaded = f.name }
            engine!!.createConversation(ConversationConfig(systemInstruction = com.google.ai.edge.litertlm.Contents.of(system), samplerConfig = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.4))).use { talk -> talk.sendMessageAsync(prompt).collect { emit(it.toString()) } }
        }
    }.flowOn(Dispatchers.Default)
}
