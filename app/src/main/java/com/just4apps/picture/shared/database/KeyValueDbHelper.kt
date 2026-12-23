package com.just4apps.picture.shared.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class KeyValueDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "app_database.db"
        private const val DATABASE_VERSION = 1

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

    fun get(key: String): KeyValueDto? {
        val db = readableDatabase
        val cursor: Cursor = db.query(
            TABLE_NAME,
            arrayOf(
                COLUMN_KEY,
                COLUMN_VALUE,
                COLUMN_VALUE_TYPE
            ),
            "$COLUMN_KEY = ?",
            arrayOf(key),
            null,
            null,
            null
        )

        cursor.use {
            if (it.moveToFirst()) {
                val rowKey = it.getString(it.getColumnIndexOrThrow(COLUMN_KEY))
                val rowValue = it.getString(it.getColumnIndexOrThrow(COLUMN_VALUE))
                val rowValueType = it.getString(it.getColumnIndexOrThrow(COLUMN_VALUE_TYPE))
                return KeyValueDto(rowKey, rowValue, rowValueType)
            }
        }
        return null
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
