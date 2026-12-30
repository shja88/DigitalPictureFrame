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
import androidx.annotation.RequiresApi
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.just4apps.picture.shared.database.KeyValueDal
import java.io.File
import org.junit.rules.ExternalResource

/** Clears the app's settings around each test, and removes the photos and screens the test added. */
class TestDevice : ExternalResource() {
    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    val settings by lazy { KeyValueBl(context) }
    // and videos
    private val photos = mutableListOf<Uri>()

    override fun before() {
        // the system's "Viewing full screen" message would cover the app
        shell("settings put secure immersive_mode_confirmations confirmed")
        // emulators have a hardware keyboard, which hides the one on the screen
        shell("settings put secure show_ime_with_hard_keyboard 1")
        // The app's data was just cleared. Android reports that with a broadcast, and the gallery then forgets
        // which photos the app owns. Let it finish before adding photos.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            shell("timeout 20 am wait-for-broadcast-idle")
        }
        clearSettings()
    }

    override fun after() {
        finishAllActivities()
        photos.toList().forEach { deletePhoto(it) }
        clearSettings()
    }

    fun addPhotos(count: Int): List<Uri> = List(count) { addPhoto() }

    fun addPhoto(isReadable: Boolean = true): Uri {
        val name = "picture_frame_test_${System.nanoTime()}.png"
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            }
            context.contentResolver.insert(collection, values)!!.also { uri ->
                context.contentResolver.openOutputStream(uri)!!.use {
                    if (isReadable) {
                        Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
                    } else {
                        it.write(ByteArray(1_000) { 1 })
                    }
                }
            }
        } else {
            // the app can't write to the gallery on these versions, but the shell can. The entry is enough,
            // without a file the photo is never readable.
            val path = "/sdcard/Pictures/$name"
            shell("content insert --uri $collection --bind _data:s:$path --bind mime_type:s:image/png")
            findByPath(collection, path)
        }
        photos += uri
        return uri
    }

    fun addVideo(isPlayable: Boolean = true): Uri {
        val name = "picture_frame_test_${System.nanoTime()}.mp4"
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val bytes = if (isPlayable) {
            InstrumentationRegistry.getInstrumentation().context.assets.open("video.mp4").use { it.readBytes() }
        } else {
            ByteArray(1_000) { 1 }
        }
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            }
            context.contentResolver.insert(collection, values)!!.also { uri ->
                context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
            }
        } else {
            val file = File(context.getExternalFilesDir(null), name)
            file.writeBytes(bytes)
            val duration = if (isPlayable) "--bind duration:i:3000" else ""
            shell("content insert --uri $collection --bind _data:s:${file.path} --bind mime_type:s:video/mp4 $duration")
            findByPath(collection, file.path)
        }
        photos += uri
        return uri
    }

    private fun findByPath(collection: Uri, path: String): Uri = context.contentResolver.query(
        collection, arrayOf(MediaStore.MediaColumns._ID), "_data = ?", arrayOf(path), null
    )!!.use {
        check(it.moveToFirst()) { "$path wasn't added" }
        ContentUris.withAppendedId(collection, it.getLong(0))
    }

    fun deletePhoto(uri: Uri) {
        shell("content delete --uri $uri")
        photos -= uri
    }

    // takes a photo away for a while, like disconnecting an SD card does
    @RequiresApi(Build.VERSION_CODES.R)
    fun setTrashed(uri: Uri, isTrashed: Boolean) {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, if (isTrashed) 1 else 0) }
        context.contentResolver.update(uri, values, null, null)
    }

    private fun clearSettings() {
        val dal = KeyValueDal(context)
        dal.delete(KeyValueBl.IMAGES_URI_KEY)
        dal.delete(KeyValueBl.SECONDS_PER_IMAGE_KEY)
        dal.delete(KeyValueBl.MUTE_VIDEOS_KEY)
        dal.delete(KeyValueBl.PLAY_VIDEOS_TO_END_KEY)
        dal.delete(KeyValueBl.PERMISSION_DENIED_KEY)
    }

    fun shell(command: String) {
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
