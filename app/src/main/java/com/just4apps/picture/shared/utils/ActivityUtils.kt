package com.just4apps.picture.shared.utils

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.CountDownTimer
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.just4apps.picture.R

fun Activity.hideAllBars() {
    val windowInsetsController = WindowCompat.getInsetsController(
        window, window.decorView
    )
    windowInsetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    ViewCompat.setOnApplyWindowInsetsListener(
        window.decorView
    ) { view: View?, windowInsets: WindowInsetsCompat ->
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
        ViewCompat.onApplyWindowInsets(view!!, windowInsets)
    }
}

// Since Android 15 the app always draws behind the camera cutout and the keyboard.
// These keep a view clear of them. On older versions the system does it and the insets are 0.
private fun View.onSafeInsetsChanged(update: (Insets) -> Unit) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, windowInsets ->
        update(windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars()
                or WindowInsetsCompat.Type.displayCutout()
                or WindowInsetsCompat.Type.ime()
        ))
        windowInsets
    }
}

fun View.addSafeInsetsToPadding() {
    val left = paddingLeft
    val top = paddingTop
    val right = paddingRight
    val bottom = paddingBottom
    onSafeInsetsChanged {
        setPadding(left + it.left, top + it.top, right + it.right, bottom + it.bottom)
    }
}

fun View.addSafeInsetsToMargins() {
    val params = layoutParams as ViewGroup.MarginLayoutParams
    val left = params.leftMargin
    val top = params.topMargin
    val right = params.rightMargin
    val bottom = params.bottomMargin
    onSafeInsetsChanged {
        updateLayoutParams<ViewGroup.MarginLayoutParams> {
            setMargins(left + it.left, top + it.top, right + it.right, bottom + it.bottom)
        }
    }
}

fun Activity.hideKeyboard() {
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    // Find the currently focused view, so we can grab the correct window token from it.
    val view = currentFocus ?: View(this)
    imm.hideSoftInputFromWindow(view.windowToken, 0)
}

fun ComponentActivity.okDialogBox(title: String, message: String, secondsToShow: Int) {
    // build & show the dialog
    val dialog = AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(message)
        .setNeutralButton(getString(R.string.ok_countdown, secondsToShow), null)
        .create()
    dialog.show()

    val countdown = object : CountDownTimer(secondsToShow * 1000L, 1000) {
        override fun onTick(millisUntilFinished: Long) {
            val secondsLeft = (millisUntilFinished / 1000).toInt()
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                ?.text = getString(R.string.ok_countdown, secondsLeft + 1)
        }
        override fun onFinish() {
            dialog.dismiss()
        }
    }.start()

    // closing the dialog after its screen is gone would crash
    val closeWithScreen = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) = dialog.dismiss()
    }
    lifecycle.addObserver(closeWithScreen)
    dialog.setOnDismissListener {
        countdown.cancel()
        lifecycle.removeObserver(closeWithScreen)
    }
}

fun ComponentActivity.okDialogBox(title: String, message: String) {
    okDialogBox(title, message, 6)
}
