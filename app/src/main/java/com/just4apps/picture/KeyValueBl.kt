package com.just4apps.picture

import android.content.Context
import com.just4apps.picture.shared.database.KeyValueDal
import com.just4apps.picture.shared.utils.queryGallery

class KeyValueBl(context: Context) {
    private val keyValueDal: KeyValueDal = KeyValueDal(context)
    companion object {
        const val DEFAULT_SECONDS_PER_IMAGE = 60
        const val MIN_SECONDS_PER_IMAGE = 1
        const val SECONDS_PER_IMAGE_KEY = "secondsPerImageInt"
        const val MUTE_VIDEOS_KEY = "muteVideosBool"
        const val PLAY_VIDEOS_TO_END_KEY = "playVideosToEndBool"
        const val PERMISSION_DENIED_KEY = "permissionDeniedBool"
        // of the photos and videos, the name is from before videos were supported
        const val IMAGES_URI_KEY = "imagesUriList"
    }

    fun getSecondsPerImage(): Int = keyValueDal
        .getIntOrDefault(SECONDS_PER_IMAGE_KEY, DEFAULT_SECONDS_PER_IMAGE)
        .coerceAtLeast(MIN_SECONDS_PER_IMAGE)

    fun setSecondsPerImage(secondsPerImage: Int): Long = keyValueDal.upsertInt(SECONDS_PER_IMAGE_KEY, secondsPerImage)

    fun getMuteVideos(): Boolean = keyValueDal.getBooleanOrDefault(MUTE_VIDEOS_KEY, true)

    fun setMuteVideos(isMuted: Boolean): Long = keyValueDal.upsertBoolean(MUTE_VIDEOS_KEY, isMuted)

    // if false, videos are shown as long as photos
    fun getPlayVideosToEnd(): Boolean = keyValueDal.getBooleanOrDefault(PLAY_VIDEOS_TO_END_KEY, true)

    fun setPlayVideosToEnd(isToEnd: Boolean): Long = keyValueDal.upsertBoolean(PLAY_VIDEOS_TO_END_KEY, isToEnd)

    // whether the user ever closed the permission prompt without allowing access
    fun getPermissionDenied(): Boolean = keyValueDal.getBooleanOrDefault(PERMISSION_DENIED_KEY, false)

    fun setPermissionDenied(isDenied: Boolean): Long = keyValueDal.upsertBoolean(PERMISSION_DENIED_KEY, isDenied)

    fun getImagesUriList(): List<String> = keyValueDal.getListOrDefault(IMAGES_URI_KEY, listOf())

    // The saved photos and videos that still exist and are accessible. Don't call it on the main thread.
    fun getAvailableImagesUriList(context: Context): List<String> {
        val availableUris = context.queryGallery().map { it.uri.toString() }.toSet()
        return getImagesUriList().filter { it in availableUris }
    }

    fun setImagesUriList(imagesUriList: List<String>): Long = keyValueDal.upsertList(IMAGES_URI_KEY, imagesUriList)

    fun hasAll(keys: List<String>): Boolean = keyValueDal.hasAll(keys)

}