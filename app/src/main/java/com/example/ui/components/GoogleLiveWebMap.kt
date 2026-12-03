package com.example.ui.components

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

enum class LiveMapStyleMode(val id: String, val labelAr: String, val googleLayer: String) {
    NIGHT_TRAFFIC("night", "ليلي + زحام", "m,traffic"),
    DAY_TRAFFIC("day", "قوقل نهاري", "m,traffic"),
    SATELLITE("hybrid", "قمر صناعي", "y");

    companion object {
        fun fromId(id: String): LiveMapStyleMode =
            entries.firstOrNull { it.id == id } ?: NIGHT_TRAFFIC
    }
}

private class LiveMapJsBridge(
    private val onDispatch: (Runnable) -> Unit,
    private val onZoomChanged: (Int) -> Unit,
    private val onTilePipelineFailed: () -> Unit
) {
    @JavascriptInterface
    fun onZoomChangedFromJs(newZoom: Int) {
        onDispatch(Runnable { onZoomChanged(newZoom.coerceIn(4, 20)) })
    }

    @JavascriptInterface
    fun onAllTilesFailedFromJs() {
        onDispatch(Runnable { onTilePipelineFailed() })
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility", "AddJavascriptInterface")
@Composable
fun GoogleLiveWebMap(
    latitude: Double,
    longitude: Double,
    bearingDeg: Float,
    speedKmh: Int,
    zoomLevel: Int,
    styleMode: LiveMapStyleMode,
    recenterToken: Int,
    onZoomChangedByUser: (Int) -> Unit = {},
    onMapTileLoadFallback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPageReady by remember { mutableStateOf(false) }
    val latestOnZoomChanged by rememberUpdatedState(onZoomChangedByUser)
    val latestOnTileFallback by rememberUpdatedState(onMapTileLoadFallback)

    val initialHtml = remember {
        buildLiveGoogleTileMapHtml(
            initialLat = latitude,
            initialLon = longitude,
            initialBearing = bearingDeg,
            initialZoom = zoomLevel.coerceIn(4, 20),
            initialStyle = styleMode
        )
    }

    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#0A0F18"))
            isHorizontalScrollBarEnabled = false
            isVerticalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER

            val targetWebView = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(targetWebView, true)
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                blockNetworkImage = false
                setGeolocationEnabled(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                cacheMode = WebSettings.LOAD_DEFAULT
                builtInZoomControls = false
                displayZoomControls = false
                setSupportZoom(false)
                // Remove WebView "; wv" marker so map tile endpoints treat it as standard Android Chrome
                userAgentString = userAgentString
                    .replace("; wv", "")
                    .replace("Version/4.0 ", "")
            }

            addJavascriptInterface(
                LiveMapJsBridge(
                    onDispatch = { action -> post(action) },
                    onZoomChanged = { newZoom -> latestOnZoomChanged(newZoom) },
                    onTilePipelineFailed = { latestOnTileFallback() }
                ),
                "AndroidMapBridge"
            )

            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }

            webChromeClient = object : WebChromeClient() {
                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    callback?.invoke(origin, true, false)
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    isPageReady = true
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        latestOnTileFallback()
                    }
                }
            }

            loadDataWithBaseURL(
                "https://maps.google.com/",
                initialHtml,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    LaunchedEffect(isPageReady, latitude, longitude, bearingDeg, speedKmh) {
        if (!isPageReady) return@LaunchedEffect
        val js = String.format(
            Locale.US,
            "if(window.updateVehicle){window.updateVehicle(%.6f,%.6f,%.1f,%d);}",
            latitude,
            longitude,
            bearingDeg,
            speedKmh
        )
        webView.evaluateJavascript(js, null)
    }

    LaunchedEffect(isPageReady, zoomLevel) {
        if (!isPageReady) return@LaunchedEffect
        val clampedZoom = zoomLevel.coerceIn(4, 20)
        webView.evaluateJavascript(
            "if(window.setMapZoom){window.setMapZoom($clampedZoom);}",
            null
        )
    }

    LaunchedEffect(isPageReady, styleMode) {
        if (!isPageReady) return@LaunchedEffect
        webView.evaluateJavascript(
            "if(window.setMapStyleMode){window.setMapStyleMode('${styleMode.id}');}",
            null
        )
    }

    LaunchedEffect(isPageReady, recenterToken) {
        if (!isPageReady || recenterToken <= 0) return@LaunchedEffect
        webView.evaluateJavascript(
            "if(window.recenterVehicle){window.recenterVehicle();}",
            null
        )
    }

    DisposableEffect(webView) {
        onDispose {
            try {
                webView.removeJavascriptInterface("AndroidMapBridge")
                webView.stopLoading()
                webView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}

internal fun buildLiveGoogleTileMapHtml(
    initialLat: Double,
    initialLon: Double,
    initialBearing: Float,
    initialZoom: Int,
    initialStyle: LiveMapStyleMode
): String {
    val latStr = String.format(Locale.US, "%.6f", initialLat)
    val lonStr = String.format(Locale.US, "%.6f", initialLon)
    val bearingStr = String.format(Locale.US, "%.1f", initialBearing)
    return """
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; -webkit-tap-highlight-color: transparent; }
  html, body, #map { width: 100%; height: 100%; overflow: hidden; background: #0A0F18; touch-action: none; user-select: none; }
  #tileLayer { position: absolute; inset: 0; transform-origin: 0 0; will-change: transform; }
  .night-filter { filter: invert(90%) hue-rotate(180deg) brightness(95%) contrast(94%) saturate(110%); }
  .day-filter { filter: none; }
  .tile { position: absolute; width: 256px; height: 256px; pointer-events: none; image-rendering: auto; opacity: 0; transition: opacity 140ms ease-out; }
  .tile.loaded { opacity: 1; }
  #carWrap { position: absolute; width: 48px; height: 48px; margin-left: -24px; margin-top: -24px; pointer-events: none; z-index: 20; transition: left 180ms linear, top 180ms linear; }
  #carPulse { position: absolute; inset: 6px; border-radius: 50%; background: rgba(229,184,75,0.28); border: 1.5px solid rgba(229,184,75,0.65); animation: pulse 2s infinite; }
  #carArrow { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; transition: transform 180ms linear; }
  @keyframes pulse { 0% { transform: scale(0.85); opacity: 0.9; } 70% { transform: scale(1.45); opacity: 0.15; } 100% { transform: scale(0.85); opacity: 0.9; } }
  #attr { position: absolute; left: 8px; bottom: 6px; z-index: 25; font-family: sans-serif; font-size: 10px; color: rgba(255,255,255,0.7); background: rgba(8,12,20,0.62); padding: 2px 6px; border-radius: 6px; pointer-events: none; }
</style>
</head>
<body>
<div id="map">
  <div id="tileLayer" class="${if (initialStyle == LiveMapStyleMode.NIGHT_TRAFFIC) "night-filter" else "day-filter"}"></div>
  <div id="carWrap">
    <div id="carPulse"></div>
    <div id="carArrow">
      <svg width="32" height="32" viewBox="0 0 36 36">
        <circle cx="18" cy="18" r="15" fill="rgba(10,15,24,0.88)" stroke="#E5B84B" stroke-width="2.2"/>
        <path d="M18 6 L26 26 L18 21 L10 26 Z" fill="#E5B84B" stroke="#FFFFFF" stroke-width="1.2" stroke-linejoin="round"/>
      </svg>
    </div>
  </div>
  <div id="attr">Google Maps Live</div>
</div>
<script>
(function() {
  var TILE = 256;
  var state = {
    lat: $latStr,
    lon: $lonStr,
    bearing: $bearingStr,
    centerLat: $latStr,
    centerLon: $lonStr,
    zoom: $initialZoom,
    style: '${initialStyle.id}',
    autoFollow: true
  };
  var mapEl = document.getElementById('map');
  var tileLayer = document.getElementById('tileLayer');
  var carWrap = document.getElementById('carWrap');
  var carArrow = document.getElementById('carArrow');
  var activeTiles = new Map();
  var loadedTileCount = 0;
  var failedTileCount = 0;
  var fallbackNotified = false;

  function notifyZoom() {
    if (window.AndroidMapBridge && window.AndroidMapBridge.onZoomChangedFromJs) {
      window.AndroidMapBridge.onZoomChangedFromJs(state.zoom);
    }
  }

  function clampLat(lat) { return Math.max(-85.0511, Math.min(85.0511, lat)); }
  function worldSize(z) { return TILE * Math.pow(2, z); }
  function lonToPx(lon, z) { return ((lon + 180) / 360) * worldSize(z); }
  function latToPx(lat, z) {
    var rad = clampLat(lat) * Math.PI / 180;
    var s = Math.sin(rad);
    return (0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI)) * worldSize(z);
  }
  function pxToLon(x, z) { return (x / worldSize(z)) * 360 - 180; }
  function pxToLat(y, z) {
    var n = Math.PI - (2 * Math.PI * y) / worldSize(z);
    return (180 / Math.PI) * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
  }

  function tileUrl(x, y, z) {
    var sub = Math.abs(x + y) % 4;
    var lyrs = state.style === 'hybrid' ? 'y' : 'm,traffic';
    return 'https://mt' + sub + '.google.com/vt/lyrs=' + lyrs + '&hl=ar&x=' + x + '&y=' + y + '&z=' + z;
  }

  function osmFallbackUrl(x, y, z) {
    return 'https://tile.openstreetmap.org/' + z + '/' + x + '/' + y + '.png';
  }

  function updateFilter() {
    tileLayer.className = state.style === 'night' ? 'night-filter' : 'day-filter';
  }

  function render() {
    var w = mapEl.clientWidth || 400;
    var h = mapEl.clientHeight || 300;
    var z = state.zoom;
    var maxTiles = Math.pow(2, z);

    var cx = lonToPx(state.centerLon, z);
    var cy = latToPx(state.centerLat, z);
    var topLeftX = cx - w / 2;
    var topLeftY = cy - h / 2;

    var minTx = Math.floor(topLeftX / TILE) - 1;
    var maxTx = Math.floor((topLeftX + w) / TILE) + 1;
    var minTy = Math.max(0, Math.floor(topLeftY / TILE) - 1);
    var maxTy = Math.min(maxTiles - 1, Math.floor((topLeftY + h) / TILE) + 1);

    var needed = new Set();
    for (var tx = minTx; tx <= maxTx; tx++) {
      var wrappedX = ((tx % maxTiles) + maxTiles) % maxTiles;
      for (var ty = minTy; ty <= maxTy; ty++) {
        var key = z + '_' + tx + '_' + ty + '_' + state.style;
        needed.add(key);
        var img = activeTiles.get(key);
        if (!img) {
          img = document.createElement('img');
          img.className = 'tile';
          img.draggable = false;
          (function(el, wx, wy, wz) {
            el.onload = function() {
              loadedTileCount++;
              failedTileCount = 0;
              el.classList.add('loaded');
            };
            el.onerror = function() {
              if (!el.dataset.fb) {
                el.dataset.fb = '1';
                el.src = osmFallbackUrl(wx, wy, wz);
              } else {
                failedTileCount++;
                if (loadedTileCount === 0 && failedTileCount >= 8 && !fallbackNotified) {
                  fallbackNotified = true;
                  if (window.AndroidMapBridge && window.AndroidMapBridge.onAllTilesFailedFromJs) {
                    window.AndroidMapBridge.onAllTilesFailedFromJs();
                  }
                }
              }
            };
          })(img, wrappedX, ty, z);
          img.src = tileUrl(wrappedX, ty, z);
          tileLayer.appendChild(img);
          activeTiles.set(key, img);
        }
        img.style.left = (tx * TILE - topLeftX) + 'px';
        img.style.top = (ty * TILE - topLeftY) + 'px';
      }
    }

    activeTiles.forEach(function(img, key) {
      if (!needed.has(key)) {
        if (img.parentNode) img.parentNode.removeChild(img);
        activeTiles.delete(key);
      }
    });

    var carX = lonToPx(state.lon, z) - topLeftX;
    var carY = latToPx(state.lat, z) - topLeftY;
    carWrap.style.left = carX + 'px';
    carWrap.style.top = carY + 'px';
    carArrow.style.transform = 'rotate(' + state.bearing + 'deg)';
  }

  function panBy(dx, dy) {
    state.autoFollow = false;
    var z = state.zoom;
    var cx = lonToPx(state.centerLon, z) - dx;
    var cy = latToPx(state.centerLat, z) - dy;
    state.centerLon = pxToLon(cx, z);
    state.centerLat = clampLat(pxToLat(cy, z));
    render();
  }

  // Unified pointer/touch pan + pinch-zoom + double-tap
  var dragging = false;
  var lastX = 0, lastY = 0;
  var lastPinchDist = 0;
  var lastTapTime = 0;

  mapEl.addEventListener('touchstart', function(e) {
    if (e.touches.length === 1) {
      dragging = true;
      lastX = e.touches[0].clientX;
      lastY = e.touches[0].clientY;
      var now = Date.now();
      if (now - lastTapTime < 280) {
        if (state.zoom < 19) { state.zoom++; notifyZoom(); render(); }
      }
      lastTapTime = now;
    } else if (e.touches.length === 2) {
      dragging = false;
      var dx = e.touches[0].clientX - e.touches[1].clientX;
      var dy = e.touches[0].clientY - e.touches[1].clientY;
      lastPinchDist = Math.hypot(dx, dy);
    }
  }, { passive: true });

  mapEl.addEventListener('touchmove', function(e) {
    if (e.touches.length === 1 && dragging) {
      var x = e.touches[0].clientX;
      var y = e.touches[0].clientY;
      panBy(x - lastX, y - lastY);
      lastX = x;
      lastY = y;
    } else if (e.touches.length === 2) {
      var dx = e.touches[0].clientX - e.touches[1].clientX;
      var dy = e.touches[0].clientY - e.touches[1].clientY;
      var dist = Math.hypot(dx, dy);
      if (lastPinchDist > 0) {
        if (dist - lastPinchDist > 42 && state.zoom < 19) {
          state.zoom++;
          lastPinchDist = dist;
          notifyZoom();
          render();
        } else if (lastPinchDist - dist > 42 && state.zoom > 5) {
          state.zoom--;
          lastPinchDist = dist;
          notifyZoom();
          render();
        }
      }
    }
  }, { passive: true });

  mapEl.addEventListener('touchend', function() { dragging = false; lastPinchDist = 0; });

  mapEl.addEventListener('mousedown', function(e) {
    dragging = true;
    lastX = e.clientX;
    lastY = e.clientY;
  });
  window.addEventListener('mousemove', function(e) {
    if (!dragging) return;
    panBy(e.clientX - lastX, e.clientY - lastY);
    lastX = e.clientX;
    lastY = e.clientY;
  });
  window.addEventListener('mouseup', function() { dragging = false; });
  window.addEventListener('resize', render);

  window.updateVehicle = function(lat, lon, bearing, speed) {
    state.lat = lat;
    state.lon = lon;
    state.bearing = bearing;
    if (state.autoFollow) {
      state.centerLat = lat;
      state.centerLon = lon;
    }
    render();
  };

  window.setMapZoom = function(z) {
    var nz = Math.max(4, Math.min(20, z));
    if (nz !== state.zoom) {
      state.zoom = nz;
      render();
    }
  };

  window.setMapStyleMode = function(mode) {
    if (mode !== state.style) {
      state.style = mode;
      failedTileCount = 0;
      fallbackNotified = false;
      updateFilter();
      render();
    }
  };

  window.recenterVehicle = function() {
    state.autoFollow = true;
    state.centerLat = state.lat;
    state.centerLon = state.lon;
    render();
  };

  updateFilter();
  render();
})();
</script>
</body>
</html>
""".trimIndent()
}
