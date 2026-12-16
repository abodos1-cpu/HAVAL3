package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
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
import androidx.lifecycle.lifecycleScope
import com.example.data.ai.configureAppCheck
import com.example.ui.CockpitViewModel
import com.example.ui.HavalCockpitApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val cockpitViewModel: CockpitViewModel by viewModels()
    private var createdUptimeMillis: Long = 0L
    private var lastSystemBarHideMillis: Long = 0L
    private val deferredHideBarsRunnable = Runnable {
        hideSystemBarsIfVisible(force = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createdUptimeMillis = SystemClock.uptimeMillis()

        // Offload Firebase App Check + SharedPreferences I/O off the Main Thread so initial frame draws immediately
        val launchIntent = intent
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            configureAppCheck(appCtx, launchIntent)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Apply immersive system bar state BEFORE setContent so WMS creates the window with final insets
        // instead of triggering a competing post-attach SurfaceSyncGroup relayout.
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        lastSystemBarHideMillis = createdUptimeMillis

        setContent {
            HavalCockpitApp(viewModel = cockpitViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val decor = window?.decorView ?: return
        decor.removeCallbacks(deferredHideBarsRunnable)
        if (hasFocus && !isFinishing && !isDestroyed) {
            val now = SystemClock.uptimeMillis()
            // Avoid interrupting initial cold-start SurfaceSyncGroup or rapid dialog transitions
            if (now - createdUptimeMillis < 2200L) return
            if (lastSystemBarHideMillis != 0L && now - lastSystemBarHideMillis < 2500L) return
            decor.postDelayed(deferredHideBarsRunnable, 550L)
        }
    }

    override fun onDestroy() {
        window?.decorView?.removeCallbacks(deferredHideBarsRunnable)
        super.onDestroy()
    }

    private fun hideSystemBarsIfVisible(force: Boolean) {
        if (isFinishing || isDestroyed) return
        val decor = window?.decorView ?: return
        val rootInsets = ViewCompat.getRootWindowInsets(decor)
        val barsVisible = if (rootInsets != null) {
            rootInsets.isVisible(WindowInsetsCompat.Type.statusBars()) ||
                rootInsets.isVisible(WindowInsetsCompat.Type.navigationBars())
        } else {
            force
        }
        if (!barsVisible && !force) return
        lastSystemBarHideMillis = SystemClock.uptimeMillis()
        WindowCompat.getInsetsController(window, decor)
            .hide(WindowInsetsCompat.Type.systemBars())
    }
}
