package co.edu.unal.reto8

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * The SQLite database of the directory (CRUD + search), built on SQLiteOpenHelper
 * exactly like the tutorial of the challenge. Call it from a background thread.
 */
class CompanyDatabase private constructor(context: Context, dbName: String?) :
    SQLiteOpenHelper(context, dbName, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                $ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $NAME TEXT NOT NULL,
                $NAME_KEY TEXT NOT NULL,
                $URL TEXT NOT NULL DEFAULT '',
                $PHONE TEXT NOT NULL DEFAULT '',
                $EMAIL TEXT NOT NULL DEFAULT '',
                $PRODUCTS TEXT NOT NULL DEFAULT '',
                $CLASSIFICATION INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_${TABLE}_$NAME_KEY ON $TABLE($NAME_KEY)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Only version 1 exists. A real upgrade would migrate the rows instead of dropping them.
        db.execSQL("DROP TABLE IF EXISTS $TABLE")
        onCreate(db)
    }

    /** CREATE: returns the new row id, or -1 if it could not be inserted. */
    fun insert(company: Company): Long = writableDatabase.insert(TABLE, null, company.toValues())

    /** UPDATE: returns how many rows were changed (1 if the company exists). */
    fun update(company: Company): Int =
        writableDatabase.update(TABLE, company.toValues(), "$ID = ?", arrayOf(company.id.toString()))

    /** DELETE: returns how many rows were removed. */
    fun delete(id: Long): Int = writableDatabase.delete(TABLE, "$ID = ?", arrayOf(id.toString()))

    /** RETRIEVE one company. */
    fun get(id: Long): Company? =
        readableDatabase.query(TABLE, null, "$ID = ?", arrayOf(id.toString()), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) cursor.toCompany() else null
        }

    /**
     * RETRIEVE the list, optionally filtered. [name] matches any part of the name without
     * caring about case or accents; [classificationMask] keeps the companies that have AT LEAST
     * ONE of the selected classifications (0 means "all"). Both filters are combined with AND.
     */
    fun search(name: String = "", classificationMask: Int = 0): List<Company> {
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()

        val key = CompanyRules.searchKey(name)
        if (key.isNotEmpty()) {
            where += "$NAME_KEY LIKE ? ESCAPE '\\'"
            args += "%${escapeLike(key)}%"
        }
        val mask = classificationMask and Classification.ALL_BITS
        if (mask != 0) where += "($CLASSIFICATION & $mask) != 0"

        val selection = where.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        return readableDatabase.query(
            TABLE, null, selection, args.takeIf { it.isNotEmpty() }?.toTypedArray(),
            null, null, "$NAME_KEY ASC, $ID ASC"
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.toCompany()) }
        }
    }

    private fun Company.toValues() = ContentValues().apply {
        put(NAME, name.trim())
        put(NAME_KEY, CompanyRules.searchKey(name))
        put(URL, url.trim())
        put(PHONE, phone.trim())
        put(EMAIL, email.trim())
        put(PRODUCTS, products.trim())
        put(CLASSIFICATION, classification and Classification.ALL_BITS)
    }

    private fun Cursor.toCompany() = Company(
        id = getLong(getColumnIndexOrThrow(ID)),
        name = getString(getColumnIndexOrThrow(NAME)),
        url = getString(getColumnIndexOrThrow(URL)),
        phone = getString(getColumnIndexOrThrow(PHONE)),
        email = getString(getColumnIndexOrThrow(EMAIL)),
        products = getString(getColumnIndexOrThrow(PRODUCTS)),
        classification = getInt(getColumnIndexOrThrow(CLASSIFICATION))
    )

    companion object {
        private const val VERSION = 1
        private const val DB_NAME = "companies.db"

        private const val TABLE = "companies"
        private const val ID = "id"
        private const val NAME = "name"
        private const val NAME_KEY = "name_key"
        private const val URL = "url"
        private const val PHONE = "phone"
        private const val EMAIL = "email"
        private const val PRODUCTS = "products"
        private const val CLASSIFICATION = "classification"

        @Volatile
        private var instance: CompanyDatabase? = null

        /** The one database of the app. */
        fun get(context: Context): CompanyDatabase =
            instance ?: synchronized(this) {
                instance ?: CompanyDatabase(context.applicationContext, DB_NAME).also { instance = it }
            }

        /** A throw-away database that lives in memory, used by the tests. */
        fun inMemory(context: Context): CompanyDatabase = CompanyDatabase(context, null)

        /** % and _ are wildcards in LIKE; escape them so the user can search for them literally. */
        fun escapeLike(text: String): String =
            text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    }
}
