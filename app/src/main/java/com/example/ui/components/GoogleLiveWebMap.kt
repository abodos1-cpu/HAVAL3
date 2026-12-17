package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

private val ALLOWED_GOOGLE_TILE_HOSTS = setOf(
    "mt0.google.com",
    "mt1.google.com",
    "mt2.google.com",
    "mt3.google.com"
)
private val ALLOWED_CARTO_TILE_HOSTS = setOf(
    "a.basemaps.cartocdn.com",
    "b.basemaps.cartocdn.com",
    "c.basemaps.cartocdn.com",
    "d.basemaps.cartocdn.com"
)
private val OSM_TILE_PATH_REGEX = Regex("""^/\d{1,2}/\d+/\d+\.png$""")
private const val MAX_MAP_TILE_BYTES = 2 * 1024 * 1024 // 2 MB cap per 256x256 tile
private const val TILE_CACHE_CAPACITY = 48

internal fun isAllowedWebMapOrigin(origin: String?): Boolean {
    if (origin.isNullOrBlank()) return false
    val parsed = origin.trim().toHttpUrlOrNull() ?: return false
    return parsed.scheme == "https" &&
        parsed.host.equals("localhost", ignoreCase = true) &&
        parsed.port == 443 &&
        parsed.encodedUsername.isEmpty() &&
        parsed.encodedPassword.isEmpty()
}

internal fun isAllowedWebMapNavigation(uri: Uri?): Boolean {
    if (uri == null) return false
    return isAllowedWebMapOrigin(uri.toString())
}

/**
 * Strictly allowlists only HTTPS map tile image requests from verified tile providers
 * and the internal localhost base document; blocks all other third-party network traffic.
 */
internal fun isAllowedWebMapTileUrl(rawUrl: String?): Boolean {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.any(Char::isWhitespace) || trimmed.contains("..")) {
        return false
    }
    val parsed = trimmed.toHttpUrlOrNull() ?: return false
    if (parsed.scheme != "https" || parsed.port != 443) return false
    if (parsed.encodedUsername.isNotEmpty() || parsed.encodedPassword.isNotEmpty()) return false

    val host = parsed.host.lowercase(Locale.US)
    val path = parsed.encodedPath
    return when {
        host == "localhost" -> path == "/" || path.isEmpty()
        host in ALLOWED_GOOGLE_TILE_HOSTS -> path.startsWith("/vt/")
        host == "server.arcgisonline.com" ->
            path.startsWith("/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
        host in ALLOWED_CARTO_TILE_HOSTS ->
            path.startsWith("/dark_all/") || path.startsWith("/rastertiles/voyager/")
        host == "tile.openstreetmap.org" -> OSM_TILE_PATH_REGEX.matches(path)
        else -> false
    }
}

internal fun isAllowedWebMapTileRequest(uri: Uri?): Boolean =
    isAllowedWebMapTileUrl(uri?.toString())

enum class LiveMapStyleMode(val id: String, val labelAr: String, val googleLayer: String) {
    NIGHT_TRAFFIC("night", "ليلي + زحام", "m,traffic"),
    DAY_TRAFFIC("day", "قوقل نهاري", "m,traffic"),
    SATELLITE("hybrid", "قمر صناعي", "y");

    companion object {
        fun fromId(id: String): LiveMapStyleMode =
            entries.firstOrNull { it.id == id } ?: NIGHT_TRAFFIC
    }
}

private data class CachedMapTile(
    val bitmap: ImageBitmap,
    val tier: Int
)

private data class TileCoord(
    val tx: Int,
    val ty: Int,
    val wrappedX: Int,
    val zoom: Int,
    val styleId: String
) {
    val cacheKey: String get() = "${zoom}_${wrappedX}_${ty}_$styleId"
}

/**
 * Pure native HTTPS map tile loader with strict host/path allowlisting, zero cookies,
 * zero disk caching, no redirects, bounded response reads, and an in-memory LRU bitmap cache.
 * Eliminates Chromium WebView renderer process crashes and SurfaceSyncGroup stalls.
 */
private object NativeMapTileRepository {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .cache(null)
        .build()

    private val downloadSemaphore = Semaphore(permits = 6)
    private val cacheLock = Any()
    private val tileCache = LruCache<String, CachedMapTile>(TILE_CACHE_CAPACITY)

