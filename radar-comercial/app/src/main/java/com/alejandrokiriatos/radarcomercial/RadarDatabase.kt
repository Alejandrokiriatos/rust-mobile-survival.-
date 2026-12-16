package com.alejandrokiriatos.radarcomercial

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class RadarMatch(
    val id: Long,
    val requestedTerm: String,
    val detectedPhrase: String,
    val sourceApp: String,
    val sourceGroup: String,
    val content: String,
    val createdAt: Long
)

class RadarDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "radar_comercial.db", null, 1) {

    companion object {
        @Volatile private var instance: RadarDatabase? = null
        fun get(context: Context): RadarDatabase = instance ?: synchronized(this) {
            instance ?: RadarDatabase(context).also { instance = it }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE keywords (
            id INTEGER PRIMARY KEY AUTOINCREMENT, term TEXT NOT NULL UNIQUE, aliases TEXT NOT NULL
        )""")
        db.execSQL("""CREATE TABLE matches (
            id INTEGER PRIMARY KEY AUTOINCREMENT, source_key TEXT NOT NULL UNIQUE,
            requested_term TEXT NOT NULL, detected_phrase TEXT NOT NULL,
            source_app TEXT NOT NULL, source_group TEXT NOT NULL, content TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Migraciones futuras sin borrar el historial.
    }

    fun addKeyword(term: String): Boolean {
        val clean = term.trim()
        if (clean.isBlank()) return false
        val values = ContentValues().apply {
            put("term", clean)
            put("aliases", KeywordMatcher.aliasesFor(clean).joinToString("|"))
        }
        return writableDatabase.insertWithOnConflict(
            "keywords", null, values, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    fun deleteKeyword(id: Long) {
        writableDatabase.delete("keywords", "id=?", arrayOf(id.toString()))
    }

    fun keywords(): List<RadarKeyword> {
        val result = mutableListOf<RadarKeyword>()
        readableDatabase.query("keywords", null, null, null, null, null, "term COLLATE NOCASE")
            .use { cursor ->
                while (cursor.moveToNext()) result += RadarKeyword(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("term")),
                    cursor.getString(cursor.getColumnIndexOrThrow("aliases")).split("|").filter { it.isNotBlank() }
                )
            }
        return result
    }

    fun insertMatch(
        sourceKey: String, hit: KeywordHit, sourceApp: String, sourceGroup: String,
        content: String, createdAt: Long
    ): Boolean {
        val values = ContentValues().apply {
            put("source_key", sourceKey)
            put("requested_term", hit.requestedTerm)
            put("detected_phrase", hit.detectedPhrase)
            put("source_app", sourceApp)
            put("source_group", sourceGroup)
            put("content", content.take(4000))
            put("created_at", createdAt)
        }
        return writableDatabase.insertWithOnConflict(
            "matches", null, values, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    fun matches(limit: Int = 40): List<RadarMatch> {
        val result = mutableListOf<RadarMatch>()
        readableDatabase.query(
            "matches", null, null, null, null, null, "created_at DESC", limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) result += RadarMatch(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("requested_term")),
                cursor.getString(cursor.getColumnIndexOrThrow("detected_phrase")),
                cursor.getString(cursor.getColumnIndexOrThrow("source_app")),
                cursor.getString(cursor.getColumnIndexOrThrow("source_group")),
                cursor.getString(cursor.getColumnIndexOrThrow("content")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at"))
            )
        }
        return result
    }
}
