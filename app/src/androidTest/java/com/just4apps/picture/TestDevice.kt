package com.just4apps.picture

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.just4apps.picture.shared.database.KeyValueDal
import org.junit.rules.ExternalResource

/** Clears the app's settings around each test, and removes the photos and screens the test added. */
class TestDevice : ExternalResource() {
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    val settings by lazy { KeyValueBl(context) }
    private val photos = mutableListOf<Uri>()

    override fun before() {
        // the system's "Viewing full screen" message would cover the app
        shell("settings put secure immersive_mode_confirmations confirmed")
        clearSettings()
    }

    override fun after() {
        finishAllActivities()
        photos.toList().forEach { deletePhoto(it) }
        clearSettings()
    }

    fun addPhotos(count: Int): List<Uri> = List(count) { addPhoto() }

    private fun addPhoto(): Uri {
        val name = "picture_frame_test_${System.nanoTime()}.png"
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            }
            context.contentResolver.insert(collection, values)!!.also { uri ->
                context.contentResolver.openOutputStream(uri)!!.use {
                    Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        } else {
            // the app can't write to the gallery on these versions, but the shell can. The entry is enough.
            val path = "/sdcard/Pictures/$name"
            shell("content insert --uri $collection --bind _data:s:$path --bind mime_type:s:image/png")
            context.contentResolver.query(
                collection, arrayOf(MediaStore.Images.Media._ID), "_data = ?", arrayOf(path), null
            )!!.use {
                check(it.moveToFirst()) { "The test photo wasn't added" }
                ContentUris.withAppendedId(collection, it.getLong(0))
            }
        }
        photos += uri
        return uri
    }

    fun deletePhoto(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.delete(uri, null, null)
        } else {
            shell("content delete --uri $uri")
        }
        photos -= uri
    }

    private fun clearSettings() {
        val dal = KeyValueDal(context)
        dal.delete(KeyValueBl.IMAGES_URI_KEY)
        dal.delete(KeyValueBl.SECONDS_PER_IMAGE_KEY)
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        // reading to the end waits for the command to finish
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun finishAllActivities() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val monitor = ActivityLifecycleMonitorRegistry.getInstance()
            Stage.values().filter { it != Stage.DESTROYED }
                .flatMap { monitor.getActivitiesInStage(it) }
                .forEach { it.finish() }
        }
        instrumentation.waitForIdleSync()
    }
}

fun waitUntil(description: String, timeoutMs: Long = 10_000, condition: () -> Boolean) {
    val end = SystemClock.uptimeMillis() + timeoutMs
    while (!condition()) {
        if (SystemClock.uptimeMillis() > end) {
            throw AssertionError("Timed out waiting until $description")
        }
        SystemClock.sleep(50)
    }
}

fun <A : Activity, T> ActivityScenario<A>.read(block: (A) -> T): T {
    var result: Result<T>? = null
    onActivity { activity -> result = runCatching { block(activity) } }
    return result!!.getOrThrow()
}

fun resumedActivity(): Activity? {
    var activity: Activity? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()
    }
    return activity
}
