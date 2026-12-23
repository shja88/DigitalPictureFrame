package com.just4apps.picture

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBackUnconditionally
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isNotEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.just4apps.picture.shared.utils.imagePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsActivityTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*imagePermissions())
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

        onView(withText("No images selected")).check(matches(isDisplayed()))
        assertEquals(emptyList<String>(), device.settings.getImagesUriList())
    }

    @Test
    fun closingTheScreen_whileAMessageIsShown_doesNotCrash() {
        val scenario = openSettings()
        onView(withId(R.id.btnSave)).perform(click())
        onView(withText("No images selected")).check(matches(isDisplayed()))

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
        fun newest(activity: SettingsActivity) =
            activity.findViewById<RecyclerView>(R.id.recyclerView).findViewHolderForAdapterPosition(0)
        waitUntil("the first image is shown") { scenario.read { newest(it) != null } }
        scenario.onActivity { newest(it)!!.itemView.performClick() }
    }

    private fun assertSelectedCount(count: Int) {
        onView(withId(R.id.recyclerViewTitle)).check(matches(withText("Select Images (Selected $count):")))
    }
}
