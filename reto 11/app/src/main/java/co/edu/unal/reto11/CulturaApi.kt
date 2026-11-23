package co.edu.unal.reto11

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class ServiceException(message: String) : Exception(message)

/** Client of the datos.gov.co web service (plain HttpURLConnection + org.json). */
object CulturaApi {
    private const val TIMEOUT_MS = 20_000

    /** URL of the last search, shown in the app so the user sees what was sent. */
    @Volatile
    var lastUrl: String = ""
        private set

    suspend fun lugares(c: Consulta, offset: Int): List<Lugar> {
        val url = Soql.url(Soql.lugares(c, offset))
        if (offset == 0) lastUrl = url
        return CulturaParser.lugares(get(url))
    }

    suspend fun total(c: Consulta): Int = CulturaParser.total(get(Soql.url(Soql.total(c))))

    suspend fun departamentos(): List<Faceta> =
        CulturaParser.facetas(get(Soql.url(Soql.faceta(Dataset.COL_DEPTO))), Dataset.COL_DEPTO)

    suspend fun municipios(departamento: String): List<Faceta> = CulturaParser.facetas(
        get(Soql.url(Soql.faceta(Dataset.COL_MUNI, Consulta(departamento = departamento)))),
        Dataset.COL_MUNI
    )

    suspend fun tipos(): List<Faceta> = CulturaParser.facetas(
        get(Soql.url(Soql.faceta(Dataset.COL_TYPE, byCount = true))),
        Dataset.COL_TYPE
    )

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Reto11-DADM-Android")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = CulturaParser.errorMessage(body)
                throw ServiceException(
                    when (code) {
                        429 -> "El servicio está recibiendo muchas consultas, intenta en unos segundos"
                        in 500..599 -> "datos.gov.co no está respondiendo (error $code)"
                        else -> "El servicio rechazó la consulta (error $code)" + (detail?.let { ": $it" } ?: "")
                    }
                )
            }
            body
        } catch (e: UnknownHostException) {
            throw ServiceException("Sin conexión a internet")
        } catch (e: SocketTimeoutException) {
            throw ServiceException("datos.gov.co tardó demasiado en responder")
        } catch (e: ServiceException) {
            throw e
        } catch (e: IOException) {
            throw ServiceException("Error de red: ${e.message ?: "desconocido"}")
        } finally {
            conn.disconnect()
        }
    }
}