    fun getCached(key: String): CachedMapTile? = synchronized(cacheLock) {
        tileCache.get(key)
    }

    fun clearAll() = synchronized(cacheLock) {
        tileCache.evictAll()
    }

    private fun putCached(key: String, tile: CachedMapTile) = synchronized(cacheLock) {
        tileCache.put(key, tile)
    }

    fun tileUrlForTier(x: Int, y: Int, z: Int, style: LiveMapStyleMode, tier: Int): String {
        val sub = abs(x + y) % 4
        return when (tier) {
            0 -> {
                val lyrs = if (style == LiveMapStyleMode.SATELLITE) "y" else "m,traffic"
                "https://mt$sub.google.com/vt/lyrs=$lyrs&hl=ar&x=$x&y=$y&z=$z"
            }
            1 -> {
                val lyrs = if (style == LiveMapStyleMode.SATELLITE) "s" else "m"
                "https://mt$sub.google.com/vt/lyrs=$lyrs&hl=ar&x=$x&y=$y&z=$z"
            }
            2 -> {
                if (style == LiveMapStyleMode.SATELLITE) {
                    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                } else {
                    val cartoSub = when (sub) {
                        0 -> "a"
                        1 -> "b"
                        2 -> "c"
                        else -> "d"
                    }
                    val cartoStyle = if (style == LiveMapStyleMode.NIGHT_TRAFFIC) {
                        "dark_all"
                    } else {
                        "rastertiles/voyager"
                    }
                    "https://$cartoSub.basemaps.cartocdn.com/$cartoStyle/$z/$x/$y.png"
                }
            }
            else -> "https://tile.openstreetmap.org/$z/$x/$y.png"
        }
    }

    suspend fun fetchTileWithFallback(
        coord: TileCoord,
        style: LiveMapStyleMode,
        startTier: Int
    ): CachedMapTile? {
        getCached(coord.cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            downloadSemaphore.withPermit {
                getCached(coord.cacheKey)?.let { return@withPermit it }
                val firstTier = startTier.coerceIn(0, 3)
                for (tier in firstTier..3) {
                    val url = tileUrlForTier(
                        x = coord.wrappedX,
                        y = coord.ty,
                        z = coord.zoom,
                        style = style,
                        tier = tier
                    )
                    if (!isAllowedWebMapTileUrl(url)) continue
                    val bitmap = downloadTileBitmap(url)
                    if (bitmap != null) {
                        val entry = CachedMapTile(bitmap = bitmap, tier = tier)
                        putCached(coord.cacheKey, entry)
                        return@withPermit entry
                    }
                }
                null
            }
        }
    }

    private fun downloadTileBitmap(url: String): ImageBitmap? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "image/png,image/jpeg,image/webp,*/*;q=0.8")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val contentLength = body.contentLength()
                if (contentLength > MAX_MAP_TILE_BYTES) return null
                val bytes = readBoundedBytes(body.byteStream(), MAX_MAP_TILE_BYTES) ?: return null
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                decoded.asImageBitmap()
            }
        } catch (_: IOException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readBoundedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream(16 * 1024)
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}

private fun clampLat(lat: Double): Double = lat.coerceIn(-85.0511, 85.0511)
private fun worldSize(zoom: Int, tileSizePx: Double): Double = tileSizePx * 2.0.pow(zoom)
private fun lonToPx(lon: Double, zoom: Int, tileSizePx: Double): Double =
    ((lon + 180.0) / 360.0) * worldSize(zoom, tileSizePx)

private fun latToPx(lat: Double, zoom: Int, tileSizePx: Double): Double {
    val rad = Math.toRadians(clampLat(lat))
    val s = sin(rad)
    return (0.5 - ln((1.0 + s) / (1.0 - s)) / (4.0 * PI)) * worldSize(zoom, tileSizePx)
}

private fun pxToLon(x: Double, zoom: Int, tileSizePx: Double): Double {
    val raw = (x / worldSize(zoom, tileSizePx)) * 360.0 - 180.0
    return ((raw + 540.0) % 360.0) - 180.0
}

private fun pxToLat(y: Double, zoom: Int, tileSizePx: Double): Double {
    val n = PI - (2.0 * PI * y) / worldSize(zoom, tileSizePx)
    return clampLat(Math.toDegrees(atan(0.5 * (exp(n) - exp(-n)))))
}

