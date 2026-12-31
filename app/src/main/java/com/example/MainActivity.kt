package com.example

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import coil.Coil
import coil.ImageLoader
import coil.memory.MemoryCache
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.data.ai.configureAppCheck
import com.example.ui.CockpitViewModel
import com.example.ui.HavalCockpitApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    private val cockpitViewModel: CockpitViewModel by viewModels()
    private var hasCompletedInitialResume: Boolean = false
    private val hasInitialWindowFocusState = mutableStateOf(false)
    private var brightnessStepJob: Job? = null
    private var lastAppliedWindowBrightness: Float = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    private val resumeFullscreenRunnable = Runnable {
        applyImmersiveFullscreen(force = false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check synchronously with launch intent BEFORE setContent, ViewModels, or any Firebase call
        configureAppCheck(this, intent)

        // Configure memory-efficient Coil ImageLoader for 1–2 GB RAM car head units before setContent
        configureMemoryOptimizedCoil(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Fold transient-swipe immersive fullscreen into the initial window setup BEFORE setContent
        // so WindowManager never has to run a secondary mid-startup SurfaceSyncGroup relayout while
        // the cockpit HUD is inflating.
        applyImmersiveFullscreen(force = true)

        // Keep an ultra-fast (<2ms) obsidian frame mounted until WindowManager finishes both initial
        // attach (#0/#1) and post-focus immersive insets sync (#4/#5), while warming Coil on IO.
        setContent {
            var isAppMounted by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                withFrameNanos { }
                withContext(Dispatchers.IO) {
                    Coil.imageLoader(applicationContext)
                }
                withTimeoutOrNull(260L) {
                    snapshotFlow { hasInitialWindowFocusState.value }.first { it }
                }
                withFrameNanos { }
                withFrameNanos { }
                isAppMounted = true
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !hasInitialWindowFocusState.value) {
            hasInitialWindowFocusState.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasCompletedInitialResume) {
            // Re-hide system bars only when returning from another app if they became visible,
            // delayed slightly so app-switch WindowManager transition syncs settle first.
            window?.decorView?.let { decor ->
                decor.removeCallbacks(resumeFullscreenRunnable)
                decor.postDelayed(resumeFullscreenRunnable, 250L)
            }
        } else {
            hasCompletedInitialResume = true
        }
    }

    override fun onPause() {
        window?.decorView?.removeCallbacks(resumeFullscreenRunnable)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onDestroy() {
        window?.decorView?.removeCallbacks(resumeFullscreenRunnable)
        brightnessStepJob?.cancel()
        brightnessStepJob = null
        super.onDestroy()
    }

    /**
     * Adjusts app window brightness via WindowManager.LayoutParams.screenBrightness
     * without requiring WRITE_SETTINGS permission. Uses coarse throttled steps instead of
     * per-VSync window.attributes updates so WindowManager SurfaceSyncGroup never backs up.
     */
    fun applySolarWindowBrightness(enabled: Boolean, targetBrightness: Float) {
        if (isFinishing || isDestroyed) return
        if (!enabled || targetBrightness < 0f || !targetBrightness.isFinite()) {
            brightnessStepJob?.cancel()
            brightnessStepJob = null
            lastAppliedWindowBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            setWindowScreenBrightnessImmediate(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            return
        }

        val clampedTarget = targetBrightness.coerceIn(0.15f, 1.0f)
        val currentWindowVal = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val isInitialApply = lastAppliedWindowBrightness < 0f && currentWindowVal < 0f
        val startBrightness = when {
            lastAppliedWindowBrightness >= 0f -> lastAppliedWindowBrightness
            currentWindowVal >= 0f -> currentWindowVal
            else -> clampedTarget
        }
        val delta = abs(clampedTarget - startBrightness)
        if (isInitialApply || delta < 0.08f) {
            brightnessStepJob?.cancel()
            brightnessStepJob = null
            lastAppliedWindowBrightness = clampedTarget
            setWindowScreenBrightnessImmediate(clampedTarget)
            return
        }

        brightnessStepJob?.cancel()
        brightnessStepJob = lifecycleScope.launch {
            val steps = if (delta > 0.25f) 4 else 2
            for (step in 1..steps) {
                val fraction = step.toFloat() / steps.toFloat()
                val eased = 1f - (1f - fraction) * (1f - fraction)
                val value = (startBrightness + (clampedTarget - startBrightness) * eased)
                    .coerceIn(0.15f, 1.0f)
                lastAppliedWindowBrightness = value
                setWindowScreenBrightnessImmediate(value)
                if (step < steps) {
                    delay(120L)
                }
            }
        }
    }

    private fun setWindowScreenBrightnessImmediate(value: Float) {
        if (isFinishing || isDestroyed) return
        val w = window ?: return
        val attrs = w.attributes
        val alreadyMatches = if (value < 0f) {
            attrs.screenBrightness < 0f
        } else {
            attrs.screenBrightness >= 0f && abs(attrs.screenBrightness - value) < 0.01f
        }
        if (!alreadyMatches) {
            attrs.screenBrightness = value
            w.attributes = attrs
        }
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

    companion object {
        private val isCoilConfigured = AtomicBoolean(false)

        private fun configureMemoryOptimizedCoil(appContext: Context) {
            if (!isCoilConfigured.compareAndSet(false, true)) return
            Coil.setImageLoader {
                val activityManager =
                    appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val maxMemoryPercent = if (activityManager?.isLowRamDevice == true) 0.10 else 0.15
                ImageLoader.Builder(appContext)
                    .memoryCache {
                        MemoryCache.Builder(appContext)
                            .maxSizePercent(maxMemoryPercent)
                            .build()
                    }
                    .allowRgb565(true)
                    .respectCacheHeaders(false)
                    .crossfade(180)
                    .build()
            }
        }
    }
}
