package com.just4apps.picture.shared

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import com.just4apps.picture.KeyValueBl
import com.just4apps.picture.MainActivity
import com.just4apps.picture.R
import com.just4apps.picture.SettingsActivity
import com.just4apps.picture.shared.utils.addSafeInsetsToPadding
import com.just4apps.picture.shared.utils.hasMediaAccess
import com.just4apps.picture.shared.utils.mediaPermissions
import com.just4apps.picture.shared.utils.okDialogBox


class PermissionActivity : BaseActivity() {
    companion object {
        private const val STATE_NEXT_ACTIVITY_OPEN = "nextActivityOpen"
    }

    private val dbBl = KeyValueBl(this)
    // survives recreation, so the next activity isn't opened twice if this screen is recreated while opening it
    private var isNextActivityOpen = false
    private val nextActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        // called before onResume, which opens the next activity
        isNextActivityOpen = false
    }
    private val readStorageLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (hasMediaAccess()) {
            Log.i("just4apps_com_${this::class.simpleName}", "Permission Granted")
        } else {
            Log.w("just4apps_com_${this::class.simpleName}", "Permission Denied")
            // Android answers false after a final denial, but also if the prompt was closed without an answer
            val canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(this, mediaPermissions().first())
                || !dbBl.getPermissionDenied()
            dbBl.setPermissionDenied(true)
            if (canAskAgain) {
                okDialogBox(getString(R.string.permission_denied_title),
                    getString(R.string.permission_denied_message))
            } else {
                // Android won't show the permission prompt again
                showOpenSettingsDialog()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_permission)
        findViewById<View>(R.id.permissionRoot).addSafeInsetsToPadding()
        isNextActivityOpen = savedInstanceState?.getBoolean(STATE_NEXT_ACTIVITY_OPEN) ?: false

        // Button to request permission
        val requestPermissionButton = findViewById<Button>(R.id.requestPermissionButton)
        requestPermissionButton.setOnClickListener { _: View? ->
            requestPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasMediaAccess() && !isNextActivityOpen) {
            startNextActivity()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_NEXT_ACTIVITY_OPEN, isNextActivityOpen)
    }

    private fun requestPermission() {
        readStorageLauncher.launch(mediaPermissions())
    }

    private fun showOpenSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_denied_title)
            .setMessage(R.string.permission_blocked_message)
            .setPositiveButton(R.string.open_system_settings) { _, _ ->
                startActivity(Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null)
                ))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun startNextActivity() {
        val nextActivity = if (dbBl.hasAll(MainActivity.REQUIRED_SETTINGS)) {
            MainActivity::class.java
        } else {
            SettingsActivity::class.java
        }
        isNextActivityOpen = true
        nextActivityLauncher.launch(Intent(this, nextActivity))
    }
}
