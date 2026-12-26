package com.just4apps.picture.shared.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class KeyValueDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "app_database.db"
        private const val DATABASE_VERSION = 1

        private const val CHUNK_LENGTH = 250_000

        const val TABLE_NAME = "key_value"
        const val COLUMN_KEY = "key"
        const val COLUMN_VALUE = "value"
        const val COLUMN_VALUE_TYPE = "value_type"

        private val SQL_CREATE_TABLE = """
            CREATE TABLE $TABLE_NAME (
                ${COLUMN_KEY} TEXT PRIMARY KEY,
                ${COLUMN_VALUE} TEXT,
                ${COLUMN_VALUE_TYPE} TEXT
            )
        """.trimIndent()

        @Suppress("unused")
        private const val SQL_DROP_TABLE = "DROP TABLE IF EXISTS $TABLE_NAME"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(SQL_CREATE_TABLE)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        //db.execSQL(SQL_DROP_TABLE)
        //onCreate(db)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onUpgrade(db, oldVersion, newVersion)
    }

    // A value over about 2 MB, such as a list of many thousands of images, can't be read at once
    private fun readValue(db: SQLiteDatabase, key: String): String {
        val value = StringBuilder()
        var start = 1
        do {
            val chunk = db.rawQuery(
                "SELECT substr($COLUMN_VALUE, $start, $CHUNK_LENGTH) FROM $TABLE_NAME WHERE $COLUMN_KEY = ?",
                arrayOf(key)
            ).use { if (it.moveToFirst()) it.getString(0) else "" }
            value.append(chunk)
            // SQLite counts an emoji as one character, Kotlin as two
            val length = chunk.codePointCount(0, chunk.length)
            start += length
        } while (length == CHUNK_LENGTH)
        return value.toString()
    }

    fun get(key: String): KeyValueDto? {
        val db = readableDatabase
        // a transaction, so the value can't change between its chunks
        db.beginTransactionNonExclusive()
        try {
            val valueType = db.query(
                TABLE_NAME, arrayOf(COLUMN_VALUE_TYPE), "$COLUMN_KEY = ?", arrayOf(key), null, null, null
            ).use { if (it.moveToFirst()) it.getString(0) else return null }
            return KeyValueDto(key, readValue(db, key), valueType)
        } finally {
            db.endTransaction()
        }
    }

    fun insert(key: String, value: String, valueType: String): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_KEY, key)
            put(COLUMN_VALUE, value)
            put(COLUMN_VALUE_TYPE, valueType)
        }
        return db.insertOrThrow(TABLE_NAME, null, values)
    }

    fun delete(key: String): Int {
        val db = writableDatabase
        return db.delete(
            TABLE_NAME,
            "$COLUMN_KEY = ?",
            arrayOf(key)
        )
    }

    fun upsert(key: String, value: String, valueType: String): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_KEY, key)
            put(COLUMN_VALUE, value)
            put(COLUMN_VALUE_TYPE, valueType)
        }
        return db.insertWithOnConflict(
            TABLE_NAME,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}
