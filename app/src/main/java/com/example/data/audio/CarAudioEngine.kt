package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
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
    val uri: Uri? = null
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
        artist = "تلاوات هادئة ومريحة",
        category = QuranStationCategory.RECITERS,
        isLiveStream = true,
        streamUrl = "https://backup.qurango.net/radio/islam_sobhi"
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
    private val playbackRequestSeq = AtomicLong(0L)

    private var tickerJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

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
        scope.launch(playerDispatcher) {
            try {
                mediaPlayer?.seekTo(targetSec * 1000)
            } catch (_: Exception) {
            }
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        scope.launch(playerDispatcher) {
            try {
                mediaPlayer?.setVolume(clamped, clamped)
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
        scope.launch(Dispatchers.IO) {
            val name = queryDisplayName(uri) ?: "تلاوة محلية"
            val customTrack = AudioTrackItem(
                id = "local_${System.currentTimeMillis()}",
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
        val track = _state.value.currentTrack
        val reqId = playbackRequestSeq.incrementAndGet()
        tickerJob?.cancel()
        _state.update { it.copy(isBuffering = true, streamErrorAr = null) }

        if (track.uri == null && track.streamUrl.isNullOrBlank()) {
            stopPlaybackResources(bumpSeq = false)
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    streamErrorAr = "لا يوجد رابط بث متاح لهذه القناة"
                )
            }
            return
        }

        // All MediaPlayer teardown and setup runs off the Main Thread on playerDispatcher
        scope.launch(playerDispatcher) {
            releasePlayerOnWorker()
            if (playbackRequestSeq.get() != reqId || !_state.value.isPlaying) return@launch
            createAndPreparePlayerOnWorker(track, reqId)
        }

        tickerJob = scope.launch {
            while (isActive && _state.value.isPlaying) {
                delay(1000L)
                val current = _state.value
                if (!current.isPlaying || current.isBuffering) continue

                val mpPos = withContext(playerDispatcher) {
                    mediaPlayer?.let { mp ->
                        try {
                            if (mp.isPlaying) mp.currentPosition / 1000 else null
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                val nextPos = mpPos ?: (current.positionSeconds + 1)
                if (!current.currentTrack.isLiveStream &&
                    current.currentTrack.durationSeconds > 0 &&
                    nextPos >= current.currentTrack.durationSeconds
                ) {
                    if (current.isRepeat && current.tracks.size == 1) {
                        _state.update { it.copy(positionSeconds = 0) }
                    } else {
                        nextTrack()
                    }
                } else {
                    _state.update { it.copy(positionSeconds = nextPos) }
                }
            }
        }
    }

    private fun releasePlayerOnWorker() {
        val existing = mediaPlayer
        mediaPlayer = null
        if (existing != null) {
            try {
                existing.setOnPreparedListener(null)
                existing.setOnCompletionListener(null)
                existing.setOnErrorListener(null)
                existing.reset()
            } catch (_: Exception) {
            }
            try {
                existing.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun createAndPreparePlayerOnWorker(track: AudioTrackItem, reqId: Long) {
        var mp: MediaPlayer? = null
        try {
            mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                if (track.uri != null) {
                    setDataSource(context, track.uri)
                } else if (!track.streamUrl.isNullOrBlank()) {
                    setDataSource(track.streamUrl)
                }
                setOnPreparedListener { player ->
                    if (playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                        scope.launch(playerDispatcher) {
                            try {
                                player.reset()
                            } catch (_: Exception) {
                            }
                            try {
                                player.release()
                            } catch (_: Exception) {
                            }
                        }
                        return@setOnPreparedListener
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
                        val updated = state.tracks.toMutableList()
                        if (!track.isLiveStream && state.currentIndex in updated.indices) {
                            updated[state.currentIndex] = updated[state.currentIndex].copy(durationSeconds = durationSec)
                        }
                        state.copy(tracks = updated, isBuffering = false, streamErrorAr = null)
                    }
                    val vol = _state.value.volume
                    try {
                        player.setVolume(vol, vol)
                        player.start()
                    } catch (_: Exception) {
                    }
                }
                setOnCompletionListener {
                    if (playbackRequestSeq.get() == reqId && !track.isLiveStream) {
                        nextTrack()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (playbackRequestSeq.get() == reqId) {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                streamErrorAr = "تعذر تشغيل البث المباشر حالياً — تأكد من اتصال الإنترنت أو اختر ملفاً محلياً"
                            )
                        }
                    }
                    true
                }
                prepareAsync()
            }
            if (playbackRequestSeq.get() != reqId || !_state.value.isPlaying) {
                try {
                    mp.reset()
                } catch (_: Exception) {
                }
                try {
                    mp.release()
                } catch (_: Exception) {
                }
            } else {
                mediaPlayer = mp
            }
        } catch (_: Exception) {
            try {
                mp?.release()
            } catch (_: Exception) {
            }
            if (playbackRequestSeq.get() == reqId) {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        streamErrorAr = "تعذر الاتصال بالبث المباشر — تأكد من الإنترنت"
                    )
                }
            }
        }
    }

    private fun stopPlaybackResources(bumpSeq: Boolean = true) {
        if (bumpSeq) {
            playbackRequestSeq.incrementAndGet()
        }
        tickerJob?.cancel()
        _state.update { it.copy(isBuffering = false) }
        scope.launch(playerDispatcher) {
            releasePlayerOnWorker()
        }
    }

    fun release() {
        stopPlaybackResources()
        scope.launch(playerDispatcher) {
            releasePlayerOnWorker()
            playerDispatcher.close()
        }
    }
}
