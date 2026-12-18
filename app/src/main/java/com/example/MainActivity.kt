package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.ai.configureAppCheck
import com.example.ui.CockpitViewModel
import com.example.ui.HavalCockpitApp

class MainActivity : ComponentActivity() {
    private val cockpitViewModel: CockpitViewModel by viewModels()
    private var hasCompletedInitialResume: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check synchronously with launch intent BEFORE setContent, ViewModels, or any Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Apply immersive fullscreen before setContent so WindowManager allocates the window
        // already fullscreen (paired with android:windowFullscreen=true in themes.xml).
        applyImmersiveFullscreen(force = true)

        setContent {
            HavalCockpitApp(viewModel = cockpitViewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasCompletedInitialResume) {
            // Re-hide system bars only when returning from another app if they became visible,
            // avoiding any onWindowFocusChanged thrashing during in-app Dialog transitions.
            window?.decorView?.post {
                applyImmersiveFullscreen(force = false)
            }
        } else {
            hasCompletedInitialResume = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun applyImmersiveFullscreen(force: Boolean) {
        if (isFinishing || isDestroyed) return
        val decor = window?.decorView ?: return
        if (!force) {
            val rootInsets = ViewCompat.getRootWindowInsets(decor)
            val barsVisible = rootInsets?.isVisible(WindowInsetsCompat.Type.statusBars()) == true ||
                rootInsets?.isVisible(WindowInsetsCompat.Type.navigationBars()) == true
            if (!barsVisible) return
        }
        val controller = WindowCompat.getInsetsController(window, decor)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
