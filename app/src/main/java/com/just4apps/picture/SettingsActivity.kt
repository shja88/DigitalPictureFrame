package com.just4apps.picture

import android.content.ContentUris
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.just4apps.picture.shared.BaseActivity
import com.just4apps.picture.shared.ImageItem
import com.just4apps.picture.shared.SelectableImageRecyclerViewAdapter
import androidx.core.graphics.toColorInt
import com.just4apps.picture.shared.utils.addSafeInsetsToPadding
import com.just4apps.picture.shared.utils.hasFullImageAccess
import com.just4apps.picture.shared.utils.hasImageAccess
import com.just4apps.picture.shared.utils.imagePermissions
import com.just4apps.picture.shared.utils.okDialogBox
import com.just4apps.picture.shared.utils.queryImageUris
import com.just4apps.picture.shared.utils.redirectToPermissionScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : BaseActivity() {
    companion object {
        const val EXTRA_OPENED_FROM_SLIDE_SHOW = "openedFromSlideShow"
        private const val STATE_SELECTED_IDS = "selectedIds"
        private const val STATE_KNOWN_IDS = "knownIds"
        private const val STATE_CHOOSING_MORE_PHOTOS = "choosingMorePhotos"
    }

    // null until the saved selection is loaded
    private var selectedIds: Set<Long>? = null
    // the images that were accessible on the last load
    private var knownIds: Set<Long> = emptySet()
    private var isChoosingMorePhotos = false
    private var areImagesLoaded = false
    private var loadJob: Job? = null
    private val images = mutableListOf<ImageItem>()
    private val dbBl = KeyValueBl(this)
    private lateinit var adapter: SelectableImageRecyclerViewAdapter
    private lateinit var imageCountTextView: TextView
    private lateinit var btnMorePhotos: Button
    private val morePhotosLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        loadAllImages(isDoneChoosing = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!hasImageAccess()) {
            redirectToPermissionScreen()
            return
        }
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.settingsRoot).addSafeInsetsToPadding()

        imageCountTextView = findViewById(R.id.recyclerViewTitle)
        btnMorePhotos = findViewById(R.id.btnMorePhotos)
        btnMorePhotos.setOnClickListener {
            isChoosingMorePhotos = true
            morePhotosLauncher.launch(imagePermissions())
        }
        adapter = SelectableImageRecyclerViewAdapter(images) { pos ->
            toggleSelection(pos)
        }
        // the images are loaded in the background, keep the scroll position until they are ready
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        val recyclerView : RecyclerView = findViewById(R.id.recyclerView)
        val btnSave : Button = findViewById(R.id.btnSave)
        val edittextSeconds : EditText = findViewById(R.id.imageTimeSeconds)

        recyclerView.layoutManager = GridLayoutManager(this, 3)
        recyclerView.adapter = adapter
        edittextSeconds.setText(dbBl.getSecondsPerImage().toString())

        if (savedInstanceState != null) {
            selectedIds = savedInstanceState.getLongArray(STATE_SELECTED_IDS)?.toSet()
            knownIds = savedInstanceState.getLongArray(STATE_KNOWN_IDS)?.toSet() ?: emptySet()
            isChoosingMorePhotos = savedInstanceState.getBoolean(STATE_CHOOSING_MORE_PHOTOS)
        }
        loadAllImages()

        edittextSeconds.addTextChangedListener {
            val secondsString = edittextSeconds.text.toString()
            val seconds = secondsString.toIntOrNull()
            if (secondsString.isNotEmpty() && (seconds == null || seconds < KeyValueBl.MIN_SECONDS_PER_IMAGE)) {
                //not valid int or too small
                btnSave.isEnabled = false
                btnSave.isClickable = false
                btnSave.setBackgroundColor("#777777".toColorInt())
                edittextSeconds.backgroundTintList = ColorStateList.valueOf("#EF9A9A".toColorInt())
            } else {
                //valid int
                btnSave.isEnabled = true
                btnSave.isClickable = true
                btnSave.setBackgroundColor("#FFFFFF".toColorInt())
                edittextSeconds.backgroundTintList = ColorStateList.valueOf("#FFFFFF".toColorInt())
            }
        }

        btnSave.setOnClickListener {
            if (!areImagesLoaded) {
                return@setOnClickListener
            }
            val selectedUriList = images.filter { it.isSelected }.map { it.uri.toString() }
            if (selectedUriList.isEmpty()) {
                okDialogBox("No images selected",
                    "Please select one or more images.")
                return@setOnClickListener
            }

            var secondsPerImage = edittextSeconds.text.toString().toIntOrNull()
            if (secondsPerImage == null) {
                secondsPerImage = 60
            }
            saveSettings(secondsPerImage, selectedUriList)
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // ids and not URIs, to stay far below the size limit of the saved state
        selectedIds?.let { outState.putLongArray(STATE_SELECTED_IDS, it.toLongArray()) }
        if (!hasFullImageAccess()) {
            outState.putLongArray(STATE_KNOWN_IDS, knownIds.toLongArray())
        }
        outState.putBoolean(STATE_CHOOSING_MORE_PHOTOS, isChoosingMorePhotos)
    }

    // when opened from the slideshow, Back returns to it without saving
    override fun shouldConfirmExit(): Boolean =
        !intent.getBooleanExtra(EXTRA_OPENED_FROM_SLIDE_SHOW, false)

    private fun updateUiSelectedImageCount() {
        val selectedImageCount = selectedIds?.size ?: 0
        imageCountTextView.text = "Select Images (Selected $selectedImageCount):"
    }

    private fun loadAllImages(isDoneChoosing: Boolean = false) {
        val isPartialAccess = !hasFullImageAccess()
        btnMorePhotos.visibility = if (isPartialAccess) View.VISIBLE else View.GONE
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val (uris, savedUris) = withContext(Dispatchers.IO) {
                queryImageUris() to dbBl.getImagesUriList().toSet()
            }
            val ids = uris.map { ContentUris.parseId(it) }.toSet()
            val currentSelection = selectedIds
            val newSelection = if (currentSelection == null) {
                val savedIds = uris.filter { it.toString() in savedUris }.map { ContentUris.parseId(it) }.toSet()
                // without a saved selection, start with the images the user allowed individually
                if (savedIds.isEmpty() && isPartialAccess) ids else savedIds
            } else {
                // keep the current selection and add the images the user has just allowed individually
                val addedIds = if (isChoosingMorePhotos && isPartialAccess) ids - knownIds else emptySet()
                (currentSelection + addedIds) intersect ids
            }
            selectedIds = newSelection
            knownIds = ids
            if (isDoneChoosing) {
                isChoosingMorePhotos = false
            }

            adapter.notifyItemRangeRemoved(0, images.size)
            images.clear()
            uris.mapTo(images) { ImageItem(it, ContentUris.parseId(it) in newSelection) }
            adapter.notifyItemRangeInserted(0, images.size)
            areImagesLoaded = true
            updateUiSelectedImageCount()
        }
    }

    private fun toggleSelection(position: Int) {
        val item = images[position]
        val id = ContentUris.parseId(item.uri)
        item.isSelected = !item.isSelected
        val currentSelection = selectedIds ?: emptySet()
        selectedIds = if (item.isSelected) currentSelection + id else currentSelection - id
        adapter.notifyItemChanged(position)
        updateUiSelectedImageCount()
    }

    private fun saveSettings(secondsPerImage: Int, uriList: List<String>) {
        dbBl.setSecondsPerImage(secondsPerImage)
        dbBl.setImagesUriList(uriList)
    }
}