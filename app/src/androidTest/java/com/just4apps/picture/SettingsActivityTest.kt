package com.just4apps.picture

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isNotChecked
import androidx.test.espresso.matcher.ViewMatchers.isNotEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.rule.GrantPermissionRule
import com.just4apps.picture.shared.utils.mediaPermissions
import org.hamcrest.Matchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsActivityTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*mediaPermissions())
    @get:Rule(order = 1)
    val device = TestDevice()

    @Test
    fun savedImages_areSelected_exceptDeletedOnes() {
        val photos = device.addPhotos(3)
        save(photos)
        device.deletePhoto(photos[0])

        openSettings()

        assertSelectedCount(2)
    }

    // the app may only hide its own photos, which needs Android 11
    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun unavailablePhoto_staysSaved() {
        val photos = device.addPhotos(2)
        save(photos)
        device.setTrashed(photos[0], true)
        val scenario = openSettings()
        assertSelectedCount(1)
        // what a rotation does
        scenario.recreate()
        waitForImages(scenario)

        onView(withId(R.id.btnSave)).perform(click())

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertEquals(photos.map { it.toString() }.toSet(), device.settings.getImagesUriList().toSet())
    }

    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun unavailablePhoto_isRemoved_byDeselectAll() {
        val photos = device.addPhotos(2)
        save(photos)
        device.setTrashed(photos[0], true)
        val scenario = openSettings()
        if (imageCount(scenario) > 1) {
            onView(withId(R.id.btnSelectAll)).perform(click())
        }
        onView(withId(R.id.btnSelectAll)).check(matches(withText(R.string.deselect_all))).perform(click())
        // what a rotation does
        scenario.recreate()
        waitForImages(scenario)

        toggleNewestPhoto(scenario)
        onView(withId(R.id.btnSave)).perform(click())

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertEquals(listOf(photos[1].toString()), device.settings.getImagesUriList())
    }

    @Test
    fun returningToTheScreen_showsNewPhotos_andKeepsTheSelection() {
        device.addPhotos(1)
        val scenario = openSettings()
        toggleNewestPhoto(scenario)
        val count = imageCount(scenario)

        scenario.moveToState(Lifecycle.State.CREATED)
        device.addPhotos(1)
        scenario.moveToState(Lifecycle.State.RESUMED)

        waitUntil("the new photo is shown") { imageCount(scenario) == count + 1 }
        assertSelectedCount(1)
    }

    @Test
    fun emptyGallery_showsAMessage() {
        val scenario = openSettings()
        assumeTrue("The device has photos", imageCount(scenario) == 0)
        onView(withId(R.id.noImagesMessage)).check(matches(isDisplayed()))

        scenario.moveToState(Lifecycle.State.CREATED)
        device.addPhotos(1)
        scenario.moveToState(Lifecycle.State.RESUMED)

        waitUntil("the photo is shown") { imageCount(scenario) == 1 }
        onView(withId(R.id.noImagesMessage)).check(matches(not(isDisplayed())))
    }

    @Test
    fun selectingAPhotoAndSaving_storesTheSettings() {
        val photos = device.addPhotos(2)
        val scenario = openSettings()

        toggleNewestPhoto(scenario)
        assertSelectedCount(1)
        onView(withId(R.id.imageTimeSeconds)).perform(replaceText("15"))
        closeSoftKeyboard()
        onView(withId(R.id.btnSave)).perform(click())

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertEquals(15, device.settings.getSecondsPerImage())
        val saved = device.settings.getImagesUriList()
        assertEquals(1, saved.size)
        assertTrue(Uri.parse(saved[0]) in photos)
    }

    @Test
    fun savingWithoutAnImage_showsAMessageAndSavesNothing() {
        openSettings()

        onView(withId(R.id.btnSave)).perform(click())

        onView(withText(R.string.no_images_selected_title)).check(matches(isDisplayed()))
        assertEquals(emptyList<String>(), device.settings.getImagesUriList())
    }

    @Test
    fun closingTheScreen_whileAMessageIsShown_doesNotCrash() {
        val scenario = openSettings()
        onView(withId(R.id.btnSave)).perform(click())
        onView(withText(R.string.no_images_selected_title)).check(matches(isDisplayed()))

        scenario.recreate()

        // the message closes itself after 6 seconds
        SystemClock.sleep(7_000)
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }

    @Test
    fun invalidSeconds_disableSave() {
        openSettings()

        onView(withId(R.id.imageTimeSeconds)).perform(replaceText("0"))
        onView(withId(R.id.btnSave)).check(matches(isNotEnabled()))

        onView(withId(R.id.imageTimeSeconds)).perform(replaceText("5"))
        onView(withId(R.id.btnSave)).check(matches(isEnabled()))
    }

    @Test
    fun unsavedSelection_survivesRecreation() {
        save(device.addPhotos(2))
        val scenario = openSettings()
        toggleNewestPhoto(scenario)
        assertSelectedCount(1)

        // what a rotation does
        scenario.recreate()
        waitForImages(scenario)

        assertSelectedCount(1)
    }

    @Test
    fun videoSettings_areOnByDefault_andSaved() {
        save(device.addPhotos(1))
        val scenario = openSettings()
        onView(withId(R.id.muteVideos)).check(matches(isChecked()))
        onView(withId(R.id.playVideosToEnd)).check(matches(isChecked()))

        onView(withId(R.id.muteVideos)).perform(click())
        // what a rotation does
        scenario.recreate()
        waitUntil("the images are loaded") { imageCount(scenario) > 0 }
        onView(withId(R.id.muteVideos)).check(matches(isNotChecked()))
        onView(withId(R.id.btnSave)).perform(click())

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertFalse(device.settings.getMuteVideos())
        assertTrue(device.settings.getPlayVideosToEnd())
    }

    @Test
    fun video_hasABadgeAndCanBeSelected() {
        device.addPhotos(1)
        // the gallery sorts by whole seconds
        SystemClock.sleep(1_100)
        val video = device.addVideo()
        val scenario = openSettings()

        toggleNewestPhoto(scenario)
        waitUntil("the video is selected") {
            scenario.read {
                val cell = newestCell(it)?.itemView
                val badge = cell?.findViewById<TextView>(R.id.videoBadge)
                badge?.text == "00:03" && badge.visibility == View.VISIBLE &&
                    cell.contentDescription.startsWith("Video 1 of")
            }
        }
        onView(withId(R.id.btnSave)).perform(click())

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertEquals(listOf(video.toString()), device.settings.getImagesUriList())
    }

    @Test
    fun selectAll_selectsAndDeselectsEveryPhoto() {
        val photos = device.addPhotos(3)
        val scenario = openSettings()
        val count = imageCount(scenario)

        onView(withId(R.id.btnSelectAll)).perform(click())
        assertSelectedCount(count)
        onView(withId(R.id.btnSelectAll)).check(matches(withText(R.string.deselect_all)))

        // not all are selected anymore, so the button selects again
        toggleNewestPhoto(scenario)
        onView(withId(R.id.btnSelectAll)).check(matches(withText(R.string.select_all)))
        onView(withId(R.id.btnSelectAll)).perform(click(), click())
        assertSelectedCount(0)

        onView(withId(R.id.btnSelectAll)).perform(click())
        onView(withId(R.id.btnSave)).perform(click())
        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertTrue(device.settings.getImagesUriList().containsAll(photos.map { it.toString() }))
    }

    @Test
    fun photos_areAnnouncedAsCheckboxes() {
        device.addPhotos(1)
        val scenario = openSettings()
        toggleNewestPhoto(scenario)

        waitUntil("the photo is announced as checked") {
            scenario.read {
                val cell = newestCell(it)?.itemView
                val info = cell?.createAccessibilityNodeInfo()?.let { node -> AccessibilityNodeInfoCompat.wrap(node) }
                info != null && info.isCheckable && info.isChecked && !cell.contentDescription.isNullOrEmpty()
            }
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun saveButton_staysAboveTheKeyboard() {
        val scenario = openSettings()

        onView(withId(R.id.imageTimeSeconds)).perform(click())

        fun keyboardHeight(activity: Activity) = ViewCompat.getRootWindowInsets(activity.window.decorView)!!
            .getInsets(WindowInsetsCompat.Type.ime()).bottom
        waitUntil("the keyboard is open") { scenario.read { keyboardHeight(it) > 0 } }
        waitUntil("Save is above the keyboard") {
            scenario.read {
                val rect = Rect()
                val isVisible = it.findViewById<View>(R.id.btnSave).getGlobalVisibleRect(rect)
                isVisible && rect.bottom <= it.window.decorView.height - keyboardHeight(it)
            }
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 35)
    fun content_staysBelowTheCameraCutout() {
        val overlay = "com.android.internal.display.cutout.emulation.tall"
        device.shell("cmd overlay enable-exclusive --category $overlay")
        try {
            val scenario = openSettings()
            fun cutoutHeight(activity: Activity) = ViewCompat.getRootWindowInsets(activity.window.decorView)!!
                .getInsets(WindowInsetsCompat.Type.displayCutout()).top
            waitUntil("the display has a cutout") { scenario.read { cutoutHeight(it) > 0 } }
            waitUntil("the first text is below it") {
                scenario.read {
                    val position = IntArray(2)
                    it.findViewById<View>(R.id.imageTimeSecondsTitle).getLocationInWindow(position)
                    position[1] >= cutoutHeight(it)
                }
            }
        } finally {
            device.shell("cmd overlay disable $overlay")
        }
    }

    @Test
    fun back_whenOpenedFromTheSlideShow_closesWithoutSaving() {
        val photos = device.addPhotos(2)
        save(photos)
        val scenario = openSettings(isFromSlideShow = true)
        toggleNewestPhoto(scenario)

        pressBackUnconditionally()

        waitUntil("the screen closes") { scenario.state == Lifecycle.State.DESTROYED }
        assertEquals(photos.map { it.toString() }, device.settings.getImagesUriList())
    }

    @Test
    fun back_otherwise_needsASecondPress() {
        val scenario = openSettings()

        pressBackUnconditionally()
        assertEquals(Lifecycle.State.RESUMED, scenario.state)

        pressBackUnconditionally()
        waitUntil("the app closes") { scenario.state == Lifecycle.State.DESTROYED }
    }

    private fun save(photos: List<Uri>) {
        device.settings.setSecondsPerImage(60)
        device.settings.setImagesUriList(photos.map { it.toString() })
    }

    private fun openSettings(isFromSlideShow: Boolean = false): ActivityScenario<SettingsActivity> {
        val scenario = ActivityScenario.launch<SettingsActivity>(
            Intent(device.context, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_OPENED_FROM_SLIDE_SHOW, isFromSlideShow)
        )
        waitForImages(scenario)
        return scenario
    }

    // the count is shown once the images are loaded
    private fun waitForImages(scenario: ActivityScenario<SettingsActivity>) =
        waitUntil("the images are loaded") {
            scenario.read { it.findViewById<TextView>(R.id.recyclerViewTitle).text.isNotEmpty() }
        }

    // the newest image is first, so it's one the test added
    private fun toggleNewestPhoto(scenario: ActivityScenario<SettingsActivity>) {
        waitUntil("the first image is shown") { scenario.read { newestCell(it) != null } }
        scenario.onActivity { newestCell(it)!!.itemView.performClick() }
    }

    private fun newestCell(activity: SettingsActivity) =
        activity.findViewById<RecyclerView>(R.id.recyclerView).findViewHolderForAdapterPosition(0)

    private fun imageCount(scenario: ActivityScenario<SettingsActivity>) =
        scenario.read { it.findViewById<RecyclerView>(R.id.recyclerView).adapter!!.itemCount }

    private fun assertSelectedCount(count: Int) {
        onView(withId(R.id.recyclerViewTitle)).check(matches(withText(device.context.getString(R.string.select_images, count))))
    }
}
