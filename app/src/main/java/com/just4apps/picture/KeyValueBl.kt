package com.just4apps.picture

import android.content.Context
import com.just4apps.picture.shared.database.KeyValueDal
import com.just4apps.picture.shared.utils.queryImageUris

class KeyValueBl(context: Context) {
    private val keyValueDal: KeyValueDal = KeyValueDal(context)
    companion object {
        const val DEFAULT_SECONDS_PER_IMAGE = 60
        const val MIN_SECONDS_PER_IMAGE = 1
        const val SECONDS_PER_IMAGE_KEY = "secondsPerImageInt"
        const val IMAGES_URI_KEY = "imagesUriList"
    }

    fun getSecondsPerImage(): Int = keyValueDal
        .getIntOrDefault(SECONDS_PER_IMAGE_KEY, DEFAULT_SECONDS_PER_IMAGE)
        .coerceAtLeast(MIN_SECONDS_PER_IMAGE)

    fun setSecondsPerImage(secondsPerImage: Int): Long = keyValueDal.upsertInt(SECONDS_PER_IMAGE_KEY, secondsPerImage)

    fun getImagesUriList(): List<String> = keyValueDal.getListOrDefault(IMAGES_URI_KEY, listOf())

    // The saved images that still exist and are accessible. Don't call it on the main thread.
    fun getAvailableImagesUriList(context: Context): List<String> {
        val availableUris = context.queryImageUris().map { it.toString() }.toSet()
        return getImagesUriList().filter { it in availableUris }
    }

    fun setImagesUriList(imagesUriList: List<String>): Long = keyValueDal.upsertList(IMAGES_URI_KEY, imagesUriList)

    fun hasAll(keys: List<String>): Boolean = keyValueDal.hasAll(keys)

}