package co.edu.unal.reto12

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CulturaTest {

    @Test
    fun whereIsNullWithoutFilters() {
        assertNull(Soql.where(Consulta()))
        assertNull(Soql.where(Consulta(nombre = "   ")))
    }

    @Test
    fun whereCombinesAllFilters() {
        val where = Soql.where(
            Consulta(nombre = " museo ", departamento = "Antioquia", municipio = "Medellín", tipo = "Biblioteca")
        )
        assertEquals(
            "upper(nombre_del_lugar) like '%MUSEO%' AND departamento = 'Antioquia' AND " +
                "municipio = 'Medellín' AND tipo_lugar = 'Biblioteca'",
            where
        )
    }

    @Test
    fun quotesAndWildcardsAreEscaped() {
        assertEquals("'O''Hara'", Soql.literal("O'Hara"))
        val where = Soql.where(Consulta(nombre = "100%_d'o"))!!
        assertEquals("upper(nombre_del_lugar) like '%100 D''O%'", where)
    }

    @Test
    fun lugaresQueryHasPaging() {
        val params = Soql.lugares(Consulta(tipo = "Biblioteca"), offset = 80, limit = 40)
        assertEquals("40", params["\$limit"])
        assertEquals("80", params["\$offset"])
        assertEquals("tipo_lugar = 'Biblioteca'", params["\$where"])
        assertTrue(params["\$order"]!!.startsWith("nombre_del_lugar"))
    }

    @Test
    fun urlIsEncoded() {
        val url = Soql.url(Soql.total(Consulta(departamento = "Bogotá, D. C.")))
        assertTrue(url.startsWith("https://www.datos.gov.co/resource/te39-v28f.json?"))
        assertTrue(url.contains("%24where=departamento%20%3D%20%27Bogot%C3%A1%2C%20D.%20C.%27"))
        assertFalse(url.contains(" "))
    }

    @Test
    fun facetQueryGroups() {
        val params = Soql.faceta(Dataset.COL_MUNI, Consulta(departamento = "Caldas"))
        assertEquals("municipio", params["\$group"])
        assertEquals("departamento = 'Caldas'", params["\$where"])
    }

    @Test
    fun parsesPlaces() {
        val json = """
            [{":id":"row-1","tipo_lugar":"Museo / Entidad Museal","divipola":"05031","departamento":"Antioquia",
              "municipio":"Amalfi","nombre_del_lugar":"CASA AMALFITANA","direcci_n_f_sica":"SIN REGISTRO",
              "latitud":"6.9122","longitud":"-75.0825","fuente":"SIMCO"},
             {":id":"row-2","tipo_lugar":"Biblioteca","departamento":"Meta","municipio":"Acacías",
              "nombre_del_lugar":"BIBLIOTECA X","coordenadas":{"type":"Point","coordinates":[-73.76,3.98]}},
             {":id":"row-3","tipo_lugar":"Emisora comunitaria","nombre_del_lugar":"RADIO Y",
              "latitud":"0","longitud":"0"}]
        """.trimIndent()
        val list = CulturaParser.lugares(json)
        assertEquals(3, list.size)
        val first = list[0]
        assertEquals("row-1", first.id)
        assertEquals("", first.direccion) // "SIN REGISTRO" is treated as empty
        assertEquals(6.9122, first.lat!!, 1e-6)
        assertEquals(-75.0825, first.lon!!, 1e-6)
        assertEquals("🏛️", first.style.emoji)
        // coordinates from the GeoJSON point
        assertEquals(3.98, list[1].lat!!, 1e-6)
        assertEquals(-73.76, list[1].lon!!, 1e-6)
        // 0,0 is not in Colombia
        assertFalse(list[2].hasCoords)
    }

    @Test
    fun parsesTotalsFacetsAndErrors() {
        assertEquals(1298, CulturaParser.total("""[{"total":"1298"}]"""))
        assertEquals(0, CulturaParser.total("[]"))
        val facets = CulturaParser.facetas(
            """[{"departamento":"Amazonas","total":"77"},{"departamento":"Por regionalizar","total":"1"},{"total":"3"}]""",
            "departamento"
        )
        assertEquals(listOf(Faceta("Amazonas", 77)), facets)
        assertEquals("bad query", CulturaParser.errorMessage("""{"error":true,"message":"bad query"}"""))
        assertNull(CulturaParser.errorMessage("not json"))
    }

    @Test
    fun tipoStyles() {
        assertEquals("📚", TipoStyle.of("Biblioteca").emoji)
        assertEquals("🗿", TipoStyle.of("Sitio Arqueológico").emoji)
        assertEquals("🎻", TipoStyle.of("Centro Musical Batuta").emoji)
        assertEquals("🎼", TipoStyle.of("Escuela de música").emoji)
        assertEquals("🎭", TipoStyle.of("Espacio para las Artes Escénicas").emoji)
        assertEquals("📍", TipoStyle.of("Algo nuevo").emoji)
    }

    @Test
    fun prettyNames() {
        assertEquals("Casa de la Cultura de Amalfi", "CASA DE LA CULTURA DE AMALFI".prettyName())
        assertEquals("Museo del Oro", "Museo del Oro".prettyName())
        assertEquals("Biblioteca Pública Ñuñoa", "BIBLIOTECA PÚBLICA ÑUÑOA".prettyName())
    }
}
