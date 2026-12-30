package com.just4apps.picture

import android.content.Intent
import android.database.ContentObserver
import android.os.Bundle
import android.os.Looper
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.ImageButton
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import com.just4apps.picture.KeyValueBl.Companion.IMAGES_URI_KEY
import com.just4apps.picture.KeyValueBl.Companion.SECONDS_PER_IMAGE_KEY
import com.just4apps.picture.shared.BaseActivity
import com.just4apps.picture.shared.utils.addSafeInsetsToMargins
import com.just4apps.picture.shared.utils.hasMediaAccess
import com.just4apps.picture.shared.utils.redirectToPermissionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : BaseActivity() {

    companion object {
        val REQUIRED_SETTINGS: List<String> = listOf(IMAGES_URI_KEY, SECONDS_PER_IMAGE_KEY)
        private const val GALLERY_CHANGE_DELAY_MS = 1000L
        private const val SETTINGS_BUTTON_DELAY_MS = 5000L
    }

    private lateinit var viewPager: ViewPager
    private lateinit var overlayButton: ImageButton
    private lateinit var unavailableMessage: View
    private val dbBl = KeyValueBl(this)
    private val handler = android.os.Handler(Looper.getMainLooper())
    private var imageList: List<String> = emptyList()
    private var secondsPerImage = KeyValueBl.DEFAULT_SECONDS_PER_IMAGE
    private var muteVideos = true
    private var playVideosToEnd = true
    private var isSlideShowRunning = false
    private var isPlayingToEnd = false
    private var isTouched = false
    @VisibleForTesting
    val videoPlayer = VideoSlidePlayer(this, onEnded = ::onVideoEnded, onFailed = ::onVideoFailed)
    private var loadJob: Job? = null
    private val slideRunnable = object : Runnable {
        override fun run() {
            showNextSlide()
            handler.postDelayed(this, secondsPerImage * 1000L)
        }
    }
    private val startSlide = Runnable { startCurrentSlide() }
    private val reloadImages = Runnable { loadImages() }
    private val galleryObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            // changes often come in bursts, reload once
            handler.removeCallbacks(reloadImages)
            handler.postDelayed(reloadImages, GALLERY_CHANGE_DELAY_MS)
        }
    }
    private val hideSettingsButton = Runnable {
        if (!mustKeepSettingsButton()) {
            overlayButton.visibility = View.GONE
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_slide_show)

        viewPager = findViewById(R.id.viewPager)
        overlayButton = findViewById(R.id.overlayButton)
        overlayButton.addSafeInsetsToMargins()
        unavailableMessage = findViewById(R.id.unavailableMessage)

        viewPager.setOnTouchListener { _, event ->
            isTouched = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
            showSettingsButton()
            restartSlideTimer()
            if (!isTouched) {
                onTouchEnded()
            }
            false
        }

        overlayButton.setOnClickListener {
            stopSlideShow()
            val intent = Intent(this, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_OPENED_FROM_SLIDE_SHOW, true)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!hasMediaAccess()) {
            redirectToPermissionScreen()
            return
        }
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, galleryObserver
        )
        contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, galleryObserver
        )
        if (mustKeepSettingsButton()) {
            showSettingsButton()
        }
        loadImages()
    }

    override fun onPause() {
        super.onPause()
        contentResolver.unregisterContentObserver(galleryObserver)
        handler.removeCallbacks(reloadImages)
        loadJob?.cancel()
        stopSlideShow()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(hideSettingsButton)
        stopSlideShow()
    }

    private fun showSettingsButton() {
        overlayButton.visibility = View.VISIBLE
        handler.removeCallbacks(hideSettingsButton)
        handler.postDelayed(hideSettingsButton, SETTINGS_BUTTON_DELAY_MS)
    }

    // a screen reader user can't touch the slideshow to bring the button back
    private fun mustKeepSettingsButton(): Boolean = unavailableMessage.isVisible
        || ContextCompat.getSystemService(this, AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

    private fun loadImages() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val availableImages = withContext(Dispatchers.IO) {
                secondsPerImage = dbBl.getSecondsPerImage()
                muteVideos = dbBl.getMuteVideos()
                playVideosToEnd = dbBl.getPlayVideosToEnd()
                dbBl.getAvailableImagesUriList(this@MainActivity)
            }
            showImages(availableImages)
        }
    }

    private fun showImages(newImageList: List<String>) {
        unavailableMessage.isVisible = newImageList.isEmpty()
        if (newImageList.isEmpty()) {
            // The images may come back, for example when an SD card is reconnected.
            // Keep waiting here, the gallery observer will reload them.
            stopSlideShow()
            imageList = emptyList()
            viewPager.adapter = null
            showSettingsButton()
            return
        }
        if (newImageList != imageList) {
            val item = itemAfterReload(imageList, viewPager.currentItem, newImageList)
            // a restored slideshow already has its position, keep it on the first load
            val isFirstLoad = imageList.isEmpty()
            imageList = newImageList
            viewPager.adapter = ViewPagerAdapter(this, newImageList) {
                // not now, because the pages are still being laid out
                handler.removeCallbacks(startSlide)
                handler.post(startSlide)
            }
            if (!isFirstLoad) {
                viewPager.setCurrentItem(item, false)
            }
        }
        if (!isSlideShowRunning) {
            startSlideShow()
        }
    }

    private fun startSlideShow() {
        isSlideShowRunning = true
        startCurrentSlide()
    }

    private fun stopSlideShow() {
        isSlideShowRunning = false
        isPlayingToEnd = false
        handler.removeCallbacks(slideRunnable)
        handler.removeCallbacks(startSlide)
        videoPlayer.release()
    }

    private fun startCurrentSlide() {
        handler.removeCallbacks(startSlide)
        handler.removeCallbacks(slideRunnable)
        // if the page isn't created yet, this is called again when it is
        val page = (viewPager.adapter as? ViewPagerAdapter)?.currentPage
        if (!isSlideShowRunning || page == null) {
            return
        }
        val uri = imageList[viewPager.currentItem]
        isPlayingToEnd = isVideo(uri) && playVideosToEnd
        if (isVideo(uri)) {
            // a single video has no next slide, so it starts over
            videoPlayer.play(page, uri.toUri(), muteVideos, isRepeated = !playVideosToEnd || imageList.size == 1)
        } else {
            videoPlayer.stop()
        }
        restartSlideTimer()
    }

    // a video that is played to its end has no timer
    private fun restartSlideTimer() {
        handler.removeCallbacks(slideRunnable)
        if (isSlideShowRunning && !isPlayingToEnd) {
            handler.postDelayed(slideRunnable, secondsPerImage * 1000L)
        }
    }

    private fun showNextSlide() {
        val next = (viewPager.currentItem + 1) % imageList.size
        // starting over isn't animated, it would scroll back through all the slides
        viewPager.setCurrentItem(next, next != 0)
    }

    private fun onVideoEnded() {
        // don't move the page away while the user is swiping it
        if (!isTouched) {
            showNextSlide()
        }
    }

    // called before the slideshow handles the touch
    private fun onTouchEnded() {
        handler.post {
            val currentPage = (viewPager.adapter as? ViewPagerAdapter)?.currentPage
            if (isSlideShowRunning && videoPlayer.hasEnded && videoPlayer.page === currentPage) {
                showNextSlide()
            }
        }
    }

    // like a photo, the still picture is shown for the chosen number of seconds
    private fun onVideoFailed() {
        isPlayingToEnd = false
        restartSlideTimer()
    }
}
