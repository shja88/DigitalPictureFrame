package com.just4apps.picture.shared.utils

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

// Returns the images the app can access, newest first. Slow on big galleries, don't call it on the main thread.
fun Context.queryImageUris(): List<Uri> {
    val projection = arrayOf(MediaStore.Images.Media._ID)
    val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
    val uris = mutableListOf<Uri>()
    contentResolver.query(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
        projection, null, null, sortOrder
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        while (cursor.moveToNext()) {
            uris += ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idCol)
            )
        }
    }
    return uris
}
