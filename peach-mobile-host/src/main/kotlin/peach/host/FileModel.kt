package peach.host

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A model file that this app runs by itself on the phone's graphics chip. It holds about 3 GB until it is closed. */
class FileModel(private val file: File, private val scratch: File, private val timed: (JsonObject) -> Unit = {}) : Model, AutoCloseable {
    private val turn = Mutex()
    private var engine: Engine? = null
    private var closed = false

    /** Get ready while the first page is still loading. A failure is told when the model is asked. */
    fun warmUp(scope: CoroutineScope) = scope.launch { runCatching { turn.withLock { ready() } } }

    @OptIn(ExperimentalApi::class)
    private suspend fun ready(): Engine = engine ?: withContext(Dispatchers.IO) {
        if (closed) throw IOException("The model was closed.")
        if (!file.canRead()) throw IOException("There is no model that this app can read at $file")
        val began = System.nanoTime()
        ExperimentalFlags.enableBenchmark = true
        // What it prepares is as big as the model. It is only kept where there is room for it.
        val room = scratch.usableSpace > file.length() + SPARE
        val made = Engine(EngineConfig(file.path, Backend.GPU(), maxNumTokens = WINDOW, cacheDir = if (room) scratch.path else ":nocache"))
        try {
            made.initialize()
        } catch (error: Exception) {
            throw IOException("The model at $file did not start: ${error.message}")
        }
        timed(buildJsonObject { put("ready_ms", (System.nanoTime() - began) / 1_000_000); put("kept", room) })
        made.also { engine = it }
    }

    @OptIn(ExperimentalApi::class)
    override suspend fun ask(rules: String, prompt: String): String = turn.withLock {
        val talk = ready().createConversation(
            ConversationConfig(Contents.of(rules), samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0)),
        )
        try {
            coroutineScope {
                val began = System.nanoTime()
                val said = async(Dispatchers.IO) {
                    runCatching { talk.sendMessage(prompt, mapOf("enable_thinking" to false), maxOutputToken = LONGEST) }
                }
                try {
                    val message = said.await().getOrElse { throw IOException("The model stopped: ${it.message}") }
                    val spent = talk.getBenchmarkInfo()
                    timed(buildJsonObject {
                        put("ms", (System.nanoTime() - began) / 1_000_000)
                        put("read", spent.lastPrefillTokenCount); put("read_per_second", spent.lastPrefillTokensPerSecond)
                        put("wrote", spent.lastDecodeTokenCount); put("wrote_per_second", spent.lastDecodeTokensPerSecond)
                    })
                    message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                } catch (stopped: CancellationException) {
                    talk.cancelProcess()
                    withContext(NonCancellable) { said.join() }
                    throw stopped
                }
            }
        } finally {
            talk.close()
        }
    }

    /** Give the memory back. A question that is still being answered is ended by its own job first. */
    override fun close() {
        closed = true
        CoroutineScope(Dispatchers.IO).launch { turn.withLock { engine?.close(); engine = null } }
    }

    private companion object {
        const val WINDOW = 4096
        const val LONGEST = 1024
        const val SPARE = 2_000_000_000L
    }
}
