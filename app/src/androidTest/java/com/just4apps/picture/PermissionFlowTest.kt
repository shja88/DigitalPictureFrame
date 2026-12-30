package com.just4apps.picture

import android.Manifest
import android.os.Build
import android.widget.Button
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.just4apps.picture.shared.PermissionActivity
import com.just4apps.picture.shared.utils.hasFullMediaAccess
import com.just4apps.picture.shared.utils.hasMediaAccess
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Needs a fresh app for each test, which the test orchestrator takes care of. */
@RunWith(AndroidJUnit4::class)
class PermissionFlowTest {
    @get:Rule
    val device = TestDevice()
    private val uiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before
    fun startWithoutAccess() {
        assumeFalse("Run with the test orchestrator", device.context.hasMediaAccess())
    }

    @Test
    fun allowing_opensSettings() {
        requestAccess()
        tapInPrompt("permission_allow_all_button|permission_allow_button")

        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
    }

    @Test
    fun denyingOnce_explainsAndCanBeRetried() {
        requestAccess()
        tapInPrompt("permission_deny_button")

        onView(withText(R.string.permission_denied_message)).inRoot(isDialog()).check(matches(isDisplayed()))
        assertTrue(resumedActivity() is PermissionActivity)
        onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click())

        onView(withId(R.id.requestPermissionButton)).perform(click())
        tapInPrompt("permission_allow_all_button|permission_allow_button")
        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
    }

    // on older versions, Back doesn't close the prompt
    @Test
    @SdkSuppress(minSdkVersion = 30)
    fun closingThePrompt_canBeRetried() {
        requestAccess()
        val prompt = By.res(Pattern.compile(".*:id/permission_deny_button"))
        assertNotNull(uiDevice.wait(Until.findObject(prompt), TIMEOUT_MS))
        uiDevice.pressBack()

        assertTrue(uiDevice.wait(Until.gone(prompt), TIMEOUT_MS))
        onView(withText(R.string.permission_denied_message)).inRoot(isDialog()).check(matches(isDisplayed()))
    }

    @Test
    fun denyingForGood_offersTheSystemSettings() {
        requestAccess()
        tapInPrompt("permission_deny_button")
        onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click())

        onView(withId(R.id.requestPermissionButton)).perform(click())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            tapInPrompt("do_not_ask_checkbox")
        }
        tapInPrompt("permission_deny_and_dont_ask_again_button|permission_deny_button")

        onView(withText(R.string.open_system_settings)).inRoot(isDialog()).perform(click())
        assertTrue(uiDevice.wait(Until.hasObject(By.pkg("com.android.settings")), TIMEOUT_MS))
        uiDevice.pressBack()
    }

    @Test
    @SdkSuppress(minSdkVersion = 34)
    fun limitedAccess_preselectsThePhotosAndOffersMore() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            device.context.packageName, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        // the app can always see the photos it added itself
        device.addPhotos(2)

        ActivityScenario.launch(PermissionActivity::class.java)
        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
        waitUntil("the photos are loaded") {
            resumedActivity()!!.findViewById<RecyclerView>(R.id.recyclerView).adapter!!.itemCount == 2
        }

        onView(withId(R.id.recyclerViewTitle))
            .check(matches(withText(device.context.getString(R.string.select_images, 2))))
        onView(withId(R.id.btnMorePhotos)).check(matches(isDisplayed()))
        assertEquals(
            device.context.getString(R.string.choose_more_photos),
            resumedActivity()!!.findViewById<Button>(R.id.btnMorePhotos).text
        )
    }

    // access that was given to a version of the app without videos
    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun accessToPhotosOnly_isExtendedToVideos() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            device.context.packageName, Manifest.permission.READ_MEDIA_IMAGES
        )
        device.addPhotos(1)

        ActivityScenario.launch(PermissionActivity::class.java)

        waitUntil("videos can be accessed") { device.context.hasFullMediaAccess() }
        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
        // unlike with limited access, nothing is selected
        waitUntil("the photo is loaded") {
            resumedActivity()?.findViewById<RecyclerView>(R.id.recyclerView)?.adapter?.itemCount == 1
        }
        onView(withId(R.id.recyclerViewTitle))
            .check(matches(withText(device.context.getString(R.string.select_images, 0))))
    }

    private fun requestAccess() {
        ActivityScenario.launch(PermissionActivity::class.java)
        onView(withId(R.id.requestPermissionButton)).perform(click())
    }

    // the ids are the same in the different versions of the system's permission app
    private fun tapInPrompt(ids: String) {
        val button = uiDevice.wait(Until.findObject(By.res(Pattern.compile(".*:id/($ids)"))), TIMEOUT_MS)
        assertNotNull("$ids not found", button)
        button.click()
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
