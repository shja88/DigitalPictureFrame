package com.just4apps.picture.shared.database

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class KeyValueDalTest {

    // uses its own database file, to leave the app's settings alone
    private class TestContext(base: Context) : ContextWrapper(base) {
        override fun getDatabasePath(name: String): File = super.getDatabasePath("test_$name")

        override fun openOrCreateDatabase(
            name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?
        ): SQLiteDatabase {
            val file = getDatabasePath(name)
            file.parentFile?.mkdirs()
            return SQLiteDatabase.openOrCreateDatabase(file.path, factory, errorHandler)
        }
    }

    private lateinit var context: Context
    private lateinit var dal: KeyValueDal

    @Before
    fun setUp() {
        context = TestContext(InstrumentationRegistry.getInstrumentation().targetContext)
        SQLiteDatabase.deleteDatabase(context.getDatabasePath("app_database.db"))
        dal = KeyValueDal(context)
    }

    @Test
    fun missingKey_returnsNullOrDefault() {
        assertNull(dal.getInt("key"))
        assertEquals(7, dal.getIntOrDefault("key", 7))
        assertEquals(listOf("a"), dal.getListOrDefault("key", listOf("a")))
    }

    @Test
    fun values_areReadBackAsWritten() {
        dal.upsertInt("int", -5)
        dal.upsertLong("long", Long.MAX_VALUE)
        dal.upsertDouble("double", 1.25)
        dal.upsertBoolean("bool", true)
        dal.upsertString("string", "it's \"quoted\" ✓")
        dal.upsertJsonObj("json", JSONObject().put("a", 1))

        assertEquals(-5, dal.getInt("int"))
        assertEquals(Long.MAX_VALUE, dal.getLong("long"))
        assertEquals(1.25, dal.getDouble("double")!!, 0.0)
        assertEquals(true, dal.getBoolean("bool"))
        assertEquals("it's \"quoted\" ✓", dal.getString("string"))
        assertEquals(1, dal.getJsonObj("json")!!.getInt("a"))
    }

    @Test
    fun lists_keepTheirOrder() {
        val list = listOf("content://media/2", "content://media/1", "with,comma", "")
        dal.upsertList("list", list)
        assertEquals(list, dal.getList("list"))

        dal.upsertList("list", emptyList())
        assertEquals(emptyList<String>(), dal.getList("list"))
    }

    @Test
    fun hugeLists_canBeRead() {
        // more than the 2 MB that Android can read at once
        val list = List(60_000) { "content://media/external/images/media/${1_000_000_000L + it}" }
        dal.upsertList("list", list)
        assertEquals(list, dal.getList("list"))

        val emojis = "\uD83D\uDDBC".repeat(300_000)
        dal.upsertString("emojis", emojis)
        assertEquals(emojis, dal.getString("emojis"))
    }

    @Test
    fun values_arePersistent() {
        dal.upsertInt("key", 3)
        assertEquals(3, KeyValueDal(context).getInt("key"))
    }

    @Test
    fun upsert_replacesAndInsertRejectsExistingKey() {
        dal.insertInt("key", 1)
        dal.upsertInt("key", 2)
        assertEquals(2, dal.getInt("key"))
        assertThrows(SQLiteConstraintException::class.java) { dal.insertInt("key", 3) }
        assertEquals(2, dal.getInt("key"))
    }

    @Test
    fun readingAnotherType_throws() {
        dal.upsertString("key", "1")
        assertThrows(KeyValueDbException::class.java) { dal.getInt("key") }
    }

    @Test
    fun hasAllAndDelete() {
        dal.upsertInt("a", 1)
        assertFalse(dal.hasAll(listOf("a", "b")))
        dal.upsertInt("b", 1)
        assertTrue(dal.hasAll(listOf("a", "b")))

        assertEquals(1, dal.delete("a"))
        assertEquals(0, dal.delete("a"))
        assertFalse(dal.hasAll(listOf("a", "b")))
    }
}
