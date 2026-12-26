package com.just4apps.picture.shared.utils

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

class GalleryItem(val uri: Uri, val dateAdded: Long, val videoDurationMs: Long)

// Returns the photos and videos the app can access, newest first.
// Slow on big galleries, don't call it on the main thread.
fun Context.queryGallery(): List<GalleryItem> {
    val photos = queryCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, durationColumn = null)
    val videos = queryCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaStore.Video.Media.DURATION)
    return (photos + videos).sortedByDescending { it.dateAdded }
}

private fun Context.queryCollection(collection: Uri, durationColumn: String?): List<GalleryItem> {
    val projection = listOfNotNull(
        MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED, durationColumn
    ).toTypedArray()
    val items = mutableListOf<GalleryItem>()
    contentResolver.query(
        collection, projection, null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC"
    )?.use { cursor ->
        while (cursor.moveToNext()) {
            items += GalleryItem(
                uri = ContentUris.withAppendedId(collection, cursor.getLong(0)),
                dateAdded = cursor.getLong(1),
                videoDurationMs = if (durationColumn == null) 0 else cursor.getLong(2)
            )
        }
    }
    return items
}
