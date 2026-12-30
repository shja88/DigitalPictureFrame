package com.just4apps.picture

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.viewpager.widget.ViewPager
import com.just4apps.picture.shared.PermissionActivity
import com.just4apps.picture.shared.utils.mediaPermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SlideShowTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*mediaPermissions())
    @get:Rule(order = 1)
    val device = TestDevice()

    @Test
    fun startingTheApp_withoutSettings_opensSettings() {
        startApp()
        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
    }

    @Test
    fun startingTheApp_withSettings_opensTheSlideShow() {
        save(device.addPhotos(2), seconds = 60)
        startApp()
        waitUntil("the slideshow is open") { resumedActivity() is MainActivity }
    }

    @Test
    fun slideShow_advancesAndStartsOver() {
        save(device.addPhotos(2), seconds = 1)
        val scenario = openSlideShow(imageCount = 2)

        waitUntil("the second image is shown") { currentItem(scenario) == 1 }
        waitUntil("the first image is shown again") { currentItem(scenario) == 0 }
    }

    @Test
    fun slideShow_startsOver_withoutScrollingBack() {
        save(device.addPhotos(3), seconds = 1)
        val scenario = openSlideShow(imageCount = 3)
        val scrolledItems = mutableSetOf<Int>()
        scenario.onActivity {
            val viewPager = it.findViewById<ViewPager>(R.id.viewPager)
            viewPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
                override fun onPageScrollStateChanged(state: Int) {
                    if (state == ViewPager.SCROLL_STATE_SETTLING) scrolledItems += viewPager.currentItem
                }
            })
        }

        waitUntil("the last image is shown") { currentItem(scenario) == 2 }
        waitUntil("the first image is shown again") { currentItem(scenario) == 0 }
        waitUntil("the second image is shown again") { currentItem(scenario) == 1 }

        assertEquals(setOf(1, 2), scenario.read { scrolledItems.toSet() })
    }

    @Test
    fun unreadablePhoto_showsAMessage() {
        save(listOf(device.addPhoto(isReadable = false)), seconds = 60)
        val scenario = openSlideShow(imageCount = 1)

        waitUntil("the message is shown") {
            scenario.read {
                val page = (it.findViewById<ViewPager>(R.id.viewPager).adapter as ViewPagerAdapter).currentPage
                val message = page?.findViewById<TextView>(R.id.errorMessage)
                message?.isVisible == true && message.text == it.getString(R.string.photo_unreadable)
            }
        }
    }

    @Test
    fun slideShow_keepsItsSpeedAfterReopening() {
        save(device.addPhotos(3), seconds = 1)
        val scenario = openSlideShow(imageCount = 3)
        repeat(3) {
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
        }

        var changes = 0
        scenario.onActivity {
            it.findViewById<ViewPager>(R.id.viewPager)
                .addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
                    override fun onPageSelected(position: Int) {
                        changes++
                    }
                })
        }
        SystemClock.sleep(4_500)

        val total = scenario.read { changes }
        assertTrue("Expected about 4 changes in 4.5 seconds, got $total", total in 2..5)
    }

    @Test
    fun deletedImage_isRemovedWhileRunning() {
        val photos = device.addPhotos(3)
        save(photos, seconds = 60)
        val scenario = openSlideShow(imageCount = 3)

        device.deletePhoto(photos[1])

        waitUntil("the deleted image is removed") { imageCount(scenario) == 2 }
    }

    @Test
    fun reopening_keepsTheCurrentImage() {
        save(device.addPhotos(3), seconds = 60)
        val scenario = openSlideShow(imageCount = 3)
        scenario.onActivity { it.findViewById<ViewPager>(R.id.viewPager).setCurrentItem(2, false) }

        scenario.moveToState(Lifecycle.State.CREATED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertEquals(2, currentItem(scenario))

        // what a rotation does
        scenario.recreate()
        waitUntil("the images are loaded") { imageCount(scenario) == 3 }
        assertEquals(2, currentItem(scenario))
    }

    @Test
    fun allImagesGone_waitsAndContinuesWhenTheyAreBack() {
        val photo = device.addPhotos(1)[0]
        save(listOf(photo), seconds = 60)
        val scenario = openSlideShow(imageCount = 1)

        // the app may only hide its own photos, which needs Android 11
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        device.setTrashed(photo, true)
        waitUntil("the message is shown") { scenario.read { it.findViewById<View>(R.id.unavailableMessage).isVisible } }
        assertEquals(Lifecycle.State.RESUMED, scenario.state)
        assertTrue(scenario.read { it.findViewById<View>(R.id.overlayButton).isVisible })

        device.setTrashed(photo, false)
        waitUntil("the image is shown again") { imageCount(scenario) == 1 }
        assertFalse(scenario.read { it.findViewById<View>(R.id.unavailableMessage).isVisible })
    }

    @Test
    fun allImagesDeleted_settingsCanBeOpened() {
        val photo = device.addPhotos(1)[0]
        save(listOf(photo), seconds = 60)
        device.deletePhoto(photo)

        openSlideShow(imageCount = 0)

        onView(withId(R.id.unavailableMessage)).check(matches(isDisplayed()))
        // it stays, unlike during the slideshow
        SystemClock.sleep(5_500)
        onView(withId(R.id.overlayButton)).perform(click())
        waitUntil("Settings is open") { resumedActivity() is SettingsActivity }
    }

    private fun save(photos: List<Uri>, seconds: Int) {
        device.settings.setSecondsPerImage(seconds)
        device.settings.setImagesUriList(photos.map { it.toString() })
    }

    private fun startApp() = device.context.startActivity(
        Intent(device.context, PermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    private fun openSlideShow(imageCount: Int): ActivityScenario<MainActivity> {
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        waitUntil("the images are loaded") {
            if (imageCount > 0) imageCount(scenario) == imageCount
            else scenario.read { it.findViewById<View>(R.id.unavailableMessage).isVisible }
        }
        return scenario
    }

    private fun imageCount(scenario: ActivityScenario<MainActivity>) =
        scenario.read { it.findViewById<ViewPager>(R.id.viewPager).adapter?.count ?: 0 }

    private fun currentItem(scenario: ActivityScenario<MainActivity>) =
        scenario.read { it.findViewById<ViewPager>(R.id.viewPager).currentItem }
}
