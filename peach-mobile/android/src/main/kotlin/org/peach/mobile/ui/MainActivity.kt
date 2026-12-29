package org.peach.mobile.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.fragment.app.FragmentActivity

/** Main Material 3 Jetpack Compose browser activity hosting live WebView tabs and BiometricPrompt. */
class MainActivity : FragmentActivity() {
    lateinit var controller: BrowserController
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val startUrl = intent?.getStringExtra(EXTRA_URL)?.takeIf { it.isNotBlank() } ?: BrowserTab.DEFAULT_HOME
        controller = BrowserController(applicationContext, startUrl)
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(this)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(this)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) {
                BrowserScreen(
                    controller = controller,
                    onEnsureNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
                        }
                    },
                    onRequestBiometric = { title, subtitle, onVerified, onDenied ->
                        BiometricGate.authenticate(this, title, subtitle, onVerified, onDenied)
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controller.restoreToForeground(this)
    }

    override fun onStop() {
        controller.moveToBackground()
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing) controller.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "url"
    }
}
