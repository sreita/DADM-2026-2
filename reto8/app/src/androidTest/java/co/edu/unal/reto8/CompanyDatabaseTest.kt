package co.edu.unal.reto8

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real SQLite engine of the device against an in-memory database. */
@RunWith(AndroidJUnit4::class)
class CompanyDatabaseTest {

    private lateinit var db: CompanyDatabase

    @Before
    fun setUp() {
        db = CompanyDatabase.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @After
    fun tearDown() = db.close()

    private fun company(name: String, mask: Int, products: String = "") =
        Company(name = name, url = "https://x.co", phone = "3001234567", email = "a@b.co",
            products = products, classification = mask)

    @Test
    fun createAndRetrieve() {
        val id = db.insert(company("Acme", Classification.CONSULTING.bit, "Asesorías"))
        assertNotEquals(-1L, id)
        val saved = db.get(id)!!
        assertEquals("Acme", saved.name)
        assertEquals("Asesorías", saved.products)
        assertEquals(Classification.CONSULTING.bit, saved.classification)
    }

    @Test
    fun update() {
        val id = db.insert(company("Acme", 1))
        val changed = db.update(db.get(id)!!.copy(name = "Acme S.A.S.", classification = 6))
        assertEquals(1, changed)
        assertEquals("Acme S.A.S.", db.get(id)!!.name)
        assertEquals(6, db.get(id)!!.classification)
    }

    @Test
    fun delete() {
        val id = db.insert(company("Acme", 1))
        assertEquals(1, db.delete(id))
        assertNull(db.get(id))
        assertEquals(0, db.delete(id))
    }

    @Test
    fun listIsSortedByNameIgnoringCaseAndAccents() {
        db.insert(company("zeta", 1))
        db.insert(company("Árbol Soft", 1))
        db.insert(company("beta", 1))
        assertEquals(listOf("Árbol Soft", "beta", "zeta"), db.search().map { it.name })
    }

    @Test
    fun filterByName() {
        db.insert(company("Fábrica del Sur", 4))
        db.insert(company("Consultores Norte", 1))
        assertEquals(listOf("Fábrica del Sur"), db.search("FABRICA").map { it.name })
        assertEquals(listOf("Consultores Norte"), db.search("norte").map { it.name })
        assertEquals(0, db.search("zzz").size)
    }

    @Test
    fun filterByClassificationMatchesAnySelected() {
        db.insert(company("A", Classification.CONSULTING.bit))
        db.insert(company("B", Classification.CUSTOM_DEVELOPMENT.bit or Classification.SOFTWARE_FACTORY.bit))
        db.insert(company("C", Classification.SOFTWARE_FACTORY.bit))

        assertEquals(listOf("A"), db.search(classificationMask = Classification.CONSULTING.bit).map { it.name })
        assertEquals(listOf("B", "C"), db.search(classificationMask = Classification.SOFTWARE_FACTORY.bit).map { it.name })
        assertEquals(
            listOf("A", "B"),
            db.search(classificationMask = Classification.CONSULTING.bit or Classification.CUSTOM_DEVELOPMENT.bit).map { it.name }
        )
        assertEquals(3, db.search(classificationMask = 0).size)
    }

    @Test
    fun filterByNameAndClassificationTogether() {
        db.insert(company("Delta Consultores", Classification.CONSULTING.bit))
        db.insert(company("Delta Factory", Classification.SOFTWARE_FACTORY.bit))
        val result = db.search("delta", Classification.SOFTWARE_FACTORY.bit)
        assertEquals(listOf("Delta Factory"), result.map { it.name })
    }

    @Test
    fun percentAndUnderscoreAreSearchedLiterally() {
        db.insert(company("100% Soft", 1))
        db.insert(company("Otra Empresa", 1))
        assertEquals(listOf("100% Soft"), db.search("%").map { it.name })
        assertEquals(0, db.search("_").size)
    }
}
