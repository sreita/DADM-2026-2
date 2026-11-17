package co.edu.unal.reto9

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Small HTTP client for the free OpenStreetMap services: Overpass (places) and Nominatim (addresses, backup places). */
object OsmApi {
    // OSM services ask every app to identify itself
    private const val USER_AGENT = "Reto9-DADM-UNAL/1.0 (Android; co.edu.unal.reto9)"

    // Public Overpass servers; all of them are asked at once and the first answer wins
    private val OVERPASS_SERVERS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )

    private const val NOMINATIM = "https://nominatim.openstreetmap.org"

    /** How long the Overpass servers get before they are given up. */
    private const val OVERPASS_WAIT_MS = 30_000L

    /**
     * Asks Overpass (complete but often overloaded) and Nominatim (fast, fewer results)
     * at the same time and keeps whichever answers first.
     */
    suspend fun nearbyPlaces(center: GeoPos, radiusM: Int, categories: Set<PlaceCategory>): List<Place> {
        if (categories.isEmpty()) return emptyList()
        val winner = CompletableDeferred<List<Place>?>()
        val pending = AtomicInteger(2)
        fun offer(result: List<Place>?) {
            if (result != null) winner.complete(result)
            else if (pending.decrementAndGet() == 0) winner.complete(null)
        }
        val sources = listOf(
            raceScope.launch { offer(overpassRace(center, radiusM, categories)) },
            raceScope.launch {
                val result = try {
                    nominatimNearby(center, radiusM, categories)
                } catch (e: IOException) {
                    null
                }
                offer(result)
            }
        )
        try {
            return winner.await() ?: throw IOException("OpenStreetMap no respondió")
        } finally {
            sources.forEach { it.cancel() }
        }
    }

    // Blocking HTTP reads cannot be interrupted: requests that lose the race finish here on their own
    private val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Sends the query to every Overpass server in parallel and returns the first good
     * answer, or null if none arrives in [OVERPASS_WAIT_MS].
     */
    private suspend fun overpassRace(center: GeoPos, radiusM: Int, categories: Set<PlaceCategory>): List<Place>? {
        val body = "data=" + URLEncoder.encode(Overpass.buildQuery(center, radiusM, categories), "UTF-8")
        val winner = CompletableDeferred<List<Place>?>()
        val failures = AtomicInteger()
        OVERPASS_SERVERS.forEach { server ->
            raceScope.launch {
                try {
                    winner.complete(Overpass.parse(request(server, body), center, radiusM, categories))
                } catch (e: Exception) {
                    // IOException, or a busy server answering 200 with an HTML page (JSONException)
                    if (failures.incrementAndGet() == OVERPASS_SERVERS.size) winner.complete(null)
                }
            }
        }
        return withTimeoutOrNull(OVERPASS_WAIT_MS) { winner.await() }
    }

    /** Backup: one Nominatim search per tag value ("[hospital]", "[clinic]"...), at most one per second. */
    private suspend fun nominatimNearby(center: GeoPos, radiusM: Int, categories: Set<PlaceCategory>): List<Place> {
        val viewbox = NominatimPlaces.viewbox(center, radiusM)
        val found = ArrayList<Place>()
        var attempts = 0
        var failures = 0
        for (category in categories.sortedBy { it.ordinal }) {
            for ((_, values) in category.filters) {
                for (value in values.split('|')) {
                    if (attempts++ > 0) delay(1_100) // Nominatim usage policy: 1 request per second
                    val url = "$NOMINATIM/search?format=jsonv2&bounded=1&limit=40&addressdetails=1" +
                        "&accept-language=es&viewbox=$viewbox&q=" + URLEncoder.encode("[$value]", "UTF-8")
                    try {
                        found += NominatimPlaces.parse(request(url), center, radiusM, category)
                    } catch (e: IOException) {
                        failures++
                    } catch (e: JSONException) {
                        failures++
                    }
                }
            }
        }
        if (attempts > 0 && failures == attempts) throw IOException("OpenStreetMap no respondió")
        return Overpass.nearestUnique(found)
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
            connection.readTimeout = 30_000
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
