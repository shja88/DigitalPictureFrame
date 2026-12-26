package com.just4apps.picture

import android.content.Context
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.viewpager.widget.ViewPager
import com.just4apps.picture.shared.utils.mediaPermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The test video is 3 seconds long and has sound. */
@RunWith(AndroidJUnit4::class)
class VideoTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*mediaPermissions())
    @get:Rule(order = 1)
    val device = TestDevice()

    @Test
    fun video_isPlayedToTheEnd_byDefault() {
        // much longer than the video, so it's not the timer that shows the next slide
        val scenario = openSlideShow(device.addVideo(), device.addPhotos(1)[0], seconds = 60)
        waitUntilPlaying(scenario)

        waitUntil("the video is almost over") { position(scenario) > 2_000 }
        assertEquals(0, currentItem(scenario))
        waitUntil("the photo is shown", timeoutMs = 5_000) { currentItem(scenario) == 1 }
    }

    @Test
    fun video_isNotCutOff_byAShortTimer() {
        val scenario = openSlideShow(device.addVideo(), device.addPhotos(1)[0], seconds = 1)
        waitUntilPlaying(scenario)

        waitUntil("the video is almost over") { position(scenario) > 2_000 }
        assertEquals(0, currentItem(scenario))
    }

    @Test
    fun twoVideosInARow_areBothPlayedToTheEnd() {
        val scenario = openSlideShow(device.addVideo(), device.addVideo(), device.addPhotos(1)[0], seconds = 60)
        waitUntilPlaying(scenario)
        waitUntil("the second video is shown") { currentItem(scenario) == 1 }

        waitUntilPlaying(scenario)
        waitUntil("the second video is almost over") { position(scenario) > 2_000 }
        assertEquals(1, currentItem(scenario))
        waitUntil("the photo is shown", timeoutMs = 5_000) { currentItem(scenario) == 2 }
    }

    @Test
    fun longVideo_isCutOff_whenNotPlayedToTheEnd() {
        device.settings.setPlayVideosToEnd(false)
        val scenario = openSlideShow(device.addVideo(), device.addPhotos(1)[0], seconds = 1)

        var lastPosition = 0L
        waitUntil("the photo is shown") {
            val item = currentItem(scenario)
            if (item == 0) lastPosition = position(scenario)
            item == 1
        }
        assertTrue("shown after $lastPosition ms", lastPosition < 2_500)
    }

    @Test
    fun shortVideo_isRepeated_whenNotPlayedToTheEnd() {
        device.settings.setPlayVideosToEnd(false)
        val scenario = openSlideShow(device.addVideo(), device.addPhotos(1)[0], seconds = 60)

        assertRepeats(scenario)
        assertEquals(0, currentItem(scenario))
    }

    @Test
    fun singleVideo_isRepeated() = assertRepeats(openSlideShow(device.addVideo(), seconds = 60))

    @Test
    fun mutedVideo_leavesTheSoundOfOtherAppsAlone() {
        val otherApp = OtherApp()
        otherApp.startMusic()
        val scenario = openSlideShow(device.addVideo(), seconds = 60)
        waitUntilPlaying(scenario)

        assertFalse(hasSound(scenario))
        assertFalse(otherApp.isInterrupted)
    }

    @Test
    fun videoWithSound_leavesTheSoundOfOtherAppsAlone() {
        val otherApp = OtherApp()
        otherApp.startMusic()
        device.settings.setMuteVideos(false)
        val scenario = openSlideShow(device.addVideo(), seconds = 60)
        waitUntilPlaying(scenario)

        assertTrue(hasSound(scenario))
        assertFalse(otherApp.isInterrupted)
    }

    @Test
    fun unplayableVideo_showsAMessage_forAsLongAsAPhoto() {
        val scenario = openSlideShow(device.addVideo(isPlayable = false), device.addPhotos(1)[0], seconds = 3)

        waitUntil("the message is shown") { isShown(scenario, R.id.unplayableMessage) }
        val start = SystemClock.uptimeMillis()
        assertTrue(isShown(scenario, R.id.imageView))
        waitUntil("the photo is shown") { currentItem(scenario) == 1 }
        val duration = SystemClock.uptimeMillis() - start
        assertTrue("shown for $duration ms", duration in 2_000..4_500)
    }

    @Test
    fun returningToAVideo_startsItAgain() {
        val scenario = openSlideShow(device.addVideo(), device.addPhotos(1)[0], seconds = 60)
        waitUntil("the video is halfway") { position(scenario) > 1_500 }

        scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals("the player is released", null, scenario.read { it.videoPlayer.player })
        scenario.moveToState(Lifecycle.State.RESUMED)
        waitUntilPlaying(scenario)
        assertTrue(position(scenario) < 1_400)

        waitUntil("the video is halfway") { position(scenario) > 1_500 }
        showItem(scenario, 1)
        waitUntil("the video is stopped") { scenario.read { it.videoPlayer.player?.mediaItemCount == 0 } }
        showItem(scenario, 0)
        waitUntilPlaying(scenario)
        assertTrue(position(scenario) < 1_400)
    }

    private fun assertRepeats(scenario: ActivityScenario<MainActivity>) {
        waitUntil("the video is almost over") { position(scenario) > 2_000 }
        waitUntil("the video started again") { position(scenario) in 1..1_500 }
        assertTrue(player(scenario) { it.isPlaying })
    }

    private fun openSlideShow(vararg uris: Uri, seconds: Int): ActivityScenario<MainActivity> {
        device.settings.setSecondsPerImage(seconds)
        device.settings.setImagesUriList(uris.map { it.toString() })
        return ActivityScenario.launch(MainActivity::class.java)
    }

    // the picture of the video is visible, and not only its sound playing
    private fun waitUntilPlaying(scenario: ActivityScenario<MainActivity>) = waitUntil("the video is playing") {
        !isShown(scenario, R.id.imageView) && player(scenario) { it.isPlaying }
            && scenario.read { hasPicture(it.videoPlayer.page!!.findViewById(R.id.videoView)) }
    }

    // the player may report a picture that it draws on another page
    private fun hasPicture(videoView: TextureView): Boolean {
        val bitmap = videoView.bitmap ?: return false
        val color = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        return videoView.alpha == 1f && Color.red(color) + Color.green(color) + Color.blue(color) > 60
    }

    private fun <T> player(scenario: ActivityScenario<MainActivity>, block: (ExoPlayer) -> T): T {
        waitUntil("there is a player") { scenario.read { it.videoPlayer.player != null } }
        return scenario.read { block(it.videoPlayer.player!!) }
    }

    private fun position(scenario: ActivityScenario<MainActivity>) = player(scenario) { it.currentPosition }

    private fun hasSound(scenario: ActivityScenario<MainActivity>) =
        player(scenario) { it.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO) }

    private fun isShown(scenario: ActivityScenario<MainActivity>, viewId: Int) = scenario.read {
        (it.findViewById<ViewPager>(R.id.viewPager).adapter as? ViewPagerAdapter)
            ?.currentPage?.findViewById<View>(viewId)?.isVisible ?: true
    }

    private fun showItem(scenario: ActivityScenario<MainActivity>, item: Int) =
        scenario.onActivity { it.findViewById<ViewPager>(R.id.viewPager).setCurrentItem(item, false) }

    private fun currentItem(scenario: ActivityScenario<MainActivity>) =
        scenario.read { it.findViewById<ViewPager>(R.id.viewPager).currentItem }

    /** Asks Android for the sound like a music app does. */
    private inner class OtherApp : AudioManager.OnAudioFocusChangeListener {
        @Volatile
        var isInterrupted = false
            private set

        @Suppress("DEPRECATION")
        fun startMusic() {
            val audioManager = device.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val result = audioManager.requestAudioFocus(
                this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN
            )
            assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, result)
        }

        override fun onAudioFocusChange(focusChange: Int) {
            isInterrupted = focusChange < 0
        }
    }
}
