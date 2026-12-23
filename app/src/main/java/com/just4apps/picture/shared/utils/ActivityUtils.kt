package com.just4apps.picture.shared.utils

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.CountDownTimer
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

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

fun Activity.hideKeyboard() {
    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    // Find the currently focused view, so we can grab the correct window token from it.
    val view = currentFocus ?: View(this)
    imm.hideSoftInputFromWindow(view.windowToken, 0)
}

fun Activity.okDialogBox(title: String, message: String, secondsToShow: Int) {
    // hold a reference so the NeutralButton can cancel it
    var countdown: CountDownTimer? = null

    // build & show the dialog
    val dialog = AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(message)
        .setNeutralButton("OK (${secondsToShow}s)") { dlg, _ ->
            countdown?.cancel()
            dlg.dismiss()
        }
        .create()
    dialog.show()

    countdown = object : CountDownTimer(secondsToShow * 1000L, 1000) {
        override fun onTick(millisUntilFinished: Long) {
            val secondsLeft = millisUntilFinished / 1000
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                ?.text = "OK (${secondsLeft+1}s)"
        }
        override fun onFinish() {
            if (dialog.isShowing) {
                dialog.dismiss()
            }
        }
    }.also { it.start() }
}

fun Activity.okDialogBox(title: String, message: String) {
    okDialogBox(title, message, 6)
}
