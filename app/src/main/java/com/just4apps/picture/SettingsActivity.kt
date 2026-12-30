package com.just4apps.picture

import android.content.ContentUris
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.just4apps.picture.shared.BaseActivity
import com.just4apps.picture.shared.ImageItem
import com.just4apps.picture.shared.SelectableImageRecyclerViewAdapter
import com.just4apps.picture.shared.utils.addSafeInsetsToPadding
import com.just4apps.picture.shared.utils.hasFullMediaAccess
import com.just4apps.picture.shared.utils.hasLimitedMediaAccess
import com.just4apps.picture.shared.utils.hasMediaAccess
import com.just4apps.picture.shared.utils.mediaPermissions
import com.just4apps.picture.shared.utils.okDialogBox
import com.just4apps.picture.shared.utils.queryGallery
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
        private const val STATE_KEEPING_UNAVAILABLE = "keepingUnavailable"
        private const val STATE_CHOOSING_MORE_PHOTOS = "choosingMorePhotos"
    }

    // null until the saved selection is loaded
    private var selectedIds: Set<Long>? = null
    // the images that were accessible on the last load
    private var knownIds: Set<Long> = emptySet()
    // Saved photos and videos that aren't accessible now, for example on a disconnected SD card.
    // They stay saved, unless the user deselects all.
    private var unavailableUris: Set<String> = emptySet()
    private var isKeepingUnavailable = true
    private var isChoosingMorePhotos = false
    private var areImagesLoaded = false
    private var loadJob: Job? = null
    private val images = mutableListOf<ImageItem>()
    private val dbBl = KeyValueBl(this)
    private lateinit var adapter: SelectableImageRecyclerViewAdapter
    private lateinit var gridLayoutManager: GridLayoutManager
    private lateinit var noImagesMessage: View
    private lateinit var imageCountTextView: TextView
    private lateinit var btnMorePhotos: Button
    private lateinit var btnSelectAll: Button
    private val morePhotosLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        loadAllImages(isDoneChoosing = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!hasMediaAccess()) {
            redirectToPermissionScreen()
            return
        }
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.settingsRoot).addSafeInsetsToPadding()

        imageCountTextView = findViewById(R.id.recyclerViewTitle)
        noImagesMessage = findViewById(R.id.noImagesMessage)
        btnMorePhotos = findViewById(R.id.btnMorePhotos)
        btnMorePhotos.setOnClickListener {
            isChoosingMorePhotos = true
            morePhotosLauncher.launch(mediaPermissions())
        }
        btnSelectAll = findViewById(R.id.btnSelectAll)
        btnSelectAll.setOnClickListener { toggleAll() }
        adapter = SelectableImageRecyclerViewAdapter(images) { pos ->
            toggleSelection(pos)
        }
        // the images are loaded in the background, keep the scroll position until they are ready
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        val recyclerView : RecyclerView = findViewById(R.id.recyclerView)
        val btnSave : Button = findViewById(R.id.btnSave)
        val edittextSeconds : EditText = findViewById(R.id.imageTimeSeconds)
        val muteVideos : CheckBox = findViewById(R.id.muteVideos)
        val playVideosToEnd : CheckBox = findViewById(R.id.playVideosToEnd)

        muteVideos.isChecked = dbBl.getMuteVideos()
        playVideosToEnd.isChecked = dbBl.getPlayVideosToEnd()
        gridLayoutManager = GridLayoutManager(this, columnCount(resources.configuration.screenWidthDp))
        recyclerView.layoutManager = gridLayoutManager
        recyclerView.adapter = adapter
        edittextSeconds.hint = KeyValueBl.DEFAULT_SECONDS_PER_IMAGE.toString()
        edittextSeconds.setText(dbBl.getSecondsPerImage().toString())

        if (savedInstanceState != null) {
            selectedIds = savedInstanceState.getLongArray(STATE_SELECTED_IDS)?.toSet()
            knownIds = savedInstanceState.getLongArray(STATE_KNOWN_IDS)?.toSet() ?: emptySet()
            isKeepingUnavailable = savedInstanceState.getBoolean(STATE_KEEPING_UNAVAILABLE)
            isChoosingMorePhotos = savedInstanceState.getBoolean(STATE_CHOOSING_MORE_PHOTOS)
        }
        loadAllImages()
        if (savedInstanceState == null && !hasFullMediaAccess() && !hasLimitedMediaAccess()) {
            // Access was given before the app supported videos. Android adds them without asking again.
            morePhotosLauncher.launch(mediaPermissions())
        }

        edittextSeconds.addTextChangedListener {
            if (!isValidSecondsInput(edittextSeconds.text.toString())) {
                //not valid int or too small
                btnSave.isEnabled = false
                btnSave.isClickable = false
                btnSave.setBackgroundColor(ContextCompat.getColor(this, R.color.grey))
                edittextSeconds.backgroundTintList = ContextCompat.getColorStateList(this, R.color.light_red)
            } else {
                //valid int
                btnSave.isEnabled = true
                btnSave.isClickable = true
                btnSave.setBackgroundColor(ContextCompat.getColor(this, R.color.white))
                edittextSeconds.backgroundTintList = ContextCompat.getColorStateList(this, R.color.white)
            }
        }

        btnSave.setOnClickListener {
            if (!areImagesLoaded) {
                return@setOnClickListener
            }
            val selectedUriList = images.filter { it.isSelected }.map { it.uri.toString() } +
                if (isKeepingUnavailable) unavailableUris else emptySet()
            if (selectedUriList.isEmpty()) {
                okDialogBox(getString(R.string.no_images_selected_title),
                    getString(R.string.no_images_selected_message))
                return@setOnClickListener
            }

            val secondsPerImage = edittextSeconds.text.toString().toIntOrNull()
                ?: KeyValueBl.DEFAULT_SECONDS_PER_IMAGE
            dbBl.setMuteVideos(muteVideos.isChecked)
            dbBl.setPlayVideosToEnd(playVideosToEnd.isChecked)
            dbBl.setSecondsPerImage(secondsPerImage)
            dbBl.setImagesUriList(selectedUriList)
            finish()
        }
    }

    // photos may have been added or deleted while the user was in another app
    override fun onRestart() {
        super.onRestart()
        loadAllImages()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // ids and not URIs, to stay far below the size limit of the saved state
        selectedIds?.let { outState.putLongArray(STATE_SELECTED_IDS, it.toLongArray()) }
        if (!hasFullMediaAccess()) {
            outState.putLongArray(STATE_KNOWN_IDS, knownIds.toLongArray())
        }
        outState.putBoolean(STATE_KEEPING_UNAVAILABLE, isKeepingUnavailable)
        outState.putBoolean(STATE_CHOOSING_MORE_PHOTOS, isChoosingMorePhotos)
    }

    // when opened from the slideshow, Back returns to it without saving
    override fun shouldConfirmExit(): Boolean =
        !intent.getBooleanExtra(EXTRA_OPENED_FROM_SLIDE_SHOW, false)

    private fun updateSelectionUi() {
        val selectedImageCount = selectedIds?.size ?: 0
        imageCountTextView.text = getString(R.string.select_images, selectedImageCount)
        noImagesMessage.isVisible = images.isEmpty()
        btnSelectAll.visibility = if (images.isEmpty()) View.INVISIBLE else View.VISIBLE
        btnSelectAll.setText(if (areAllSelected()) R.string.deselect_all else R.string.select_all)
    }

    private fun loadAllImages(isDoneChoosing: Boolean = false) {
        val isPartialAccess = hasLimitedMediaAccess()
        btnMorePhotos.visibility = if (!hasFullMediaAccess()) View.VISIBLE else View.GONE
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val (items, savedUris) = withContext(Dispatchers.IO) {
                queryGallery() to dbBl.getImagesUriList().toSet()
            }
            val uris = items.map { it.uri }
            val ids = uris.map { ContentUris.parseId(it) }.toSet()
            val newSelection = updateSelection(
                accessibleIds = ids,
                savedIds = uris.filter { it.toString() in savedUris }.map { ContentUris.parseId(it) }.toSet(),
                currentSelection = selectedIds,
                knownIds = knownIds,
                isPartialAccess = isPartialAccess,
                isChoosingMorePhotos = isChoosingMorePhotos
            )
            selectedIds = newSelection
            knownIds = ids
            unavailableUris = savedUris - uris.map { it.toString() }.toSet()
            if (isDoneChoosing) {
                isChoosingMorePhotos = false
            }

            val scrollPosition = if (images.isEmpty()) null else gridLayoutManager.onSaveInstanceState()
            adapter.notifyItemRangeRemoved(0, images.size)
            images.clear()
            items.mapTo(images) {
                ImageItem(it.uri, ContentUris.parseId(it.uri) in newSelection, it.videoDurationMs)
            }
            adapter.notifyItemRangeInserted(0, images.size)
            scrollPosition?.let { gridLayoutManager.onRestoreInstanceState(it) }
            areImagesLoaded = true
            updateSelectionUi()
        }
    }

    private fun toggleSelection(position: Int) {
        val item = images[position]
        val id = ContentUris.parseId(item.uri)
        item.isSelected = !item.isSelected
        val currentSelection = selectedIds ?: emptySet()
        selectedIds = if (item.isSelected) currentSelection + id else currentSelection - id
        adapter.notifyItemChanged(position)
        updateSelectionUi()
    }

    private fun areAllSelected(): Boolean = images.all { it.isSelected }

    private fun toggleAll() {
        val isSelected = !areAllSelected()
        images.forEach { it.isSelected = isSelected }
        if (!isSelected) {
            isKeepingUnavailable = false
        }
        selectedIds = if (isSelected) images.map { ContentUris.parseId(it.uri) }.toSet() else emptySet()
        adapter.notifyItemRangeChanged(0, images.size)
        updateSelectionUi()
    }

    private fun saveSettings(secondsPerImage: Int, uriList: List<String>) {

    }
}