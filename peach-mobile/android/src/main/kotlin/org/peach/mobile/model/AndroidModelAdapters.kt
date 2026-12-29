package org.peach.mobile.model

import com.google.ai.edge.litertlm.*
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import peach.agent.*

/**
 * Presence-gated on-device LiteRT-LM adapter. [isAvailable] is `true` ONLY when [modelFile] is a
 * real readable non-empty file on device; never fabricates on-device execution when missing.
 */
class LiteRtLmAdapter(private val modelFile: File, private val cacheDir: File) : LocalModelAdapter, AutoCloseable {
    override val modelName: String get() = "litertlm:${modelFile.name}"
    override val supportsVision: Boolean = false
    @Volatile private var engine: Engine? = null
    @Volatile private var closed = false
    private val lock = Any()

    override fun isAvailable(): Boolean = !closed && modelFile.isFile && modelFile.canRead() && modelFile.length() > 0L

    @OptIn(ExperimentalApi::class)
    override fun complete(request: ModelRequest): String = synchronized(lock) {
        if (!isAvailable()) throw IOException("No readable LiteRT-LM model file at ${modelFile.path}")
        val activeEngine = engine ?: run {
            cacheDir.mkdirs()
            val hasSpace = cacheDir.usableSpace > modelFile.length() + 1_500_000_000L
            Engine(EngineConfig(modelFile.path, Backend.GPU(), maxNumTokens = 4096, cacheDir = if (hasSpace) cacheDir.path else ":nocache"))
                .also { it.initialize(); engine = it }
        }
        val sys = request.messages.filter { it.role == ModelRole.SYSTEM }.joinToString("\n\n") { it.content }
        val user = request.messages.filter { it.role != ModelRole.SYSTEM }.joinToString("\n\n") { "${it.role.name}: ${it.content}" }
        val conv = activeEngine.createConversation(ConversationConfig(Contents.of(sys), samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0)))
        try {
            val reply = conv.sendMessage(user, mapOf("enable_thinking" to false), maxOutputToken = request.maxOutputTokens.coerceIn(128, 1024))
            reply.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
        } finally { conv.close() }
    }

    override fun close() = synchronized(lock) { closed = true; engine?.close(); engine = null }

    companion object {
        private val EXTENSIONS = setOf("litertlm", "task")
        fun discoverInstalledModel(searchDirs: List<File>): File? = searchDirs
            .filter { it.isDirectory && it.canRead() }
            .flatMap { it.listFiles().orEmpty().toList() }
            .firstOrNull { it.isFile && it.canRead() && it.length() > 0L && it.extension.lowercase() in EXTENSIONS }
    }
}

/** Standard JDK [HttpURLConnection] transport powering frozen [RemoteModelBackend] (OpenAI, Gemini, Anthropic). */
class HttpRemoteTransport(private val connectTimeoutMs: Int = 10_000, private val readTimeoutMs: Int = 60_000) : RemoteModelTransport {
    override fun postJson(endpointUrl: String, headers: Map<String, String>, bodyJson: String): String {
        val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs; readTimeout = readTimeoutMs; requestMethod = "POST"; doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Remote provider HTTP $code: ${body.take(300)}")
            body
        } finally { conn.disconnect() }
    }
}

/** Deterministic replay adapter strictly for offline CI and instrumentation tests. */
class ReplayModelAdapter(override val modelName: String = "replay-test", private val responder: (ModelRequest) -> String) : LocalModelAdapter {
    override val supportsVision: Boolean = false
    override fun isAvailable(): Boolean = true
    override fun complete(request: ModelRequest): String = responder(request)
}

/** Assembles [ModelRouter] from real presence-gated local files and owner-authorized remote endpoints. */
object ModelRouterFactory {
    fun build(
        localModelFile: File?, cacheDir: File, remoteConfig: RemoteBackendConfig?,
        consent: RemoteEgressConsent, transport: RemoteModelTransport = HttpRemoteTransport(),
    ): ModelRouter {
        val local = localModelFile?.takeIf { it.isFile && it.canRead() && it.length() > 0L }?.let { LocalModelBackend(LiteRtLmAdapter(it, cacheDir)) }
        val remote = remoteConfig?.let { RemoteModelBackend(it, consent, transport) }
        val policy = when {
            local != null && remote != null && consent.granted -> RoutingPolicy.Hybrid()
            local != null -> RoutingPolicy.LocalOnly
            else -> RoutingPolicy.RemoteOnly
        }
        return ModelRouter(policy = policy, local = local, remote = remote, consent = consent)
    }
}
