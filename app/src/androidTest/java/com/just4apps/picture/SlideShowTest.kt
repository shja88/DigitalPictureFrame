package com.just4apps.picture

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.viewpager.widget.ViewPager
import com.just4apps.picture.shared.PermissionActivity
import com.just4apps.picture.shared.utils.imagePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SlideShowTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*imagePermissions())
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
    fun allImagesDeleted_opensSettings() {
        val photos = device.addPhotos(1)
        save(photos, seconds = 60)
        device.deletePhoto(photos[0])

        device.context.startActivity(
            Intent(device.context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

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
        waitUntil("the images are loaded") { imageCount(scenario) == imageCount }
        return scenario
    }

    private fun imageCount(scenario: ActivityScenario<MainActivity>) =
        scenario.read { it.findViewById<ViewPager>(R.id.viewPager).adapter?.count ?: 0 }

    private fun currentItem(scenario: ActivityScenario<MainActivity>) =
        scenario.read { it.findViewById<ViewPager>(R.id.viewPager).currentItem }
}
