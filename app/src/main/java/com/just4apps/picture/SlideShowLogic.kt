package com.just4apps.picture

// Logic without Android dependencies, so it can be unit tested.

fun isValidSecondsInput(input: String): Boolean {
    if (input.isEmpty()) {
        // the default is used
        return true
    }
    val seconds = input.toIntOrNull()
    return seconds != null && seconds >= KeyValueBl.MIN_SECONDS_PER_IMAGE
}

/**
 * The images to show as selected after (re)loading the gallery.
 *
 * @param currentSelection null if nothing was loaded yet
 * @param knownIds the images that were accessible on the previous load
 */
fun updateSelection(
    accessibleIds: Set<Long>,
    savedIds: Set<Long>,
    currentSelection: Set<Long>?,
    knownIds: Set<Long>,
    isPartialAccess: Boolean,
    isChoosingMorePhotos: Boolean
): Set<Long> {
    if (currentSelection == null) {
        val savedAccessibleIds = savedIds intersect accessibleIds
        // without a saved selection, start with the images the user allowed individually
        return if (savedAccessibleIds.isEmpty() && isPartialAccess) accessibleIds else savedAccessibleIds
    }
    // keep the current selection and add the images the user has just allowed individually
    val addedIds = if (isChoosingMorePhotos && isPartialAccess) accessibleIds - knownIds else emptySet()
    return (currentSelection + addedIds) intersect accessibleIds
}

private const val VIDEO_URI_PREFIX = "content://media/external/video/"

// whether a gallery URI is of a video, otherwise it's of a photo
fun isVideo(uri: String): Boolean = uri.startsWith(VIDEO_URI_PREFIX)

private const val MIN_COLUMNS = 3
private const val MIN_COLUMN_WIDTH_DP = 130

// 3 columns on a phone, more on a wider screen
fun columnCount(screenWidthDp: Int): Int = (screenWidthDp / MIN_COLUMN_WIDTH_DP).coerceAtLeast(MIN_COLUMNS)

// Stay on the same image, or on its position if it's gone. The new list must not be empty.
fun itemAfterReload(oldImages: List<String>, oldItem: Int, newImages: List<String>): Int {
    val oldImage = oldImages.getOrNull(oldItem) ?: return 0
    val sameImage = newImages.indexOf(oldImage)
    return if (sameImage >= 0) sameImage else oldItem.coerceAtMost(newImages.lastIndex)
}
