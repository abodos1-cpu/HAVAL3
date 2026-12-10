package com.example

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
import com.example.ui.CockpitViewModel
import com.example.ui.HavalCockpitApp

class MainActivity : ComponentActivity() {
    private val cockpitViewModel: CockpitViewModel by viewModels()
    private var lastSystemBarHideMillis: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Configure hidden system bars synchronously before setContent/initial ViewRootImpl attach
        // so WMS does not trigger a delayed inset-resize SurfaceSyncGroup mid-startup.
        hideSystemBars()

        setContent {
            HavalCockpitApp(viewModel = cockpitViewModel)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !isFinishing && !isDestroyed) {
            val now = android.os.SystemClock.uptimeMillis()
            if (lastSystemBarHideMillis != 0L && now - lastSystemBarHideMillis < 2500L) return
            window.decorView.post {
                if (!isFinishing && !isDestroyed) {
                    val rootInsets = ViewCompat.getRootWindowInsets(window.decorView)
                    val barsVisible = rootInsets?.isVisible(WindowInsetsCompat.Type.statusBars()) == true ||
                        rootInsets?.isVisible(WindowInsetsCompat.Type.navigationBars()) == true
                    if (barsVisible) {
                        hideSystemBars()
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        lastSystemBarHideMillis = android.os.SystemClock.uptimeMillis()
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
