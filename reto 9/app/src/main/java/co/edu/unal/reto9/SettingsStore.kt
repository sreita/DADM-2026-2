package co.edu.unal.reto9

import android.content.Context
import androidx.core.content.edit

/** User preferences (SharedPreferences): search radius in km and the chosen categories. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var radiusKm: Float
        get() = clampRadius(prefs.getFloat(KEY_RADIUS, DEFAULT_RADIUS_KM))
        set(value) = prefs.edit { putFloat(KEY_RADIUS, clampRadius(value)) }

    var categories: Set<PlaceCategory>
        get() = decodeCategories(prefs.getStringSet(KEY_CATEGORIES, null))
        set(value) = prefs.edit { putStringSet(KEY_CATEGORIES, value.map { it.name }.toSet()) }

    companion object {
        const val PREFS = "reto9_prefs"
        private const val KEY_RADIUS = "radius_km"
        private const val KEY_CATEGORIES = "categories"

        const val MIN_RADIUS_KM = 0.5f
        const val MAX_RADIUS_KM = 10f
        const val DEFAULT_RADIUS_KM = 1f

        fun clampRadius(km: Float): Float =
            if (km.isNaN()) DEFAULT_RADIUS_KM else km.coerceIn(MIN_RADIUS_KM, MAX_RADIUS_KM)

        /** Unknown names (e.g. from an older version) are ignored; nothing saved means the defaults. */
        fun decodeCategories(names: Set<String>?): Set<PlaceCategory> =
            names?.mapNotNull { name -> PlaceCategory.entries.firstOrNull { it.name == name } }?.toSet()
                ?: PlaceCategory.DEFAULT
    }
}
