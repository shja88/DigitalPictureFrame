package com.just4apps.picture

import android.content.Intent
import android.database.ContentObserver
import android.os.Bundle
import android.os.Looper
import android.provider.MediaStore
import android.view.View
import android.widget.ImageButton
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
    }

    private lateinit var viewPager: ViewPager
    private lateinit var overlayButton: ImageButton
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
    private val resetVisibility = Runnable { overlayButton.visibility = View.GONE }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_slide_show)

        viewPager = findViewById(R.id.viewPager)
        overlayButton = findViewById(R.id.overlayButton)
        overlayButton.addSafeInsetsToMargins()

        viewPager.setOnTouchListener { _, _ ->
            overlayButton.visibility = View.VISIBLE
            handler.removeCallbacks(resetVisibility)
            handler.postDelayed(resetVisibility, 5000)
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
        handler.removeCallbacks(resetVisibility)
        stopImageSlideShow()
    }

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
        if (newImageList.isEmpty()) {
            // none of the saved images is available anymore, let the user pick new ones
            stopImageSlideShow()
            imageList = emptyList()
            viewPager.adapter = null
            startActivity(Intent(this, SettingsActivity::class.java))
            return
        }
        if (newImageList != imageList) {
            val previousItem = viewPager.currentItem
            val previousImage = imageList.getOrNull(previousItem)
            imageList = newImageList
            viewPager.adapter = ViewPagerAdapter(this, newImageList)
            if (previousImage != null) {
                // stay on the same image, or on its position if it's gone
                val sameImage = newImageList.indexOf(previousImage)
                val item = if (sameImage >= 0) sameImage else previousItem.coerceAtMost(newImageList.lastIndex)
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
