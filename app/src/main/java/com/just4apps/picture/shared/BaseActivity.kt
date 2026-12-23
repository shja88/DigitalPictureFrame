package com.just4apps.picture.shared

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.just4apps.picture.shared.utils.hideAllBars
import com.just4apps.picture.shared.utils.hideKeyboard

open class BaseActivity : ComponentActivity() {

    private var backPressedTime: Long = 0
    private val backPressThreshold = 2_000L // 2 seconds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideAllBars()

        // Create and add a back-press callback that’s always enabled
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = onBackAction()
        })
    }

    protected open fun onBackAction() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < backPressThreshold) {
            // User pressed back twice within threshold: exit
            finishAffinity()
        } else {
            // First press: show a toast
            Toast.makeText(
                this,
                "Press back again to exit",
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
