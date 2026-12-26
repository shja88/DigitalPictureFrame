package com.just4apps.picture.shared.utils

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.just4apps.picture.shared.PermissionActivity

private fun fullAccessPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

// On Android 14+, the last permission grants access only to user-selected photos and videos.
fun mediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        fullAccessPermissions() + Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    } else {
        fullAccessPermissions()
    }

fun Context.hasFullMediaAccess(): Boolean = fullAccessPermissions().all { isPermissionGranted(it) }

fun Context.hasMediaAccess(): Boolean = mediaPermissions().any { isPermissionGranted(it) }

// only the photos and videos that the user selected
fun Context.hasLimitedMediaAccess(): Boolean =
    hasMediaAccess() && fullAccessPermissions().none { isPermissionGranted(it) }

fun Activity.redirectToPermissionScreen() {
    startActivity(Intent(this, PermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
    finish()
}

private fun Context.isPermissionGranted(permissionName: String): Boolean =
    ContextCompat.checkSelfPermission(this, permissionName) == PackageManager.PERMISSION_GRANTED
