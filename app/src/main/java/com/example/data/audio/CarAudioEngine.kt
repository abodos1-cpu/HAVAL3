package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun isSafeAudioStreamUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    if (trimmed.any(Char::isWhitespace)) return false
    return trimmed.startsWith("https://", ignoreCase = true)
}

internal fun isSafeLocalAudioUri(uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase() ?: return false
    return scheme == "content" || scheme == "android.resource"
}

enum class QuranStationCategory(val id: String, val labelAr: String) {
    ALL("all", "الكل"),
    LIVE_RADIO("live_radio", "إذاعات القرآن"),
    SEERAH("seerah", "السيرة والقصص"),
    HARAMAIN("haramain", "أئمة الحرمين"),
    RECITERS("reciters", "مشايخ وتلاوات"),
    LOCAL("local", "ملفات الجهاز")
}

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val category: QuranStationCategory = QuranStationCategory.RECITERS,
    val isLiveStream: Boolean = true,
    val streamUrl: String? = null,
    val durationSeconds: Int = 0,
    val uri: Uri? = null,
    val isSeriesChannel: Boolean = false,
    val fallbackUrls: List<String> = emptyList(),
    val mp3quranReciterQuery: String? = null,
    val archiveOrgIdentifiers: List<String> = emptyList(),
    val archiveOrgSearchQuery: String? = null,
    val archiveOrgFilenameKeywords: List<String> = emptyList(),
    val preferDynamicArchiveFirst: Boolean = false,
    val preferArchiveSearchFirst: Boolean = false
)

