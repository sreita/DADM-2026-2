package co.edu.unal.reto12

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.ZoneId

/** One turn of the conversation, as Gemini expects it ("user" or "model"). */
data class Turno(val role: String, val text: String) {
    companion object {
        const val USER = "user"
        const val MODEL = "model"
    }
}

class GeminiException(message: String, val retryable: Boolean = true) : Exception(message)

/** Builds the JSON bodies and reads the JSON answers of the Gemini API (pure, unit tested). */
object GeminiJson {
    /** [thinkingLevel] ("low"...) makes thinking models start writing sooner; null = model default. */
    fun request(system: String, turnos: List<Turno>, temperature: Double = 0.8, thinkingLevel: String? = null): String {
        val contents = JSONArray()
        turnos.forEach { t ->
            contents.put(
                JSONObject()
                    .put("role", t.role)
                    .put("parts", JSONArray().put(JSONObject().put("text", t.text)))
            )
        }
        return JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject().put("temperature", temperature).apply {
                    if (thinkingLevel != null) put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
                }
            )
            .toString()
    }

    /** Text of one streamed chunk (thought parts are skipped). */
    fun chunkText(json: String): String {
        val o = JSONObject(json)
        val candidates = o.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                if (!p.optBoolean("thought", false)) append(p.optString("text", ""))
            }
        }
    }

    /** Why the answer stopped, when it is not a normal stop. */
    fun blockReason(json: String): String? {
        val o = JSONObject(json)
        o.optJSONObject("promptFeedback")?.optString("blockReason", "")?.takeIf { it.isNotEmpty() }?.let { return it }
        val c = o.optJSONArray("candidates")?.optJSONObject(0) ?: return null
        val reason = c.optString("finishReason", "")
        return reason.takeIf { it in setOf("SAFETY", "RECITATION", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII") }
    }

    /** finishReason of the chunk ("STOP", "MAX_TOKENS"...) or null while it is still going. */
    fun finishReason(json: String): String? =
        JSONObject(json).optJSONArray("candidates")?.optJSONObject(0)?.optString("finishReason", "")?.ifEmpty { null }

    fun errorMessage(json: String): String? = try {
        JSONObject(json).optJSONObject("error")?.optString("message", "")?.ifEmpty { null }
    } catch (e: Exception) {
        null
    }
}

/**
 * Client of the Gemini REST API (Google AI Studio). Answers are streamed with
 * Server-Sent Events so the text appears while it is generated.
 */
object GeminiClient {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models/"

    /**
     * Tried in order. The free tier gives each model its own small daily quota (~20 requests),
     * so having many models multiplies the free answers per day.
     */
    private val MODELS = listOf(
        "gemini-3.8-flash", "gemini-3.7-flash", "gemini-3.6-flash", "gemini-3.5-flash", "gemini-flash-latest",
        "gemini-3.5-flash-lite", "gemini-flash-lite-latest", "gemini-3.1-flash-lite", "gemini-2.5-flash-lite"
    )

    /** Models that do not exist (404) or used up today's free quota: skipped until the quota resets. */
    private val skipped: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    /** Models that rejected the thinkingConfig field (they get the plain request). */
    private val noThinking: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    private const val THINKING = "low"

    /** Saves [skipped] for the day, so reopening the app does not try the used-up models again. */
    private var prefs: SharedPreferences? = null

    @Volatile
    private var skippedDay = ""

    /** Model that answered last (tried first next time). */
    @Volatile
    var model: String = MODELS[0]
        private set

    val apiKey: String get() = BuildConfig.GEMINI_API_KEY
    val hasKey get() = apiKey.isNotBlank()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("gemini_prefs", Context.MODE_PRIVATE)
        prefs = p
        skippedDay = p.getString("skipped_day", "").orEmpty()
        if (skippedDay == today()) skipped += p.getStringSet("skipped", emptySet()).orEmpty()
        noThinking += p.getStringSet("no_thinking", emptySet()).orEmpty()
        p.getString("last_model", null)?.takeIf { it in MODELS }?.let { model = it }
    }

    /** The free quota resets at midnight Pacific time. */
    private fun today(): String = LocalDate.now(ZoneId.of("America/Los_Angeles")).toString()

    private fun skip(name: String) {
        val day = today()
        if (day != skippedDay) {
            skipped.clear()
            skippedDay = day
        }
        skipped += name
        prefs?.edit()?.putString("skipped_day", day)?.putStringSet("skipped", HashSet(skipped))?.apply()
    }

    /** Last model that worked first, then the usual order; used-up models are left out. */
    private fun candidates(): List<String> {
        if (skippedDay != today()) skipped.clear()
        return (listOf(model) + MODELS).distinct().filter { it !in skipped }
    }

    fun stream(system: String, turnos: List<Turno>): Flow<String> = flow {
        if (!hasKey) throw GeminiException("Falta la API key de Gemini (GEMINI_API_KEY en local.properties)", false)
        var round = 0
        var candidates = candidates()
        var index = 0
        while (true) {
            if (index > candidates.lastIndex) {
                candidates = candidates()
                if (candidates.isEmpty()) {
                    throw GeminiException("Se acabó la cuota gratis de Gemini por hoy, vuelve mañana 🙏", false)
                }
                if (round >= 2) throw GeminiException("Gemini está saturado en este momento, intenta en un rato")
                round++ // every model is busy: wait a bit and go through the list again
                delay(1500L * round)
                index = 0
            }
            val name = candidates[index]
            val thinking = if (name in noThinking) null else THINKING
            val body = GeminiJson.request(system, turnos, thinkingLevel = thinking)
            val conn = (URL("$BASE$name:streamGenerateContent?alt=sse").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            try {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code == 404 || code == 429 || code in 500..599) {
                    val raw = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    // gone, or today's free quota is used up: do not try it again today
                    if (code == 404 || (code == 429 && raw.contains("PerDay"))) skip(name)
                    index++ // busy or out of quota: try the next model
                    continue
                }
                if (code !in 200..299) {
                    val detail = conn.errorStream?.bufferedReader()?.use { it.readText() }?.let(GeminiJson::errorMessage)
                    if (code == 400 && thinking != null && detail?.contains("API key", ignoreCase = true) != true) {
                        // this model does not accept thinkingConfig: ask it again without it
                        noThinking += name
                        prefs?.edit()?.putStringSet("no_thinking", HashSet(noThinking))?.apply()
                        continue
                    }
                    throw httpError(code, detail)
                }
                if (model != name) prefs?.edit()?.putString("last_model", name)?.apply()
                model = name
                var any = false
                var finish: String? = null
                conn.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (line in lines) {
                        currentCoroutineContext().ensureActive()
                        if (!line.startsWith("data:")) continue
                        val json = line.removePrefix("data:").trim()
                        if (json.isEmpty()) continue
                        GeminiJson.blockReason(json)?.let {
                            throw GeminiException("La IA no quiso responder eso (bloqueo: $it)", false)
                        }
                        GeminiJson.finishReason(json)?.let { finish = it }
                        val text = GeminiJson.chunkText(json)
                        if (text.isNotEmpty()) {
                            any = true
                            emit(text)
                        }
                    }
                }
                if (!any) throw GeminiException("La IA respondió vacío, intenta otra vez")
                when (finish) {
                    null -> throw GeminiException("la conexión se cerró antes de terminar")
                    "MAX_TOKENS" -> emit("\n\n_(La respuesta quedó muy larga y se cortó: escribe \"continúa\".)_")
                }
                return@flow
            } catch (e: UnknownHostException) {
                throw GeminiException("Sin conexión a internet")
            } catch (e: SocketTimeoutException) {
                throw GeminiException("Gemini tardó demasiado en responder")
            } catch (e: GeminiException) {
                throw e
            } catch (e: IOException) {
                throw GeminiException("Error de red: ${e.message ?: "desconocido"}")
            } finally {
                conn.disconnect()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun httpError(code: Int, detail: String?): GeminiException = when (code) {
        400 -> if (detail?.contains("API key", ignoreCase = true) == true)
            GeminiException("La API key de Gemini no es válida", false)
        else GeminiException("Gemini rechazó la petición: ${detail ?: code}", false)
        401, 403 -> GeminiException("La API key no tiene permiso para usar Gemini ($code)", false)
        429 -> GeminiException("Se acabó la cuota gratis por ahora, espera un minuto")
        in 500..599 -> GeminiException("Gemini está saturado (error $code), intenta de nuevo")
        else -> GeminiException("Error $code de Gemini" + (detail?.let { ": $it" } ?: ""))
    }
}
