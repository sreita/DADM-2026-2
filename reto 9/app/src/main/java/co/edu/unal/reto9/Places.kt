package co.edu.unal.reto9

import org.json.JSONObject
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The kinds of points of interest the user can look for. Each one maps to
 * OpenStreetMap tags: a key and the values that count (as a regex alternation).
 */
enum class PlaceCategory(
    val label: String,
    val emoji: String,
    val color: Long,
    val filters: List<Pair<String, String>>
) {
    HEALTH("Salud", "🏥", 0xFFFF5C7A, listOf("amenity" to "hospital|clinic")),
    PHARMACY("Farmacias", "💊", 0xFF34E39A, listOf("amenity" to "pharmacy")),
    TOURISM("Turismo", "📸", 0xFFFFB74D, listOf("tourism" to "attraction|museum|viewpoint|gallery|zoo|theme_park")),
    PARK("Parques", "🌳", 0xFF7CD67C, listOf("leisure" to "park")),
    FOOD("Comida", "🍽️", 0xFFFF8A65, listOf("amenity" to "restaurant|cafe|fast_food")),
    EDUCATION("Educación", "🎓", 0xFF4FC3F7, listOf("amenity" to "university|college|library")),
    BANK("Bancos", "🏦", 0xFFB39DDB, listOf("amenity" to "bank")),
    HOTEL("Hoteles", "🛏️", 0xFFF48FB1, listOf("tourism" to "hotel|hostel|guest_house"));

    /** True when an OSM element with these tags belongs to this category. */
    fun matches(tags: Map<String, String>): Boolean = filters.any { (key, values) ->
        tags[key]?.let { it in values.split('|') } == true
    }

    companion object {
        val DEFAULT = setOf(HEALTH, TOURISM)

        fun of(tags: Map<String, String>): PlaceCategory? = entries.firstOrNull { it.matches(tags) }
    }
}

data class GeoPos(val lat: Double, val lon: Double)

data class Place(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val pos: GeoPos,
    val distanceM: Double,
    val address: String = "",
    val phone: String = "",
    val website: String = "",
    val openingHours: String = ""
)

object GeoMath {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle distance in meters (haversine). */
    fun distance(a: GeoPos, b: GeoPos): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** "350 m" under a kilometer, "1,2 km" above (Spanish decimal comma). */
    fun formatDistance(meters: Double): String = when {
        meters < 1000 -> "${(meters / 10).roundToInt() * 10} m"
        else -> String.format(Locale.forLanguageTag("es-CO"), "%.1f km", meters / 1000)
    }

    fun formatKm(km: Float): String =
        if (km % 1f == 0f) "${km.toInt()} km"
        else String.format(Locale.forLanguageTag("es-CO"), "%.1f km", km)
}

/** Builds and reads Overpass API (OpenStreetMap) queries. */
object Overpass {
    /** Upper bound of elements the server sends back. */
    const val SERVER_LIMIT = 400

    /** How many of the nearest places the app keeps. */
    const val MAX_PLACES = 120

    fun buildQuery(center: GeoPos, radiusM: Int, categories: Collection<PlaceCategory>): String {
        val lat = String.format(Locale.US, "%.6f", center.lat)
        val lon = String.format(Locale.US, "%.6f", center.lon)
        val around = "(around:$radiusM,$lat,$lon)"
        val lines = categories.sortedBy { it.ordinal }.flatMap { category ->
            category.filters.map { (key, values) -> "  nwr[\"$key\"~\"^($values)$\"][\"name\"]$around;" }
        }
        return buildString {
            append("[out:json][timeout:50];\n(\n")
            lines.forEach { append(it).append('\n') }
            append(");\nout center tags $SERVER_LIMIT;")
        }
    }

    /**
     * Turns an Overpass JSON answer into places sorted by distance. Elements without a
     * name, outside the radius or with no coordinates are dropped; duplicates
     * (same name very close together, e.g. a node inside its own building) are merged.
     */
    fun parse(json: String, center: GeoPos, radiusM: Int, categories: Collection<PlaceCategory>): List<Place> {
        val elements = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val places = ArrayList<Place>()
        for (i in 0 until elements.length()) {
            val element = elements.getJSONObject(i)
            val tagsJson = element.optJSONObject("tags") ?: continue
            val tags = tagsJson.keys().asSequence().associateWith { tagsJson.optString(it) }
            val name = tags["name"]?.trim().orEmpty()
            if (name.isEmpty()) continue
            val category = categories.sortedBy { it.ordinal }.firstOrNull { it.matches(tags) } ?: continue

            val coords = if (element.has("lat")) element else element.optJSONObject("center") ?: continue
            val pos = GeoPos(coords.optDouble("lat"), coords.optDouble("lon"))
            if (pos.lat.isNaN() || pos.lon.isNaN()) continue
            val distance = GeoMath.distance(center, pos)
            if (distance > radiusM * 1.02) continue

            places += Place(
                id = "${element.optString("type")}/${element.optLong("id")}",
                name = name,
                category = category,
                pos = pos,
                distanceM = distance,
                address = address(tags),
                phone = tags["phone"] ?: tags["contact:phone"] ?: "",
                website = tags["website"] ?: tags["contact:website"] ?: "",
                openingHours = tags["opening_hours"] ?: ""
            )
        }

        val unique = ArrayList<Place>()
        for (place in places.sortedBy { it.distanceM }) {
            val duplicate = unique.any {
                it.name.equals(place.name, ignoreCase = true) && GeoMath.distance(it.pos, place.pos) < 150
            }
            if (!duplicate) unique += place
            if (unique.size == MAX_PLACES) break
        }
        return unique
    }

    private fun address(tags: Map<String, String>): String {
        val street = tags["addr:street"].orEmpty()
        val number = tags["addr:housenumber"].orEmpty()
        return when {
            street.isNotEmpty() && number.isNotEmpty() -> "$street # $number"
            street.isNotEmpty() -> street
            else -> tags["addr:full"].orEmpty()
        }
    }
}
