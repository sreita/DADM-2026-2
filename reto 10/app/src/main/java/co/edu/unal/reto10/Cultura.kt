package co.edu.unal.reto10

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Dataset "Espacios de las Artes, las Culturas y los Saberes" (Ministerio de las Culturas)
 * published in the Colombian open data catalog: https://www.datos.gov.co/d/te39-v28f
 * It is served by the Socrata SODA API, queried with SoQL ($where, $order, $limit...).
 */
object Dataset {
    const val ID = "te39-v28f"
    const val RESOURCE_URL = "https://www.datos.gov.co/resource/$ID.json"
    const val PAGE_URL = "https://www.datos.gov.co/d/$ID"
    const val PAGE_SIZE = 40

    // column names of the dataset
    const val COL_NAME = "nombre_del_lugar"
    const val COL_TYPE = "tipo_lugar"
    const val COL_DEPTO = "departamento"
    const val COL_MUNI = "municipio"
    const val COL_ADDRESS = "direcci_n_f_sica"
    const val COL_DESCRIPTION = "descripci_n"
    const val COL_DIVIPOLA = "divipola"
    const val COL_SOURCE = "fuente"
    const val COL_LAT = "latitud"
    const val COL_LON = "longitud"
}

/** One cultural place returned by the web service. */
data class Lugar(
    val id: String,
    val nombre: String,
    val tipo: String,
    val departamento: String,
    val municipio: String,
    val direccion: String,
    val descripcion: String,
    val divipola: String,
    val fuente: String,
    val lat: Double?,
    val lon: Double?
) {
    val hasCoords get() = lat != null && lon != null
    val style get() = TipoStyle.of(tipo)
}

/** A value of a column plus how many rows have it (from a $group query). */
data class Faceta(val valor: String, val total: Int)

/** The parameters the user sends to the service. Blank = no filter. */
data class Consulta(
    val nombre: String = "",
    val departamento: String = "",
    val municipio: String = "",
    val tipo: String = ""
) {
    val isEmpty get() = nombre.isBlank() && departamento.isBlank() && municipio.isBlank() && tipo.isBlank()
}

/** Builds the SoQL queries sent to the SODA API. */
object Soql {
    /** SoQL string literal: single quotes are escaped by doubling them. */
    fun literal(value: String) = "'" + value.replace("'", "''") + "'"

    /** The $where clause for a search, or null when nothing is filtered. */
    fun where(c: Consulta): String? {
        val parts = mutableListOf<String>()
        val name = c.nombre.trim()
        if (name.isNotEmpty()) {
            // LIKE wildcards typed by the user are taken literally
            val safe = name.replace("%", "").replace("_", " ").uppercase()
            parts += "upper(${Dataset.COL_NAME}) like ${literal("%$safe%")}"
        }
        if (c.departamento.isNotBlank()) parts += "${Dataset.COL_DEPTO} = ${literal(c.departamento)}"
        if (c.municipio.isNotBlank()) parts += "${Dataset.COL_MUNI} = ${literal(c.municipio)}"
        if (c.tipo.isNotBlank()) parts += "${Dataset.COL_TYPE} = ${literal(c.tipo)}"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
    }

    /** Page of places matching the search, ordered by name. */
    fun lugares(c: Consulta, offset: Int, limit: Int = Dataset.PAGE_SIZE): Map<String, String> =
        buildMap {
            put("\$select", "*, :id")
            where(c)?.let { put("\$where", it) }
            put("\$order", "${Dataset.COL_NAME}, :id")
            put("\$limit", limit.toString())
            put("\$offset", offset.toString())
        }

    /** How many places match the search. */
    fun total(c: Consulta): Map<String, String> = buildMap {
        put("\$select", "count(*) AS total")
        where(c)?.let { put("\$where", it) }
    }

    /** Distinct values of [column] with their counts, optionally filtered. */
    fun faceta(column: String, filter: Consulta = Consulta(), byCount: Boolean = false): Map<String, String> =
        buildMap {
            put("\$select", "$column, count(*) AS total")
            where(filter)?.let { put("\$where", it) }
            put("\$group", column)
            put("\$order", if (byCount) "total DESC" else column)
            put("\$limit", "2000")
        }

    fun url(params: Map<String, String>): String =
        Dataset.RESOURCE_URL + "?" + params.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8").replace("+", "%20")
        }
}

/** Reads the JSON answers with the org.json classes bundled in the Android SDK. */
object CulturaParser {
    private val EMPTY = setOf("", "SIN REGISTRO", "SIN INFORMACION", "SIN INFORMACIÓN", "N/A", "NA", "NULL")

