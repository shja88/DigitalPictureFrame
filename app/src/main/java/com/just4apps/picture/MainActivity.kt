package com.just4apps.picture

import android.content.Intent
import android.database.ContentObserver
import android.os.Bundle
import android.os.Looper
import android.provider.MediaStore
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import com.just4apps.picture.KeyValueBl.Companion.IMAGES_URI_KEY
import com.just4apps.picture.KeyValueBl.Companion.SECONDS_PER_IMAGE_KEY
import com.just4apps.picture.shared.BaseActivity
import com.just4apps.picture.shared.utils.addSafeInsetsToMargins
import com.just4apps.picture.shared.utils.hasImageAccess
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
    private var isSlideShowRunning = false
    private var loadJob: Job? = null
    private val slideRunnable = object : Runnable {
        override fun run() {
            viewPager.setCurrentItem((viewPager.currentItem + 1) % imageList.size, true)
            handler.postDelayed(this, secondsPerImage * 1000L)
        }
    }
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

        viewPager.setOnTouchListener { _, _ ->
            showSettingsButton()
            restartImageSlideShow()
            false
        }

        overlayButton.setOnClickListener {
            stopImageSlideShow()
            val intent = Intent(this, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_OPENED_FROM_SLIDE_SHOW, true)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!hasImageAccess()) {
            redirectToPermissionScreen()
            return
        }
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, galleryObserver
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
        stopImageSlideShow()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(hideSettingsButton)
        stopImageSlideShow()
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
            stopImageSlideShow()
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
            viewPager.adapter = ViewPagerAdapter(this, newImageList)
            if (!isFirstLoad) {
                viewPager.setCurrentItem(item, false)
            }
        }
        if (!isSlideShowRunning) {
            restartImageSlideShow()
        }
    }

    private fun restartImageSlideShow() {
        stopImageSlideShow()
        if (imageList.isEmpty()) {
            return
        }
        isSlideShowRunning = true
        handler.postDelayed(slideRunnable, secondsPerImage * 1000L)
    }

    private fun stopImageSlideShow() {
        isSlideShowRunning = false
        handler.removeCallbacks(slideRunnable)
    }
}
