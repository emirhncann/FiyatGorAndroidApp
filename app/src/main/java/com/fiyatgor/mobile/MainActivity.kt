package com.fiyatgor.mobile

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.fiyatgor.mobile.data.PreferencesManager
import com.fiyatgor.mobile.ui.navigation.AppNavigation
import com.fiyatgor.mobile.ui.theme.FiyatgorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        // Klavyenin hiçbir zaman otomatik açılmaması için Activity seviyesinde ayar.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)

        // Kiosk modu açıksa uygulama yeniden başladığında kilidi yeniden uygula.
        val prefs = PreferencesManager(this)
        if (prefs.kioskEnabled) {
            try {
                startLockTask()
            } catch (e: IllegalStateException) {
                // Cihaz zaten kilitli ya da izin yok — crash olmadan devam et.
            }
        }

        setContent {
            FiyatgorTheme {
                AppNavigation()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
