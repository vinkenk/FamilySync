package com.familyhub.app

import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.familyhub.app.security.AppLock
import com.familyhub.app.ui.FamilyHubRoot
import com.familyhub.app.ui.theme.FamilyHubTheme
import com.familyhub.app.ui.theme.ThemeStore
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/** A FragmentActivity so the face / fingerprint prompt can be shown. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppLock.onAppStart(this)
        ThemeStore.load(this)
        setContent {
            val kidTheme by ThemeStore.theme.collectAsState()
            FamilyHubTheme(kidTheme = kidTheme) {
                FamilyHubRoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // With face / fingerprint unlock on, the recent-apps screen shows a blank card
        // instead of the family's calendar or chat. (Android 13 and newer.)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(!AppLock.isEnabled(this))
        }
        AppLock.onForeground(this)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.onBackground()
    }
}
