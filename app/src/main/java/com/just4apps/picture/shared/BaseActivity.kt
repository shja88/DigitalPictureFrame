package com.just4apps.picture.shared

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.just4apps.picture.R
import com.just4apps.picture.shared.utils.hideAllBars
import com.just4apps.picture.shared.utils.hideKeyboard

open class BaseActivity : ComponentActivity() {

    private var backPressedTime: Long = 0
    private val backPressThreshold = 2_000L // 2 seconds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideAllBars()

        // When disabled, the system handles Back and can show its predictive back animation
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(shouldConfirmExit()) {
            override fun handleOnBackPressed() = confirmExit()
        })
    }

    // Whether Back exits the app after a second press, instead of returning to the previous screen
    protected open fun shouldConfirmExit(): Boolean = true

    private fun confirmExit() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < backPressThreshold) {
            // User pressed back twice within threshold: exit
            finishAffinity()
        } else {
            // First press: show a toast
            Toast.makeText(
                this,
                R.string.exit_hint,
                Toast.LENGTH_SHORT
            ).show()
            backPressedTime = currentTime
        }
    }

    override fun finish() {
        hideKeyboard()
        super.finish()
    }
}