    private fun JSONObject.text(key: String): String {
        val v = optString(key, "").trim()
        return if (v.uppercase() in EMPTY) "" else v
    }

    private fun JSONObject.coordinate(key: String, min: Double, max: Double): Double? =
        optString(key, "").toDoubleOrNull()?.takeIf { it in min..max && it != 0.0 }

    fun lugares(json: String): List<Lugar> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            var lat = o.coordinate(Dataset.COL_LAT, -5.0, 14.0)
            var lon = o.coordinate(Dataset.COL_LON, -82.0, -66.0)
            // fallback: the GeoJSON point column
            if (lat == null || lon == null) {
                val coords = o.optJSONObject("coordenadas")?.optJSONArray("coordinates")
                if (coords != null && coords.length() == 2) {
                    lon = coords.optDouble(0).takeIf { it in -82.0..-66.0 }
                    lat = coords.optDouble(1).takeIf { it in -5.0..14.0 }
                }
            }
            if (lat == null || lon == null) { lat = null; lon = null }
            val nombre = o.text(Dataset.COL_NAME).ifEmpty { "Sin nombre" }
            Lugar(
                id = o.optString(":id", "").ifEmpty { "$i-$nombre" },
                nombre = nombre,
                tipo = o.text(Dataset.COL_TYPE),
                departamento = o.text(Dataset.COL_DEPTO),
                municipio = o.text(Dataset.COL_MUNI),
                direccion = o.text(Dataset.COL_ADDRESS),
                descripcion = o.text(Dataset.COL_DESCRIPTION),
                divipola = o.text(Dataset.COL_DIVIPOLA),
                fuente = o.text(Dataset.COL_SOURCE),
                lat = lat,
                lon = lon
            )
        }
    }

    fun total(json: String): Int {
        val array = JSONArray(json)
        if (array.length() == 0) return 0
        return array.getJSONObject(0).optString("total", "0").toIntOrNull() ?: 0
    }

    fun facetas(json: String, column: String): List<Faceta> {
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val value = o.optString(column, "").trim()
            if (value.isEmpty() || value == "Por regionalizar") null
            else Faceta(value, o.optString("total", "0").toIntOrNull() ?: 0)
        }
    }

    /** Socrata errors come as {"message": "..."}; returns null when it is not one. */
    fun errorMessage(json: String): String? = try {
        JSONObject(json).optString("message", "").ifEmpty { null }
    } catch (e: Exception) {
        null
    }
}

/** Emoji + color for each kind of place (unknown kinds get a default). */
data class TipoStyle(val emoji: String, val color: Long, val corto: String) {
    companion object {
        private val DEFAULT = TipoStyle("📍", 0xFF9EA3CC, "Lugar")

        fun of(tipo: String): TipoStyle {
            val t = tipo.lowercase()
            return when {
                "arqueol" in t -> TipoStyle("🗿", 0xFFD4A373, "Sitio arqueológico")
                "museo" in t || "museal" in t -> TipoStyle("🏛️", 0xFF8B7CFF, "Museo")
                "biblioteca" in t -> TipoStyle("📚", 0xFF4FC3F7, "Biblioteca")
                "librer" in t -> TipoStyle("📖", 0xFF64B5F6, "Librería")
                "archivo" in t -> TipoStyle("🗄️", 0xFFA1887F, "Archivo histórico")
                "batuta" in t -> TipoStyle("🎻", 0xFFFF8A65, "Batuta")
                "música" in t || "musica" in t -> TipoStyle("🎼", 0xFFFFB74D, "Escuela de música")
                "danza" in t -> TipoStyle("💃", 0xFFF06292, "Escuela de danza")
                "cine" in t -> TipoStyle("🎬", 0xFFFF5C7A, "Sala de cine")
                "circo" in t -> TipoStyle("🎪", 0xFFFFD54F, "Circo")
                "escénicas" in t || "escenicas" in t -> TipoStyle("🎭", 0xFFBA68C8, "Artes escénicas")
                "escenario" in t -> TipoStyle("🎤", 0xFFCE93D8, "Escenario")
                "emisora" in t -> TipoStyle("📻", 0xFF34E39A, "Emisora")
                "casa de cultura" in t -> TipoStyle("🏠", 0xFFFFC857, "Casa de cultura")
                "centro hist" in t -> TipoStyle("🏘️", 0xFFE57373, "Centro histórico")
                "patrimonial" in t || "bicn" in t -> TipoStyle("🏰", 0xFFFFAB91, "Bien patrimonial")
                "taller" in t -> TipoStyle("🛠️", 0xFF90A4AE, "Escuela taller")
                else -> DEFAULT
            }
        }
    }
}
