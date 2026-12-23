package com.just4apps.picture.shared.database

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

open class KeyValueDal(context: Context) {
    private val dbHelper = KeyValueDbHelper(context)

    @Suppress("unused")
    fun get(key: String): KeyValueDto? = dbHelper.get(key)

    @Suppress("unused")
    private fun getValidated(key: String, type: String): KeyValueDto? {
        val result = get(key) ?: return null
        if (result.rowValueType != type) {
            val errorMsg =
                "DB key $key expected to be type $type, found instead type ${result.rowValueType}"
            Log.e("just4apps_com_${this::class.simpleName}", errorMsg)
            throw KeyValueDbException(errorMsg)
        }
        return result
    }

    @Suppress("unused")
    fun delete(key: String): Int = dbHelper.delete(key)

    @Suppress("unused")
    fun hasAll(keys: List<String>): Boolean = keys.none { key ->
        get(key) == null
    }

    /****************Int****************/

    @Suppress("unused")
    fun getInt(key: String): Int? = getValidated(key, INT)?.rowValue?.toIntOrNull()

    @Suppress("unused")
    fun getIntOrDefault(key: String, default: Int): Int = getInt(key) ?: default

    @Suppress("unused")
    fun upsertInt(key: String, value: Int): Long = dbHelper.upsert(key, value.toString(), INT)

    @Suppress("unused")
    fun insertInt(key: String, value: Int): Long = dbHelper.insert(key, value.toString(), INT)

    /****************Long****************/

    @Suppress("unused")
    fun getLong(key: String): Long? = getValidated(key, LONG)?.rowValue?.toLongOrNull()

    @Suppress("unused")
    fun getLongOrDefault(key: String, default: Long): Long = getLong(key) ?: default

    @Suppress("unused")
    fun upsertLong(key: String, value: Long): Long = dbHelper.upsert(key, value.toString(), LONG)

    @Suppress("unused")
    fun insertLong(key: String, value: Long): Long = dbHelper.insert(key, value.toString(), LONG)

    /****************Float****************/

    @Suppress("unused")
    fun getFloat(key: String): Float? = getValidated(key, FLOAT)?.rowValue?.toFloatOrNull()

    @Suppress("unused")
    fun getFloatOrDefault(key: String, default: Float): Float = getFloat(key) ?: default

    @Suppress("unused")
    fun upsertFloat(key: String, value: Float): Long = dbHelper.upsert(key, value.toString(), FLOAT)

    @Suppress("unused")
    fun insertFloat(key: String, value: Float): Long = dbHelper.insert(key, value.toString(), FLOAT)

    /****************Double****************/

    @Suppress("unused")
    fun getDouble(key: String): Double? = getValidated(key, DOUBLE)?.rowValue?.toDoubleOrNull()

    @Suppress("unused")
    fun getDoubleOrDefault(key: String, default: Double): Double = getDouble(key) ?: default

    @Suppress("unused")
    fun upsertDouble(key: String, value: Double): Long = dbHelper.upsert(key, value.toString(), DOUBLE)

    @Suppress("unused")
    fun insertDouble(key: String, value: Double): Long = dbHelper.insert(key, value.toString(), DOUBLE)

    /****************Boolean****************/

    @Suppress("unused")
    fun getBoolean(key: String): Boolean? = getValidated(key, BOOL)?.rowValue?.toBooleanStrictOrNull()

    @Suppress("unused")
    fun getBooleanOrDefault(key: String, default: Boolean): Boolean = getBoolean(key) ?: default

    @Suppress("unused")
    fun upsertBoolean(key: String, value: Boolean): Long = dbHelper.upsert(key, value.toString(), BOOL)

    @Suppress("unused")
    fun insertBoolean(key: String, value: Boolean): Long = dbHelper.insert(key, value.toString(), BOOL)

    /****************Char****************/

    @Suppress("unused")
    fun getCharacter(key: String): Char? = getValidated(key, CHAR)?.rowValue?.firstOrNull()

    @Suppress("unused")
    fun getCharacterOrDefault(key: String, default: Char): Char = getCharacter(key) ?: default

    @Suppress("unused")
    fun upsertCharacter(key: String, value: Char): Long = dbHelper.upsert(key, value.toString(), CHAR)

    @Suppress("unused")
    fun insertCharacter(key: String, value: Char): Long = dbHelper.insert(key, value.toString(), CHAR)

    /****************String****************/

    @Suppress("unused")
    fun getString(key: String): String? = getValidated(key, STRING)?.rowValue

    @Suppress("unused")
    fun getStringOrDefault(key: String, default: String): String = getString(key) ?: default

    @Suppress("unused")
    fun upsertString(key: String, value: String): Long = dbHelper.upsert(key, value, STRING)

    @Suppress("unused")
    fun insertString(key: String, value: String): Long = dbHelper.insert(key, value, STRING)

    /****************JSONObject****************/

    @Suppress("unused")
    fun getJsonObj(key: String): JSONObject? = getValidated(key, JSON_OBJ)?.rowValue?.let {
        try {
            JSONObject(it)
        } catch (e: Exception) {
            null
        }
    }

    @Suppress("unused")
    fun getJsonObjOrDefault(key: String, default: JSONObject): JSONObject = getJsonObj(key) ?: default

    @Suppress("unused")
    fun upsertJsonObj(key: String, value: JSONObject): Long = dbHelper.upsert(key, value.toString(), JSON_OBJ)

    @Suppress("unused")
    fun insertJsonObj(key: String, value: JSONObject): Long = dbHelper.insert(key, value.toString(), JSON_OBJ)

    /****************JSONArray****************/

    @Suppress("unused")
    fun getJsonArr(key: String): JSONArray? = getValidated(key, JSON_ARR)?.rowValue?.let {
        try {
            JSONArray(it)
        } catch (e: Exception) {
            null
        }
    }

    @Suppress("unused")
    fun getJsonArrOrDefault(key: String, default: JSONArray): JSONArray = getJsonArr(key) ?: default

    @Suppress("unused")
    fun upsertJsonArr(key: String, value: JSONArray): Long = dbHelper.upsert(key, value.toString(), JSON_ARR)

    @Suppress("unused")
    fun insertJsonArr(key: String, value: JSONArray): Long = dbHelper.insert(key, value.toString(), JSON_ARR)

    /****************List****************/

    private fun toJsonArray(list: List<String>): JSONArray {
        val jsonArray = JSONArray()
        for (item in list) {
            jsonArray.put(item)
        }
        return jsonArray
    }

    @Suppress("unused")
    fun getList(key: String): List<String>? = getJsonArr(key)?.let {
        val list = mutableListOf<String>()
        for (i in 0 until it.length()) {
            list.add(it.getString(i))
        }
        list
    }

    @Suppress("unused")
    fun getListOrDefault(key: String, default: List<String>): List<String> = getList(key) ?: default

    @Suppress("unused")
    fun upsertList(key: String, value: List<String>): Long = upsertJsonArr(key, toJsonArray(value))

    @Suppress("unused")
    fun insertList(key: String, value: List<String>): Long = insertJsonArr(key, toJsonArray(value))
}
