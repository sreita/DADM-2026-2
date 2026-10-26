package co.edu.unal.reto9

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** Small HTTP client for the free OpenStreetMap services: Overpass (places) and Nominatim (addresses). */
object OsmApi {
    // OSM services ask every app to identify itself
    private const val USER_AGENT = "Reto9-DADM-UNAL/1.0 (Android; co.edu.unal.reto9)"

    // Public Overpass servers; if one is busy the next one is tried
    private val OVERPASS_SERVERS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )

    private const val NOMINATIM = "https://nominatim.openstreetmap.org"

    suspend fun nearbyPlaces(center: GeoPos, radiusM: Int, categories: Set<PlaceCategory>): List<Place> =
        withContext(Dispatchers.IO) {
            if (categories.isEmpty()) return@withContext emptyList()
            val body = "data=" + URLEncoder.encode(Overpass.buildQuery(center, radiusM, categories), "UTF-8")
            // The public servers are often busy: go around them twice, waiting a bit more each time
            var lastError: IOException? = null
            repeat(2) { round ->
                for (server in OVERPASS_SERVERS) {
                    try {
                        val json = request(server, body)
                        return@withContext Overpass.parse(json, center, radiusM, categories)
                    } catch (e: IOException) {
                        lastError = e
                    } catch (e: JSONException) {
                        // a busy server may answer 200 with an HTML error page
                        lastError = IOException(e)
                    }
                }
                delay(2_000L * (round + 1))
            }
            throw lastError ?: IOException("Sin servidores")
        }

    /** Address (or place name) -> coordinates, or null when nothing was found. */
    suspend fun geocode(query: String): Pair<GeoPos, String>? = withContext(Dispatchers.IO) {
        val url = "$NOMINATIM/search?format=jsonv2&limit=1&accept-language=es&q=" +
            URLEncoder.encode(query, "UTF-8")
        val results = JSONArray(request(url))
        if (results.length() == 0) return@withContext null
        val first = results.getJSONObject(0)
        GeoPos(first.getString("lat").toDouble(), first.getString("lon").toDouble()) to
            shortAddress(first.optString("display_name"))
    }

    /** Coordinates -> a short readable address ("Calle 26, Teusaquillo, Bogotá"). */
    suspend fun reverse(pos: GeoPos): String? = withContext(Dispatchers.IO) {
        val url = String.format(
            Locale.US, "%s/reverse?format=jsonv2&zoom=18&accept-language=es&lat=%.6f&lon=%.6f",
            NOMINATIM, pos.lat, pos.lon
        )
        JSONObject(request(url)).optString("display_name").takeIf { it.isNotBlank() }?.let(::shortAddress)
    }

    /** Keeps the first three parts of a long Nominatim display name. */
    fun shortAddress(displayName: String): String =
        displayName.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(3).joinToString(", ")

    private fun request(url: String, postBody: String? = null): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json")
            if (postBody != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                connection.outputStream.use { it.write(postBody.toByteArray()) }
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
