package co.edu.unal.reto8

import co.edu.unal.reto8.CompanyRules.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanyRulesTest {

    @Test
    fun aValidCompanyHasNoProblems() {
        val problems = CompanyRules.validate(
            "Acme", "acme.com", "+57 300 123 4567", "hola@acme.com", Classification.CONSULTING.bit
        )
        assertTrue(problems.isEmpty())
    }

    @Test
    fun onlyNameAndClassificationAreRequired() {
        assertEquals(
            setOf(Problem.NAME_REQUIRED, Problem.CLASSIFICATION_REQUIRED),
            CompanyRules.validate("  ", "", "", "", 0)
        )
        assertTrue(CompanyRules.validate("Acme", "", "", "", 2).isEmpty())
    }

    @Test
    fun invalidOptionalFieldsAreReported() {
        val problems = CompanyRules.validate("Acme", "no es una url", "abc", "sin-arroba", 1)
        assertEquals(setOf(Problem.URL_INVALID, Problem.PHONE_INVALID, Problem.EMAIL_INVALID), problems)
    }

    @Test
    fun urlsAreNormalizedAndValidated() {
        assertEquals("https://acme.com", CompanyRules.normalizeUrl("  acme.com "))
        assertEquals("http://acme.com/x", CompanyRules.normalizeUrl("http://acme.com/x"))
        assertEquals("", CompanyRules.normalizeUrl("   "))
        assertTrue(CompanyRules.isValidUrl("www.acme.com.co/productos?id=1"))
        assertTrue(CompanyRules.isValidUrl("https://acme.io"))
        assertFalse(CompanyRules.isValidUrl("acme"))
        assertFalse(CompanyRules.isValidUrl("ac me.com"))
    }

    @Test
    fun phonesNeedSevenToFifteenDigits() {
        assertTrue(CompanyRules.isValidPhone("3001234567"))
        assertTrue(CompanyRules.isValidPhone("+57 (1) 234-5678"))
        assertFalse(CompanyRules.isValidPhone("12345"))
        assertFalse(CompanyRules.isValidPhone("1234567890123456"))
        assertFalse(CompanyRules.isValidPhone("300-abc-4567"))
    }

    @Test
    fun emailsNeedAnAtAndADomain() {
        assertTrue(CompanyRules.isValidEmail("a@b.co"))
        assertFalse(CompanyRules.isValidEmail("a@b"))
        assertFalse(CompanyRules.isValidEmail("a b@c.com"))
    }

    @Test
    fun searchKeyIgnoresCaseAndAccents() {
        assertEquals("fabrica de software", CompanyRules.searchKey("  Fábrica DE Software "))
        assertEquals("nino", CompanyRules.searchKey("Niño"))
    }

    @Test
    fun classificationMaskRoundTrips() {
        val all = Classification.entries
        assertEquals(Classification.ALL_BITS, Classification.toMask(all))
        assertEquals(0, Classification.toMask(emptyList()))
        for (mask in 0..Classification.ALL_BITS) {
            assertEquals(mask, Classification.toMask(Classification.fromMask(mask)))
        }
        assertEquals(
            listOf(Classification.CONSULTING, Classification.SOFTWARE_FACTORY),
            Classification.fromMask(5)
        )
    }

    @Test
    fun likeWildcardsAreEscaped() {
        assertEquals("100\\% \\_ \\\\", CompanyDatabase.escapeLike("100% _ \\"))
    }
}
