package co.edu.unal.reto12

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A message on screen. [lugares] = places of the list the answer talks about. */
data class Mensaje(
    val id: Long,
    val role: String,
    val text: String,
    val streaming: Boolean = false,
    val error: Boolean = false,
    /** The answer started but did not finish: it can be asked again. */
    val cortado: Boolean = false,
    val lugares: List<Lugar> = emptyList()
)

/** Conversation with Gemini about a search, a place or a plan. */
class ChatViewModel : ViewModel() {
    var contexto by mutableStateOf<ChatContexto?>(null); private set
    var mensajes by mutableStateOf<List<Mensaje>>(emptyList()); private set
    var enviando by mutableStateOf(false); private set
    val abierto get() = contexto != null

    private var job: Job? = null
    private var nextId = 0L

    fun abrir(ctx: ChatContexto, primerMensaje: String? = null) {
        job?.cancel()
        contexto = ctx
        mensajes = emptyList()
        enviando = false
        if (primerMensaje != null) enviar(primerMensaje)
    }

    fun cerrar() {
        job?.cancel()
        contexto = null
        enviando = false
    }

    fun enviar(texto: String) {
        val ctx = contexto ?: return
        val t = texto.trim()
        if (t.isEmpty() || enviando) return
        // failed answers are not sent back to the model
        val historia = mensajes.filter { !it.error && !it.cortado }
        mensajes = historia + Mensaje(nextId++, Turno.USER, t)
        responder(ctx)
    }

    /** Asks again for the last user message (after an error). */
    fun reintentar() {
        val ctx = contexto ?: return
        if (enviando) return
        mensajes = mensajes.filter { !it.error && !it.cortado }
        if (mensajes.lastOrNull()?.role == Turno.USER) responder(ctx)
    }

    fun detener() {
        job?.cancel()
    }

    private fun responder(ctx: ChatContexto) {
        val turnos = mensajes.map { Turno(it.role, it.text) }
        val id = nextId++
        mensajes = mensajes + Mensaje(id, Turno.MODEL, "", streaming = true)
        enviando = true
        job = viewModelScope.launch {
            val sb = StringBuilder()
            try {
                var intento = 0
                while (true) {
                    try {
                        GeminiClient.stream(ctx.system, turnos).collect { chunk ->
                            sb.append(chunk)
                            update(id) { it.copy(text = sb.toString()) }
                        }
                        break
                    } catch (e: GeminiException) {
                        // Google sometimes drops the answer halfway when it is busy: ask again quietly
                        if (sb.isEmpty() || !e.retryable || intento >= 2) throw e
                        intento++
                        sb.clear()
                        update(id) { it.copy(text = "") }
                        delay(1500)
                    }
                }
                update(id) { it.copy(streaming = false, lugares = Prompts.mencionados(sb.toString(), ctx.lugares)) }
            } catch (e: CancellationException) {
                update(id) {
                    if (sb.isEmpty()) it.copy(text = "_(detenido)_", streaming = false, error = true)
                    else it.copy(text = sb.toString() + " …", streaming = false)
                }
                throw e
            } catch (e: GeminiException) {
                update(id) {
                    if (sb.isEmpty()) it.copy(text = e.message ?: "Error", streaming = false, error = true)
                    else it.copy(text = sb.toString() + " …\n\n_(se cortó: ${e.message})_", streaming = false, cortado = true)
                }
            } finally {
                // an old, cancelled answer must not unlock a newer one
                if (job == coroutineContext[Job]) enviando = false
            }
        }
    }

    private fun update(id: Long, change: (Mensaje) -> Mensaje) {
        mensajes = mensajes.map { if (it.id == id) change(it) else it }
    }
}