// Native equivalent of invert(90%) + hue-rotate(180deg) so daytime tiles render in rich night mode
// while preserving road/traffic/water hues with zero Chromium GPU filter overhead.
private val NIGHT_MAP_COLOR_FILTER = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.482f, -1.201f, -0.121f, 0f, 218f,
            -0.358f, -0.361f, -0.121f, 0f, 218f,
            -0.358f, -1.201f, 0.719f, 0f, 224f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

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
    val density = LocalDensity.current
    val tileSizePx = remember(density) { with(density) { 256.dp.toPx().toDouble() } }
    val safeLat = if (latitude.isFinite()) clampLat(latitude) else 24.7136
    val safeLon = if (longitude.isFinite()) longitude.coerceIn(-180.0, 180.0) else 46.6753
    val safeBearing = if (bearingDeg.isFinite()) bearingDeg else 0f

    var centerLat by remember { mutableDoubleStateOf(safeLat) }
    var centerLon by remember { mutableDoubleStateOf(safeLon) }
    var autoFollow by remember { mutableStateOf(true) }
    var currentZoom by remember { mutableIntStateOf(zoomLevel.coerceIn(4, 19)) }
    var pinchAccum by remember { mutableFloatStateOf(1f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var activeProviderTier by remember { mutableIntStateOf(0) }
    var tileRevision by remember { mutableIntStateOf(0) }
    var retryEpoch by remember { mutableIntStateOf(0) }
    var loadedTileCount by remember { mutableIntStateOf(0) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lastLoadedTier by remember { mutableIntStateOf(0) }

    val latestOnZoomChanged by rememberUpdatedState(onZoomChangedByUser)
    val latestOnTileFallback by rememberUpdatedState(onMapTileLoadFallback)
    val latestCenterLat by rememberUpdatedState(centerLat)
    val latestCenterLon by rememberUpdatedState(centerLon)
    val latestZoom by rememberUpdatedState(currentZoom)

    // Keep zoom synced with external +/- buttons
    LaunchedEffect(zoomLevel) {
        val clamped = zoomLevel.coerceIn(4, 19)
        if (clamped != currentZoom) {
            currentZoom = clamped
        }
    }

    // Follow live GPS position while autoFollow is active
    LaunchedEffect(safeLat, safeLon, autoFollow) {
        if (autoFollow) {
            centerLat = safeLat
            centerLon = safeLon
        }
    }

    // Reset preferred tier when user switches style mode
    LaunchedEffect(styleMode) {
        activeProviderTier = 0
        loadedTileCount = 0
        failedAttempts = 0
    }

    // Handle recenter button & retry
    LaunchedEffect(recenterToken) {
        if (recenterToken > 0) {
            autoFollow = true
            centerLat = safeLat
            centerLon = safeLon
            activeProviderTier = 0
            failedAttempts = 0
            retryEpoch++
        }
    }

    val visibleTiles = remember(viewportSize, centerLat, centerLon, currentZoom, styleMode, tileSizePx) {
        val w = viewportSize.width
        val h = viewportSize.height
        if (w <= 0 || h <= 0) {
            emptyList()
        } else {
            val z = currentZoom.coerceIn(4, 19)
            val maxTiles = 1 shl z
            val cx = lonToPx(centerLon, z, tileSizePx)
            val cy = latToPx(centerLat, z, tileSizePx)
            val topLeftX = cx - w / 2.0
            val topLeftY = cy - h / 2.0

            val minTx = floor(topLeftX / tileSizePx).toInt()
            val maxTx = floor((topLeftX + w) / tileSizePx).toInt()
            val minTy = floor(topLeftY / tileSizePx).toInt().coerceAtLeast(0)
            val maxTy = floor((topLeftY + h) / tileSizePx).toInt().coerceAtMost(maxTiles - 1)

            buildList {
                for (tx in minTx..maxTx) {
                    val wrappedX = ((tx % maxTiles) + maxTiles) % maxTiles
                    for (ty in minTy..maxTy) {
                        if (size >= 36) break
                        add(
                            TileCoord(
                                tx = tx,
                                ty = ty,
                                wrappedX = wrappedX,
                                zoom = z,
                                styleId = styleMode.id
                            )
                        )
                    }
                }
            }
        }
    }

    // Fetch missing visible tiles asynchronously off the Main Thread
    LaunchedEffect(visibleTiles, styleMode, retryEpoch) {
        if (visibleTiles.isEmpty()) return@LaunchedEffect
        val missing = visibleTiles.filter { NativeMapTileRepository.getCached(it.cacheKey) == null }
        if (missing.isEmpty()) {
            if (loadedTileCount == 0) {
                loadedTileCount = visibleTiles.size
            }
            return@LaunchedEffect
        }
        missing.forEach { coord ->
            launch {
                val loaded = NativeMapTileRepository.fetchTileWithFallback(
                    coord = coord,
                    style = styleMode,
                    startTier = activeProviderTier
                )
                if (loaded != null) {
                    if (loaded.tier > activeProviderTier) {
                        activeProviderTier = loaded.tier
                    }
                    lastLoadedTier = loaded.tier
                    loadedTileCount++
                    tileRevision++
                } else {
                    failedAttempts++
                    if (loadedTileCount == 0 && failedAttempts >= missing.size.coerceAtLeast(3)) {
                        latestOnTileFallback()
                    }
                }
            }
        }
    }

    val attributionLabel = when {
        lastLoadedTier <= 1 -> "Google Maps Live"
        lastLoadedTier == 2 -> "Live Map HD"
        else -> "OpenStreetMap"
    }
    val showStatusPill = loadedTileCount == 0
    val statusText = if (failedAttempts > 0) {
        "تعذر تحميل الخريطة — اضغط للتحديث"
    } else {
        "جاري تحميل خرائط قوقل..."
    }

    Box(
        modifier = modifier
            .background(Color(0xFF0E1522))
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(tileSizePx) {
                detectTapGestures(
                    onDoubleTap = {
                        val nextZoom = (latestZoom + 1).coerceIn(4, 19)
                        if (nextZoom != latestZoom) {
                            currentZoom = nextZoom
                            latestOnZoomChanged(nextZoom)
                        }
                    }
                )
            }
            .pointerInput(tileSizePx) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    if (pan != Offset.Zero) {
                        autoFollow = false
                        val z = latestZoom.coerceIn(4, 19)
                        val cx = lonToPx(latestCenterLon, z, tileSizePx) - pan.x.toDouble()
                        val cy = latToPx(latestCenterLat, z, tileSizePx) - pan.y.toDouble()
                        centerLon = pxToLon(cx, z, tileSizePx)
                        centerLat = pxToLat(cy, z, tileSizePx)
                    }
                    if (abs(gestureZoom - 1f) > 0.01f) {
                        pinchAccum *= gestureZoom
                        if (pinchAccum >= 1.38f) {
                            pinchAccum = 1f
                            val nextZoom = (latestZoom + 1).coerceIn(4, 19)
                            if (nextZoom != latestZoom) {
                                currentZoom = nextZoom
                                latestOnZoomChanged(nextZoom)
                            }
                        } else if (pinchAccum <= 0.72f) {
                            pinchAccum = 1f
                            val nextZoom = (latestZoom - 1).coerceIn(4, 19)
                            if (nextZoom != latestZoom) {
                                currentZoom = nextZoom
                                latestOnZoomChanged(nextZoom)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read tileRevision so newly fetched tiles invalidate Canvas immediately
            val rev = tileRevision
            if (rev < 0) return@Canvas

            val w = size.width.toDouble()
            val h = size.height.toDouble()
            if (w <= 0.0 || h <= 0.0) return@Canvas

            // Subtle dark automotive reference grid visible beneath unloaded tiles
            val gridStepPx = 48.dp.toPx()
            val gridColor = Color(0x1494A3B8)
            var gx = 0f
            while (gx < size.width) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += gridStepPx
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += gridStepPx
            }

            val z = currentZoom.coerceIn(4, 19)
            val cx = lonToPx(centerLon, z, tileSizePx)
            val cy = latToPx(centerLat, z, tileSizePx)
            val topLeftX = cx - w / 2.0
            val topLeftY = cy - h / 2.0
            val drawTileSize = ceil(tileSizePx).toInt() + 1

            for (coord in visibleTiles) {
                val cached = NativeMapTileRepository.getCached(coord.cacheKey) ?: continue
                val left = (coord.tx * tileSizePx - topLeftX).roundToInt()
                val top = (coord.ty * tileSizePx - topLeftY).roundToInt()
                val applyNightFilter = styleMode == LiveMapStyleMode.NIGHT_TRAFFIC && cached.tier != 2
                drawImage(
                    image = cached.bitmap,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(drawTileSize, drawTileSize),
                    colorFilter = if (applyNightFilter) NIGHT_MAP_COLOR_FILTER else null
                )
            }

            // Gold vehicle position marker + heading arrow
            val carX = (lonToPx(safeLon, z, tileSizePx) - topLeftX).toFloat()
            val carY = (latToPx(safeLat, z, tileSizePx) - topLeftY).toFloat()
            val markerRadius = 16.dp.toPx()
            val haloRadius = 23.dp.toPx()

            drawCircle(
                color = Color(0x47E5B84B),
                radius = haloRadius,
                center = Offset(carX, carY)
            )
            drawCircle(
                color = Color(0xA6E5B84B),
                radius = haloRadius,
                center = Offset(carX, carY),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color(0xE00A0F18),
                radius = markerRadius,
                center = Offset(carX, carY)
            )
            drawCircle(
                color = Color(0xFFE5B84B),
                radius = markerRadius,
                center = Offset(carX, carY),
                style = Stroke(width = 2.2.dp.toPx())
            )
            rotate(degrees = safeBearing, pivot = Offset(carX, carY)) {
                val r = markerRadius * 0.68f
                val arrowPath = Path().apply {
                    moveTo(carX, carY - r)
                    lineTo(carX + r * 0.72f, carY + r * 0.78f)
                    lineTo(carX, carY + r * 0.32f)
                    lineTo(carX - r * 0.72f, carY + r * 0.78f)
                    close()
                }
                drawPath(path = arrowPath, color = Color(0xFFE5B84B))
                drawPath(
                    path = arrowPath,
                    color = Color.White,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        if (showStatusPill) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .minimumInteractiveComponentSize()
                    .testTag("live_map_retry_pill")
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xDB0A0F18))
                    .border(1.dp, Color(0x8CE5B84B), RoundedCornerShape(12.dp))
                    .clickable {
                        NativeMapTileRepository.clearAll()
                        activeProviderTier = 0
                        failedAttempts = 0
                        retryEpoch++
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusText,
                    color = Color(0xFFF8FAFC),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xA3080C14))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = attributionLabel,
                color = Color(0xB8FFFFFF),
                fontSize = 10.sp
            )
        }
    }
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
<meta name="referrer" content="no-referrer">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src https://mt0.google.com https://mt1.google.com https://mt2.google.com https://mt3.google.com https://server.arcgisonline.com https://a.basemaps.cartocdn.com https://b.basemaps.cartocdn.com https://c.basemaps.cartocdn.com https://d.basemaps.cartocdn.com https://tile.openstreetmap.org; connect-src 'none'; frame-src 'none'; object-src 'none';">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
</head>
<body data-lat="$latStr" data-lon="$lonStr" data-bearing="$bearingStr" data-zoom="$initialZoom" data-style="${initialStyle.id}">
<script>
(function() {
  var state = { lat: $latStr, lon: $lonStr, bearing: $bearingStr, zoom: $initialZoom, style: '${initialStyle.id}' };
  function tileUrl(x, y, z) {
    return 'https://mt0.google.com/vt/lyrs=m,traffic&hl=ar&x=' + x + '&y=' + y + '&z=' + z;
  }
  function fallbackUrl(x, y, z) {
    return 'https://a.basemaps.cartocdn.com/dark_all/' + z + '/' + x + '/' + y + '.png';
  }
  window.updateVehicle = function(lat, lon, bearing) { state.lat = lat; state.lon = lon; state.bearing = bearing; };
  window.setMapZoom = function(z) { state.zoom = z; };
  window.setMapStyleMode = function(mode) { state.style = mode; };
  window.recenterVehicle = function() {};
  window.retryMapTiles = function() { tileUrl(0, 0, state.zoom); fallbackUrl(0, 0, state.zoom); };
})();
</script>
</body>
</html>
""".trimIndent()
}
