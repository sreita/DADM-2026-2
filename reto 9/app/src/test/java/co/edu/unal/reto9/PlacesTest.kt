package co.edu.unal.reto9

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesTest {

    private val unal = GeoPos(4.638193, -74.084046)

    @Test
    fun distanceBetweenKnownPoints() {
        // Plaza de Bolívar to the UNAL main entrance is roughly 4.4 km
        val bolivar = GeoPos(4.598056, -74.075833)
        val d = GeoMath.distance(unal, bolivar)
        assertTrue("got $d", d in 4300.0..4700.0)
        assertEquals(0.0, GeoMath.distance(unal, unal), 1e-6)
        assertEquals(d, GeoMath.distance(bolivar, unal), 1e-6)
    }

    @Test
    fun distancesAreFormattedInSpanish() {
        assertEquals("350 m", GeoMath.formatDistance(347.0))
        assertEquals("1,2 km", GeoMath.formatDistance(1234.0))
        assertEquals("1 km", GeoMath.formatKm(1f))
        assertEquals("2,5 km", GeoMath.formatKm(2.5f))
    }

    @Test
    fun queryUsesTheRadiusInMetersAndDotDecimals() {
        val query = Overpass.buildQuery(unal, 1500, setOf(PlaceCategory.TOURISM, PlaceCategory.HEALTH))
        assertTrue(query.contains("(around:1500,4.638193,-74.084046)"))
        assertTrue(query.contains("nwr[\"amenity\"~\"^(hospital|clinic)$\"][\"name\"]"))
        assertTrue(query.contains("nwr[\"tourism\"~\"^(attraction|museum|viewpoint|gallery|zoo|theme_park)$\"]"))
        assertTrue(query.startsWith("[out:json]"))
        assertTrue(query.endsWith("out center tags ${Overpass.SERVER_LIMIT};"))
        // health comes first because categories are ordered
        assertTrue(query.indexOf("hospital") < query.indexOf("museum"))
    }

    @Test
    fun categoriesAreRecognizedFromTags() {
        assertEquals(PlaceCategory.HEALTH, PlaceCategory.of(mapOf("amenity" to "clinic")))
        assertEquals(PlaceCategory.FOOD, PlaceCategory.of(mapOf("amenity" to "cafe")))
        assertEquals(PlaceCategory.HOTEL, PlaceCategory.of(mapOf("tourism" to "hostel")))
        assertNull(PlaceCategory.of(mapOf("amenity" to "parking")))
        // exact values only: "hospitality" is not "hospital"
        assertFalse(PlaceCategory.HEALTH.matches(mapOf("amenity" to "hospitality")))
    }

    @Test
    fun parseKeepsNamedPlacesInsideTheRadiusSortedByDistance() {
        val json = """
            {"elements": [
              {"type":"node","id":1,"lat":4.6450,"lon":-74.0840,"tags":{"amenity":"hospital","name":"Hospital Lejano","phone":"+57 1 234"}},
              {"type":"way","id":2,"center":{"lat":4.6390,"lon":-74.0840},"tags":{"tourism":"museum","name":"Museo de Arte","addr:street":"Carrera 30","addr:housenumber":"45-03"}},
              {"type":"node","id":3,"lat":4.6385,"lon":-74.0840,"tags":{"amenity":"hospital"}},
              {"type":"node","id":4,"lat":4.7000,"lon":-74.0840,"tags":{"amenity":"hospital","name":"Fuera del radio"}},
              {"type":"node","id":5,"lat":4.6386,"lon":-74.0840,"tags":{"amenity":"parking","name":"Parqueadero"}},
              {"type":"relation","id":6,"tags":{"amenity":"hospital","name":"Sin coordenadas"}}
            ]}
        """.trimIndent()
        val places = Overpass.parse(json, unal, 1000, setOf(PlaceCategory.HEALTH, PlaceCategory.TOURISM))

        assertEquals(listOf("Museo de Arte", "Hospital Lejano"), places.map { it.name })
        assertEquals("way/2", places[0].id)
        assertEquals(PlaceCategory.TOURISM, places[0].category)
        assertEquals("Carrera 30 # 45-03", places[0].address)
        assertEquals("+57 1 234", places[1].phone)
        assertTrue(places[0].distanceM < places[1].distanceM)
    }

    @Test
    fun parseMergesTheSamePlaceReportedTwice() {
        val json = """
            {"elements": [
              {"type":"node","id":1,"lat":4.6390,"lon":-74.0840,"tags":{"amenity":"hospital","name":"Clínica Central"}},
              {"type":"way","id":2,"center":{"lat":4.6392,"lon":-74.0841},"tags":{"amenity":"hospital","name":"clínica central"}}
            ]}
        """.trimIndent()
        assertEquals(1, Overpass.parse(json, unal, 1000, setOf(PlaceCategory.HEALTH)).size)
    }

    @Test
    fun parseOnlyKeepsTheRequestedCategories() {
        val json = """{"elements":[{"type":"node","id":1,"lat":4.6390,"lon":-74.0840,"tags":{"amenity":"pharmacy","name":"Droguería"}}]}"""
        assertTrue(Overpass.parse(json, unal, 1000, setOf(PlaceCategory.HEALTH)).isEmpty())
        assertEquals(1, Overpass.parse(json, unal, 1000, setOf(PlaceCategory.PHARMACY)).size)
        assertTrue(Overpass.parse("""{"remark":"timeout"}""", unal, 1000, PlaceCategory.DEFAULT).isEmpty())
    }

    @Test
    fun shortAddressKeepsThreeParts() {
        assertEquals(
            "Calle 26, Teusaquillo, Bogotá",
            OsmApi.shortAddress("Calle 26, Teusaquillo, Bogotá, Bogotá Distrito Capital, 111321, Colombia")
        )
    }

    @Test
    fun radiusAndCategoriesPreferencesAreSanitized() {
        assertEquals(0.5f, SettingsStore.clampRadius(0.1f))
        assertEquals(10f, SettingsStore.clampRadius(50f))
        assertEquals(SettingsStore.DEFAULT_RADIUS_KM, SettingsStore.clampRadius(Float.NaN))
        assertEquals(PlaceCategory.DEFAULT, SettingsStore.decodeCategories(null))
        assertEquals(setOf(PlaceCategory.BANK), SettingsStore.decodeCategories(setOf("BANK", "OLD_THING")))
        assertTrue(SettingsStore.decodeCategories(emptySet()).isEmpty())
    }

    @Test(expected = java.io.IOException::class)
    fun aBusyOverpassServerIsAnError() {
        Overpass.parse("""{"elements":[],"remark":"runtime error: Query timed out"}""", unal, 1000, PlaceCategory.DEFAULT)
    }

    @Test
    fun nominatimBackupKeepsNamedPlacesOfTheCategoryInsideTheCircle() {
        val json = """
            [
              {"osm_type":"way","osm_id":10,"lat":"4.6390","lon":"-74.0840","category":"tourism","type":"museum",
               "name":"Museo de Arte","address":{"road":"Carrera 30","house_number":"45-03"}},
              {"osm_type":"node","osm_id":11,"lat":"4.6385","lon":"-74.0840","category":"tourism","type":"museum","name":""},
              {"osm_type":"node","osm_id":12,"lat":"4.6700","lon":"-74.0840","category":"tourism","type":"museum","name":"Lejos"},
              {"osm_type":"node","osm_id":13,"lat":"4.6386","lon":"-74.0840","category":"amenity","type":"parking","name":"Parqueadero"}
            ]
        """.trimIndent()
        val places = NominatimPlaces.parse(json, unal, 1000, PlaceCategory.TOURISM)
        assertEquals(listOf("Museo de Arte"), places.map { it.name })
        assertEquals("way/10", places[0].id)
        assertEquals("Carrera 30 # 45-03", places[0].address)
    }

    @Test
    fun nominatimViewboxCoversTheRadius() {
        val (left, top, right, bottom) = NominatimPlaces.viewbox(unal, 1000).split(',').map { it.toDouble() }
        assertEquals(1000.0, GeoMath.distance(unal, GeoPos(top, unal.lon)), 5.0)
        assertEquals(1000.0, GeoMath.distance(unal, GeoPos(unal.lat, right)), 5.0)
        assertTrue(left < unal.lon && bottom < unal.lat)
    }
}