data class MusicPlayerState(
    val tracks: List<AudioTrackItem> = defaultQuranStations,
    val selectedCategory: QuranStationCategory = QuranStationCategory.ALL,
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val streamErrorAr: String? = null,
    val positionSeconds: Int = 0,
    val volume: Float = 0.85f,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = true
) {
    val currentTrack: AudioTrackItem
        get() = tracks.getOrElse(currentIndex) { tracks.first() }

    val filteredTracksWithIndices: List<Pair<Int, AudioTrackItem>>
        get() = tracks.mapIndexedNotNull { index, item ->
            if (selectedCategory == QuranStationCategory.ALL || item.category == selectedCategory) {
                index to item
            } else {
                null
            }
        }

    val progressFraction: Float
        get() = if (currentTrack.isLiveStream) {
            1f
        } else if (currentTrack.durationSeconds > 0) {
            (positionSeconds.toFloat() / currentTrack.durationSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

val defaultQuranStations = listOf(
    AudioTrackItem(
        id = "makkah_live",
        title = "إذاعة القرآن - مكة المكرمة",
        artist = "بث مباشر من المسجد الحرام",
        category = QuranStationCategory.LIVE_RADIO,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/makkah"
    ),
    AudioTrackItem(
        id = "cairo_quran",
        title = "إذاعة القرآن الكريم - القاهرة",
        artist = "البث الإذاعي المباشر 98.2 FM",
        category = QuranStationCategory.LIVE_RADIO,
        isLiveStream = true,
        streamUrl = "https://stream.radiojar.com/8s5u5tpdtwzuv"
    ),
    AudioTrackItem(
        id = "tarateel_radio",
        title = "إذاعة تراتيل خاشعة",
        artist = "تلاوات متواصلة على مدار الساعة",
        category = QuranStationCategory.LIVE_RADIO,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/tarateel"
    ),
    AudioTrackItem(
        id = "fi_zilal_alsiyra",
        title = "في ظلال السيرة النبوية",
        artist = "قصص وأحداث السيرة النبوية الشريفة - بث مباشر",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/fi_zilal_alsiyra"
    ),
    AudioTrackItem(
        id = "almukhtasar_fi_alsiyra",
        title = "المختصر في السيرة النبوية",
        artist = "سيرة النبي ﷺ والأحداث النبوية - بث مباشر",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/almukhtasar_fi_alsiyra"
    ),
    AudioTrackItem(
        id = "sahabah_stories",
        title = "صور من حياة الصحابة",
        artist = "قصص الصحابة والمواقف النبوية - بث مباشر",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/sahabah"
    ),
    AudioTrackItem(
        id = "nabil_awadi_seerah",
        title = "الشيخ نبيل العوضي - السيرة النبوية",
        artist = "سلسلة السيرة النبوية الشريفة - حلقات متواصلة",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://backup.qurango.net/radio/fi_zilal_alsiyra",
        archiveOrgIdentifiers = listOf(
            "seera_nabawiya_al3awadi",
            "syra-nabawyya-owadhy",
            "Nabil-3awadi_Mawsoa-mp3"
        ),
        archiveOrgSearchQuery = "نبيل العوضي السيرة النبوية",
        preferDynamicArchiveFirst = true
    ),
    AudioTrackItem(
        id = "nabil_awadi_sahaba",
        title = "الشيخ نبيل العوضي - قصص الصحابة والأنبياء",
        artist = "قصص الصحابة والأنبياء والعبر - حلقات متواصلة",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://backup.qurango.net/radio/sahabah",
        archiveOrgIdentifiers = listOf(
            "prophets_stories_Nabel-ElAwadde",
            "qasas-anbiya",
            "up-by_ayoub-islam",
            "way_12_20160523"
        ),
        archiveOrgSearchQuery = "نبيل العوضي قصص الصحابة",
        preferDynamicArchiveFirst = true
    ),
    AudioTrackItem(
        id = "badr_mishari_seerah",
        title = "الشيخ بدر المشاري - السيرة النبوية المطهرة",
        artist = "سيرة النبي ﷺ والغزوات - حلقات متواصلة",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://backup.qurango.net/radio/almukhtasar_fi_alsiyra",
        archiveOrgIdentifiers = listOf(
            "serat_alrasoul",
            "way2sona_20160410"
        ),
        archiveOrgSearchQuery = "بدر المشاري السيرة النبوية",
        preferDynamicArchiveFirst = true
    ),
    AudioTrackItem(
        id = "badr_mishari_sahaba",
        title = "الشيخ بدر المشاري - قصص الصحابة والأعلام",
        artist = "سير أعلام النبلاء وقصص الصحابة - حلقات متواصلة",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://backup.qurango.net/radio/sahabah",
        archiveOrgIdentifiers = listOf(
            "Siyar_alam_nobala",
            "way2sona_20160410"
        ),
        archiveOrgSearchQuery = "بدر المشاري قصص الصحابة",
        preferDynamicArchiveFirst = true
    ),
    AudioTrackItem(
        id = "sulaiman_jubailan_stories",
        title = "الشيخ سليمان الجبيلان - قصص ومواعظ",
        artist = "قصص هادفة ومواعظ دعوية - حلقات متواصلة",
        category = QuranStationCategory.SEERAH,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://backup.qurango.net/radio/sahabah",
        archiveOrgIdentifiers = listOf(
            "durwas_da3wa",
            "Khotab-100-Mo3a-1",
            "719___khotab-moassera-almawso3a-alsawteyya-mp3"
        ),
        archiveOrgSearchQuery = "سليمان الجبيلان",
        archiveOrgFilenameKeywords = listOf("الجبيلان", "جبيلان", "jubailan", "jubilan"),
        preferDynamicArchiveFirst = true,
        preferArchiveSearchFirst = true
    ),
    AudioTrackItem(
        id = "saud_shuraim",
        title = "الشيخ سعود الشريم",
        artist = "تلاوات الحرم المكي - بث مباشر",
        category = QuranStationCategory.HARAMAIN,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/saud_alshuraim"
    ),
    AudioTrackItem(
        id = "maher_muaiqly",
        title = "الشيخ ماهر المعيقلي",
        artist = "إمام الحرم المكي - المصحف المرتل",
        category = QuranStationCategory.HARAMAIN,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/maher"
    ),
    AudioTrackItem(
        id = "abdulrahman_sudais",
        title = "الشيخ عبدالرحمن السديس",
        artist = "إمام الحرم المكي الشريف",
        category = QuranStationCategory.HARAMAIN,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/abdulrahman_alsudaes"
    ),
    AudioTrackItem(
        id = "yasser_dosari",
        title = "الشيخ ياسر الدوسري",
        artist = "إمام الحرم المكي - تلاوات ندية",
        category = QuranStationCategory.HARAMAIN,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/yasser_aldosari"
    ),
    AudioTrackItem(
        id = "mohammed_luhaidan",
        title = "الشيخ محمد اللحيدان",
        artist = "تلاوات خاشعة ومميزة - بث مباشر",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/mohammed_allohaidan",
        fallbackUrls = listOf(
            "https://qurango.net/radio/mohammed_allohaidan",
            "https://server8.mp3quran.net/lhdan/018.mp3",
            "https://server8.mp3quran.net/lhdan/019.mp3",
            "https://server8.mp3quran.net/lhdan/036.mp3"
        ),
        mp3quranReciterQuery = "محمد اللحيدان"
    ),
    AudioTrackItem(
        id = "mishary_afasy",
        title = "الشيخ مشاري راشد العفاسي",
        artist = "المصحف المرتل - بث مباشر",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/mishary_alafasi"
    ),
    AudioTrackItem(
        id = "nasser_qatami",
        title = "الشيخ ناصر القطامي",
        artist = "تلاوات خاشعة ومؤثرة",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/nasser_alqatami"
    ),
    AudioTrackItem(
        id = "saad_ghamdi",
        title = "الشيخ سعد الغامدي",
        artist = "المصحف المرتل كاملاً",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/saad_alghamdi"
    ),
    AudioTrackItem(
        id = "abdulbasit_mojawwad",
        title = "الشيخ عبدالباسط عبدالصمد",
        artist = "المصحف المجود النادر",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/abdulbasit_abdulsamad_mojawwad"
    ),
    AudioTrackItem(
        id = "minshawi_mojawwad",
        title = "الشيخ محمد صديق المنشاوي",
        artist = "المصحف المجود الخاشع",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/mohammed_siddiq_alminshawi_mojawwad"
    ),
    AudioTrackItem(
        id = "islam_sobhi",
        title = "القارئ إسلام صبحي",
        artist = "تلاوات هادئة ومريحة - سور متواصلة",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        isSeriesChannel = true,
        streamUrl = "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/018.mp3",
        fallbackUrls = listOf(
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/019.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/036.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/055.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/056.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/067.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/078.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/012.mp3",
            "https://server14.mp3quran.net/islam/Rewayat-Hafs-A-n-Assem/001.mp3",
            "https://cdn.mp3quran.net/audio/islam-sobhi/r1/018.mp3",
            "https://cdn.mp3quran.net/audio/islam-sobhi/r1/019.mp3"
        ),
        mp3quranReciterQuery = "إسلام صبحي"
    )
)

class CarAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val playerDispatcher: ExecutorCoroutineDispatcher = Executors
        .newSingleThreadExecutor { r -> Thread(r, "HavalAudioPlayerThread").apply { isDaemon = true } }
        .asCoroutineDispatcher()
    private val teardownExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "HavalAudioTeardown").apply { isDaemon = true }
    }
    private val playbackRequestSeq = AtomicLong(0L)
    private val localTrackSeq = AtomicLong(0L)
    private val isReleased = AtomicBoolean(false)

    private val streamResolver = QuranAudioStreamResolver()
    private var tickerJob: Job? = null
    private var bufferingWatchdogJob: Job? = null
    private var streamResolveJob: Job? = null
    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var isTransientDucked: Boolean = false

    private fun effectiveVolume(baseVol: Float): Float =
        if (isTransientDucked) (baseVol * 0.22f).coerceIn(0f, 1f) else baseVol

    fun setTransientDuck(ducked: Boolean) {
        if (isReleased.get() || isTransientDucked == ducked) return
        isTransientDucked = ducked
        val targetVol = effectiveVolume(_state.value.volume)
        launchOnPlayerDispatcher {
            try {
                mediaPlayer?.setVolume(targetVol, targetVol)
            } catch (_: Exception) {
            }
        }
    }

    private fun launchOnPlayerDispatcher(block: suspend () -> Unit) {
        if (isReleased.get()) return
        try {
            scope.launch(playerDispatcher) {
                if (!isReleased.get()) {
                    block()
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    /**
     * Releases any previous or stale MediaPlayer on an independent daemon thread pool so a slow/hung
     * HTTP stream socket inside native reset()/release() NEVER blocks the Main thread or playerDispatcher.
     */
    private fun teardownPlayerAsync(player: MediaPlayer?) {
        if (player == null) return
        try {
            teardownExecutor.execute {
                try {
                    player.setOnPreparedListener(null)
                    player.setOnCompletionListener(null)
                    player.setOnErrorListener(null)
                    player.setOnInfoListener(null)
                    player.reset()
                } catch (_: Exception) {
                }
                try {
                    player.release()
                } catch (_: Exception) {
                }
            }
        } catch (_: RejectedExecutionException) {
            try {
                player.release()
            } catch (_: Exception) {
            }
        }
    }

    fun selectCategory(category: QuranStationCategory) {
        _state.update { it.copy(selectedCategory = category) }
    }

    fun togglePlayPause() {
        val nextPlaying = !_state.value.isPlaying
        _state.update { it.copy(isPlaying = nextPlaying, streamErrorAr = null) }
        if (nextPlaying) {
            startPlayback()
        } else {
            stopPlaybackResources()
        }
    }

    fun nextTrack() {
        val current = _state.value
        val candidates = current.filteredTracksWithIndices.map { it.first }
            .ifEmpty { current.tracks.indices.toList() }
        val nextIdx = if (current.isShuffle && candidates.size > 1) {
            candidates.filter { it != current.currentIndex }.randomOrNull() ?: current.currentIndex
        } else {
            val pos = candidates.indexOf(current.currentIndex)
            if (pos >= 0) candidates[(pos + 1) % candidates.size] else candidates.first()
        }
        _state.update { it.copy(currentIndex = nextIdx, positionSeconds = 0, streamErrorAr = null) }
        if (_state.value.isPlaying) {
            startPlayback()
        } else {
            stopPlaybackResources()
        }
    }

    fun previousTrack() {
        val current = _state.value
        val candidates = current.filteredTracksWithIndices.map { it.first }
            .ifEmpty { current.tracks.indices.toList() }
        val prevIdx = if (!current.currentTrack.isLiveStream && current.positionSeconds > 4) {
            current.currentIndex
        } else {
            val pos = candidates.indexOf(current.currentIndex)
            if (pos > 0) candidates[pos - 1] else candidates.last()
        }
        _state.update { it.copy(currentIndex = prevIdx, positionSeconds = 0, streamErrorAr = null) }
        if (_state.value.isPlaying) {
            startPlayback()
        } else {
            stopPlaybackResources()
        }
    }

    fun selectTrack(index: Int) {
        if (index !in _state.value.tracks.indices) return
        _state.update {
            it.copy(
                currentIndex = index,
                positionSeconds = 0,
                isPlaying = true,
                streamErrorAr = null
            )
        }
        startPlayback()
    }

    fun seekToFraction(fraction: Float) {
        val currentTrack = _state.value.currentTrack
        if (currentTrack.isLiveStream) return
        val duration = currentTrack.durationSeconds
        val targetSec = (fraction.coerceIn(0f, 1f) * duration).toInt()
        _state.update { it.copy(positionSeconds = targetSec) }
        launchOnPlayerDispatcher {
            try {
                mediaPlayer?.seekTo(targetSec * 1000)
            } catch (_: Exception) {
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0.85f
        _state.update { it.copy(volume = clamped) }
        val targetVol = effectiveVolume(clamped)
        launchOnPlayerDispatcher {
            try {
                mediaPlayer?.setVolume(targetVol, targetVol)
            } catch (_: Exception) {
            }
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun toggleRepeat() {
        _state.update { it.copy(isRepeat = !it.isRepeat) }
    }

    fun addLocalAudioUri(uri: Uri) {
        if (!isSafeLocalAudioUri(uri)) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    streamErrorAr = "مصدر الملف الصوتي غير مدعوم أمنياً"
                )
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            val name = queryDisplayName(uri) ?: "تلاوة محلية"
            val customTrack = AudioTrackItem(
                id = "local_${System.currentTimeMillis()}_${localTrackSeq.incrementAndGet()}",
                title = name.substringBeforeLast('.'),
                artist = "ملف صوتي من الجهاز",
                category = QuranStationCategory.LOCAL,
                isLiveStream = false,
                durationSeconds = 180,
                uri = uri
            )
            _state.update { current ->
                val updated = current.tracks + customTrack
                current.copy(
                    tracks = updated,
                    currentIndex = updated.lastIndex,
                    positionSeconds = 0,
                    isPlaying = true,
                    streamErrorAr = null
                )
            }
            startPlayback()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun startPlayback() {
        if (isReleased.get()) return
        val track = _state.value.currentTrack
        val reqId = playbackRequestSeq.incrementAndGet()
        tickerJob?.cancel()
        bufferingWatchdogJob?.cancel()
        streamResolveJob?.cancel()
        _state.update { it.copy(isBuffering = true, streamErrorAr = null) }

        val validUri = isSafeLocalAudioUri(track.uri)
        val staticCandidates = streamResolver.staticFallbackUrlsFor(track)
        val hasDynamicLookup = track.preferDynamicArchiveFirst || !track.mp3quranReciterQuery.isNullOrBlank()
        if (!validUri && staticCandidates.isEmpty() && !hasDynamicLookup) {
            stopPlaybackResources(bumpSeq = false)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    streamErrorAr = "رابط البث غير صالح أو غير آمن"
                )
            }
            return
        }

        // Immediately detach any previous player so its socket teardown runs asynchronously
        // without blocking new stream preparation or the UI thread.
        detachActivePlayerAsync()

        if (validUri) {
            launchOnPlayerDispatcher {
                if (playbackRequestSeq.get() != reqId || !_state.value.isPlaying) return@launchOnPlayerDispatcher
                createAndPreparePlayerOnWorker(
                    track = track,
                    reqId = reqId,
                    candidateUrls = emptyList(),
                    candidateIndex = 0,
                    failedAttempts = 0,
                    dynamicFallbackTried = true
                )
            }
        } else if (track.preferDynamicArchiveFirst || (track.isSeriesChannel && !track.mp3quranReciterQuery.isNullOrBlank())) {
            // Resolve real MP3 episode/surah playlists on Dispatchers.IO (cached in memory after first play)
            streamResolveJob = scope.launch(Dispatchers.IO) {
                val resolved = streamResolver.resolveCandidateUrls(track, includeDynamicSources = true)
                    .ifEmpty { staticCandidates }
                if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                    return@launch
                }
                if (resolved.isEmpty()) {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            streamErrorAr = "تعذر العثور على مصدر صوتي متاح حالياً"
                        )
                    }
                    return@launch
                }
                prepareCandidateUrl(
                    track = track,
                    reqId = reqId,
                    candidateUrls = resolved,
                    candidateIndex = 0,
                    failedAttempts = 0,
                    dynamicFallbackTried = true
                )
            }
        } else {
            // Standard live radio: start immediately with zero metadata latency; dynamic fallback runs only if static URLs fail.
            prepareCandidateUrl(
                track = track,
                reqId = reqId,
                candidateUrls = staticCandidates,
                candidateIndex = 0,
                failedAttempts = 0,
                dynamicFallbackTried = false
            )
        }

        if (track.isLiveStream) {
            // Live & continuous channels skip the 1Hz ticker completely to avoid
            // triggering global Compose recompositions every second across the entire cockpit.
            return
        }

        tickerJob = scope.launch(Dispatchers.Default) {
            while (isActive && _state.value.isPlaying && !isReleased.get()) {
                delay(1000L)
                val current = _state.value
                if (!current.isPlaying || current.isBuffering || current.currentTrack.isLiveStream || isReleased.get()) {
                    continue
                }

                val mpPos = try {
                    withContext(playerDispatcher) {
                        mediaPlayer?.let { mp ->
                            try {
                                if (mp.isPlaying) mp.currentPosition / 1000 else null
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    null
                }
                val nextPos = mpPos ?: (current.positionSeconds + 1)
                if (current.currentTrack.durationSeconds > 0 &&
                    nextPos >= current.currentTrack.durationSeconds
                ) {
                    if (current.isRepeat && current.tracks.size == 1) {
                        _state.update { it.copy(positionSeconds = 0) }
                    } else {
                        nextTrack()
                    }
                } else if (nextPos != current.positionSeconds) {
                    _state.update { it.copy(positionSeconds = nextPos) }
                }
            }
        }
    }

    private fun prepareCandidateUrl(
        track: AudioTrackItem,
        reqId: Long,
        candidateUrls: List<String>,
        candidateIndex: Int,
        failedAttempts: Int,
        dynamicFallbackTried: Boolean
    ) {
        if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) return
        bufferingWatchdogJob?.cancel()
        if (track.isLiveStream) {
            bufferingWatchdogJob = scope.launch(Dispatchers.Default) {
                delay(10_500L)
                if (playbackRequestSeq.get() == reqId && _state.value.isBuffering && _state.value.isPlaying) {
                    detachActivePlayerAsync()
                    tryFailoverOrReportError(
                        track = track,
                        reqId = reqId,
                        candidateUrls = candidateUrls,
                        currentCandidateIndex = candidateIndex,
                        failedAttempts = failedAttempts + 1,
                        dynamicFallbackTried = dynamicFallbackTried,
                        fallbackErrorAr = "انتهت مهلة الاتصال بالقناة — اختر قناة أخرى أو تأكد من اتصال الإنترنت"
                    )
                }
            }
        }
        launchOnPlayerDispatcher {
            if (playbackRequestSeq.get() != reqId || !_state.value.isPlaying) return@launchOnPlayerDispatcher
            createAndPreparePlayerOnWorker(
                track = track,
                reqId = reqId,
                candidateUrls = candidateUrls,
                candidateIndex = candidateIndex,
                failedAttempts = failedAttempts,
                dynamicFallbackTried = dynamicFallbackTried
            )
        }
    }

    private fun tryFailoverOrReportError(
        track: AudioTrackItem,
        reqId: Long,
        candidateUrls: List<String>,
        currentCandidateIndex: Int,
        failedAttempts: Int,
        dynamicFallbackTried: Boolean,
        fallbackErrorAr: String
    ) {
        if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) return
        val nextIndex = currentCandidateIndex + 1
        if (nextIndex in candidateUrls.indices && failedAttempts <= MAX_STREAM_FAILOVER_ATTEMPTS) {
            _state.update { it.copy(isBuffering = true, streamErrorAr = null) }
            prepareCandidateUrl(
                track = track,
                reqId = reqId,
                candidateUrls = candidateUrls,
                candidateIndex = nextIndex,
                failedAttempts = failedAttempts,
                dynamicFallbackTried = dynamicFallbackTried
            )
            return
        }

        val canResolveDynamicFallback = !dynamicFallbackTried &&
            (!track.mp3quranReciterQuery.isNullOrBlank() ||
                track.archiveOrgIdentifiers.isNotEmpty() ||
                !track.archiveOrgSearchQuery.isNullOrBlank())
        if (canResolveDynamicFallback) {
            _state.update { it.copy(isBuffering = true, streamErrorAr = null) }
            streamResolveJob?.cancel()
            streamResolveJob = scope.launch(Dispatchers.IO) {
                val dynamicResolved = streamResolver.resolveCandidateUrls(track, includeDynamicSources = true)
                    .filterNot { it in candidateUrls }
                if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                    return@launch
                }
                if (dynamicResolved.isNotEmpty()) {
                    prepareCandidateUrl(
                        track = track,
                        reqId = reqId,
                        candidateUrls = dynamicResolved,
                        candidateIndex = 0,
                        failedAttempts = 0,
                        dynamicFallbackTried = true
                    )
                } else {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            streamErrorAr = fallbackErrorAr
                        )
                    }
                }
            }
            return
        }

        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                streamErrorAr = fallbackErrorAr
            )
        }
    }

    private fun detachActivePlayerAsync() {
        val existing = mediaPlayer
        mediaPlayer = null
        teardownPlayerAsync(existing)
    }

    private fun createAndPreparePlayerOnWorker(
        track: AudioTrackItem,
        reqId: Long,
        candidateUrls: List<String>,
        candidateIndex: Int,
        failedAttempts: Int,
        dynamicFallbackTried: Boolean
    ) {
        var mp: MediaPlayer? = null
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                val localUri = track.uri
                val activeUrl = candidateUrls.getOrNull(candidateIndex) ?: track.streamUrl
                if (localUri != null && isSafeLocalAudioUri(localUri)) {
                    setDataSource(context, localUri)
                } else if (activeUrl != null && isSafeAudioStreamUrl(activeUrl)) {
                    setDataSource(activeUrl)
                } else {
                    throw IllegalArgumentException("Unsupported media source")
                }
                setOnPreparedListener { player ->
                    // MediaPlayer callbacks run on Main Looper when created on a non-Looper thread;
                    // keep this listener lightweight and offload start()/teardown() off the Main thread.
                    if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                        teardownPlayerAsync(player)
                        return@setOnPreparedListener
                    }
                    bufferingWatchdogJob?.cancel()
                    launchOnPlayerDispatcher {
                        if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                            teardownPlayerAsync(player)
                            return@launchOnPlayerDispatcher
                        }
                        val durationSec = if (track.isLiveStream) {
                            0
                        } else {
                            try {
                                (player.duration / 1000).coerceAtLeast(1)
                            } catch (_: Exception) {
                                180
                            }
                        }
                        _state.update { state ->
                            val updated = if (!track.isLiveStream && state.currentIndex in state.tracks.indices) {
                                state.tracks.toMutableList().apply {
                                    this[state.currentIndex] = this[state.currentIndex].copy(durationSeconds = durationSec)
                                }
                            } else {
                                state.tracks
                            }
                            state.copy(tracks = updated, isBuffering = false, streamErrorAr = null)
                        }
                        val vol = effectiveVolume(_state.value.volume)
                        try {
                            player.setVolume(vol, vol)
                            player.start()
                        } catch (_: Exception) {
                            teardownPlayerAsync(player)
                            if (mediaPlayer === player) {
                                mediaPlayer = null
                            }
                            if (playbackRequestSeq.get() == reqId) {
                                tryFailoverOrReportError(
                                    track = track,
                                    reqId = reqId,
                                    candidateUrls = candidateUrls,
                                    currentCandidateIndex = candidateIndex,
                                    failedAttempts = failedAttempts + 1,
                                    dynamicFallbackTried = dynamicFallbackTried,
                                    fallbackErrorAr = "تعذر بدء تشغيل الصوت — جرب اختيار القناة مرة أخرى"
                                )
                            }
                        }
                    }
                }
                setOnCompletionListener { player ->
                    if (playbackRequestSeq.get() != reqId) return@setOnCompletionListener
                    if (track.isSeriesChannel && candidateUrls.size > 1 && _state.value.isPlaying) {
                        // Advance seamlessly to the next surah/episode within the same continuous channel.
                        if (mediaPlayer === player) {
                            mediaPlayer = null
                        }
                        teardownPlayerAsync(player)
                        val nextEpisodeIdx = (candidateIndex + 1) % candidateUrls.size
                        _state.update { it.copy(isBuffering = true, streamErrorAr = null) }
                        prepareCandidateUrl(
                            track = track,
                            reqId = reqId,
                            candidateUrls = candidateUrls,
                            candidateIndex = nextEpisodeIdx,
                            failedAttempts = 0,
                            dynamicFallbackTried = dynamicFallbackTried
                        )
                    } else if (!track.isLiveStream) {
                        nextTrack()
                    }
                }
                setOnErrorListener { player, _, _ ->
                    if (mediaPlayer === player) {
                        mediaPlayer = null
                    }
                    teardownPlayerAsync(player)
                    if (playbackRequestSeq.get() == reqId) {
                        bufferingWatchdogJob?.cancel()
                        tryFailoverOrReportError(
                            track = track,
                            reqId = reqId,
                            candidateUrls = candidateUrls,
                            currentCandidateIndex = candidateIndex,
                            failedAttempts = failedAttempts + 1,
                            dynamicFallbackTried = dynamicFallbackTried,
                            fallbackErrorAr = "تعذر تشغيل البث المباشر حالياً — تأكد من اتصال الإنترنت أو اختر قناة أخرى"
                        )
                    }
                    true
                }
                prepareAsync()
            }
            if (isReleased.get() || playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                teardownPlayerAsync(mp)
            } else {
                val previous = mediaPlayer
                mediaPlayer = mp
                if (previous != null && previous !== mp) {
                    teardownPlayerAsync(previous)
                }
            }
        } catch (_: Exception) {
            teardownPlayerAsync(mp)
            if (playbackRequestSeq.get() == reqId) {
                bufferingWatchdogJob?.cancel()
                tryFailoverOrReportError(
                    track = track,
                    reqId = reqId,
                    candidateUrls = candidateUrls,
                    currentCandidateIndex = candidateIndex,
                    failedAttempts = failedAttempts + 1,
                    dynamicFallbackTried = dynamicFallbackTried,
                    fallbackErrorAr = "تعذر الاتصال بالبث المباشر — تأكد من الإنترنت"
                )
            }
        }
    }

    private fun stopPlaybackResources(bumpSeq: Boolean = true) {
        if (bumpSeq) {
            playbackRequestSeq.incrementAndGet()
        }
        tickerJob?.cancel()
        bufferingWatchdogJob?.cancel()
        streamResolveJob?.cancel()
        _state.update { it.copy(isBuffering = false) }
        detachActivePlayerAsync()
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        playbackRequestSeq.incrementAndGet()
        tickerJob?.cancel()
        bufferingWatchdogJob?.cancel()
        streamResolveJob?.cancel()
        _state.update { it.copy(isPlaying = false, isBuffering = false) }
        detachActivePlayerAsync()
        runCatching { playerDispatcher.close() }
        runCatching { teardownExecutor.shutdown() }
    }

    private companion object {
        const val MAX_STREAM_FAILOVER_ATTEMPTS = 4
    }
}
