package peach.host

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Whoever answers the agent's question about a page. */
fun interface Model {
    suspend fun ask(rules: String, prompt: String): String
}

/** A model that runs on this phone and answers the way llama.cpp's server does. */
class LocalModel(private val address: String, private val timed: (JsonObject) -> Unit = {}) : Model {
    override suspend fun ask(rules: String, prompt: String): String = withContext(Dispatchers.IO) {
        val asked = buildJsonObject {
            put("temperature", 0)
            put("max_tokens", 1024)
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", rules) }
                addJsonObject { put("role", "user"); put("content", prompt) }
            }
        }
        val answer = try {
            val line = URL("$address/chat/completions").openConnection() as HttpURLConnection
            line.connectTimeout = 5_000
            line.readTimeout = 10 * 60_000
            line.requestMethod = "POST"
            line.doOutput = true
            line.setRequestProperty("Content-Type", "application/json")
            line.outputStream.use { it.write(asked.toString().toByteArray()) }
            if (line.responseCode != 200) throw IOException("HTTP ${line.responseCode}")
            line.inputStream.bufferedReader().use { it.readText() }
        } catch (error: IOException) {
            throw IOException("No model answers at $address: ${error.message}")
        }
        val said = Json.parseToJsonElement(answer).jsonObject
        (said["timings"] as? JsonObject)?.let(timed)
        val first = (said["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        val text = (first?.get("message") as? JsonObject)?.get("content") as? JsonPrimitive
        text?.takeIf { it.isString }?.content ?: throw IOException("The model's answer held no text.")
    }
}
