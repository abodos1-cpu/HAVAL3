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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.ai.configureAppCheck
import com.example.ui.CockpitViewModel
import com.example.ui.HavalCockpitApp
import kotlinx.coroutines.delay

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

        // Complete the initial WindowManager SurfaceSyncGroup (#0) in <30ms with a pure obsidian
        // frame before instantiating CockpitViewModel, loading TTF fonts, or composing the full HUD,
        // then apply transient-swipe immersive fullscreen after the window transaction has settled.
        setContent {
            var isAppMounted by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                withFrameNanos { }
                isAppMounted = true
                withFrameNanos { }
                withFrameNanos { }
                delay(420L)
                applyImmersiveFullscreen(force = false)
            }

            if (isAppMounted) {
                HavalCockpitApp(viewModel = cockpitViewModel)
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.compose.ui.graphics.Color(0xFF06090F))
                )
            }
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
            val barsVisible = rootInsets == null ||
                rootInsets.isVisible(WindowInsetsCompat.Type.statusBars()) ||
                rootInsets.isVisible(WindowInsetsCompat.Type.navigationBars())
            if (!barsVisible) return
        }
        val controller = WindowCompat.getInsetsController(window, decor)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
