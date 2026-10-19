package co.edu.unal.reto8

import androidx.annotation.StringRes
import java.text.Normalizer
import java.util.Locale

/**
 * The three kinds of company the directory knows about. A company can be more than one
 * ("consultoría y/o desarrollo a la medida y/o fábrica de software"), so the selection is
 * stored as a bit mask in a single INTEGER column.
 */
enum class Classification(val bit: Int, @StringRes val label: Int) {
    CONSULTING(1, R.string.class_consulting),
    CUSTOM_DEVELOPMENT(2, R.string.class_custom),
    SOFTWARE_FACTORY(4, R.string.class_factory);

    companion object {
        const val ALL_BITS = 7

        fun fromMask(mask: Int): List<Classification> = entries.filter { mask and it.bit != 0 }

        fun toMask(items: Collection<Classification>): Int = items.fold(0) { acc, c -> acc or c.bit }
    }
}

/** One row of the directory. */
data class Company(
    val id: Long = 0L,
    val name: String = "",
    val url: String = "",
    val phone: String = "",
    val email: String = "",
    val products: String = "",
    val classification: Int = 0
) {
    val categories: List<Classification> get() = Classification.fromMask(classification)
}

/** Validation and text helpers. Pure Kotlin so they can be unit tested without a device. */
object CompanyRules {

    enum class Problem { NAME_REQUIRED, URL_INVALID, PHONE_INVALID, EMAIL_INVALID, CLASSIFICATION_REQUIRED }

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")
    private val URL = Regex("^https?://[^\\s/\$.?#]+\\.[^\\s/\$?#]{2,}([/?#]\\S*)?$", RegexOption.IGNORE_CASE)
    private val PHONE_CHARS = Regex("^\\+?[0-9 ()\\-]+$")
    private val DIACRITICS = Regex("\\p{M}+")

    /** Only the name and at least one classification are mandatory; the rest is checked if filled in. */
    fun validate(name: String, url: String, phone: String, email: String, classification: Int): Set<Problem> =
        buildSet {
            if (name.isBlank()) add(Problem.NAME_REQUIRED)
            if (url.isNotBlank() && !isValidUrl(url)) add(Problem.URL_INVALID)
            if (phone.isNotBlank() && !isValidPhone(phone)) add(Problem.PHONE_INVALID)
            if (email.isNotBlank() && !isValidEmail(email)) add(Problem.EMAIL_INVALID)
            if (classification and Classification.ALL_BITS == 0) add(Problem.CLASSIFICATION_REQUIRED)
        }

    /** "ejemplo.com" becomes "https://ejemplo.com" so it can be opened in a browser. */
    fun normalizeUrl(raw: String): String {
        val text = raw.trim()
        return when {
            text.isEmpty() -> ""
            text.contains("://") -> text
            else -> "https://$text"
        }
    }

    fun isValidUrl(raw: String): Boolean = URL.matches(normalizeUrl(raw))

    fun isValidEmail(raw: String): Boolean = EMAIL.matches(raw.trim())

    /** 7 to 15 digits, optionally with a leading + and spaces, dashes or parentheses. */
    fun isValidPhone(raw: String): Boolean {
        val text = raw.trim()
        return PHONE_CHARS.matches(text) && text.count { it.isDigit() } in 7..15
    }

    /** Lower case and without accents, so searching "fabrica" finds "Fábrica de Software". */
    fun searchKey(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .lowercase(Locale.ROOT)
}
