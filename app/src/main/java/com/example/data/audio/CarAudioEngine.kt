package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val baseFreqHz: Double,
    val chordFreqHz: Double,
    val uri: Uri? = null
)

data class MusicPlayerState(
    val tracks: List<AudioTrackItem> = defaultTracks,
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionSeconds: Int = 0,
    val volume: Float = 0.72f,
    val isShuffle: Boolean = false,
    val isRepeat: Boolean = true,
    val isAudioOutputEnabled: Boolean = true
) {
    val currentTrack: AudioTrackItem
        get() = tracks.getOrElse(currentIndex) { tracks.first() }

    val progressFraction: Float
        get() = if (currentTrack.durationSeconds > 0) {
            (positionSeconds.toFloat() / currentTrack.durationSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

private val defaultTracks = listOf(
    AudioTrackItem(
        id = "night_desert",
        title = "طريق الصحراء الليلي",
        artist = "Haval H9 Ambient",
        durationSeconds = 215,
        baseFreqHz = 110.0,
        chordFreqHz = 164.81
    ),
    AudioTrackItem(
        id = "calm_highway",
        title = "نسيم الخط السريع",
        artist = "Midnight Cruise",
        durationSeconds = 198,
        baseFreqHz = 130.81,
        chordFreqHz = 196.00
    ),
    AudioTrackItem(
        id = "golden_horizon",
        title = "أفق ذهبي",
        artist = "Deep Chill Drive",
        durationSeconds = 244,
        baseFreqHz = 98.0,
        chordFreqHz = 146.83
    ),
    AudioTrackItem(
        id = "city_lights",
        title = "أضواء المدينة الهادئة",
        artist = "Lounge Cockpit",
        durationSeconds = 186,
        baseFreqHz = 146.83,
        chordFreqHz = 220.0
    )
)

class CarAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var synthJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null

    fun togglePlayPause() {
        val nextPlaying = !_state.value.isPlaying
        _state.update { it.copy(isPlaying = nextPlaying) }
        if (nextPlaying) {
            startPlayback()
        } else {
            stopPlaybackResources()
        }
    }

    fun nextTrack() {
        val current = _state.value
        val nextIdx = if (current.isShuffle && current.tracks.size > 1) {
            val candidates = current.tracks.indices.filter { it != current.currentIndex }
            candidates.random()
        } else {
            (current.currentIndex + 1) % current.tracks.size
        }
        _state.update { it.copy(currentIndex = nextIdx, positionSeconds = 0) }
        if (_state.value.isPlaying) {
            stopPlaybackResources()
            startPlayback()
        }
    }

    fun previousTrack() {
        val current = _state.value
        val prevIdx = if (current.positionSeconds > 4) {
            current.currentIndex
        } else {
            if (current.currentIndex - 1 < 0) current.tracks.lastIndex else current.currentIndex - 1
        }
        _state.update { it.copy(currentIndex = prevIdx, positionSeconds = 0) }
        if (_state.value.isPlaying) {
            stopPlaybackResources()
            startPlayback()
        }
    }

    fun selectTrack(index: Int) {
        if (index !in _state.value.tracks.indices) return
        _state.update { it.copy(currentIndex = index, positionSeconds = 0, isPlaying = true) }
        stopPlaybackResources()
        startPlayback()
    }

    fun seekToFraction(fraction: Float) {
        val duration = _state.value.currentTrack.durationSeconds
        val targetSec = (fraction.coerceIn(0f, 1f) * duration).toInt()
        _state.update { it.copy(positionSeconds = targetSec) }
        try {
            mediaPlayer?.seekTo(targetSec * 1000)
        } catch (_: Exception) {
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        try {
            mediaPlayer?.setVolume(clamped, clamped)
            audioTrack?.setVolume(clamped * 0.25f)
        } catch (_: Exception) {
        }
    }

    fun toggleShuffle() {
        _state.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun toggleRepeat() {
        _state.update { it.copy(isRepeat = !it.isRepeat) }
    }

    fun addLocalAudioUri(uri: Uri) {
        val name = queryDisplayName(uri) ?: "ملف صوتي محلي"
        val customTrack = AudioTrackItem(
            id = "local_${System.currentTimeMillis()}",
            title = name.substringBeforeLast('.'),
            artist = "ملف من الجهاز",
            durationSeconds = 180,
            baseFreqHz = 110.0,
            chordFreqHz = 164.81,
            uri = uri
        )
        _state.update { current ->
            val updated = current.tracks + customTrack
            current.copy(
                tracks = updated,
                currentIndex = updated.lastIndex,
                positionSeconds = 0,
                isPlaying = true
            )
        }
        stopPlaybackResources()
        startPlayback()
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
        tickerJob?.cancel()

        if (track.uri != null) {
            startMediaPlayer(track)
        } else if (_state.value.isAudioOutputEnabled) {
            startAmbientSynth(track)
        }

        tickerJob = scope.launch {
            while (isActive && _state.value.isPlaying) {
                delay(1000L)
                val current = _state.value
                val mpPos = mediaPlayer?.let { mp ->
                    try {
                        if (mp.isPlaying) mp.currentPosition / 1000 else null
                    } catch (_: Exception) {
                        null
                    }
                }
                val nextPos = mpPos ?: (current.positionSeconds + 1)
                if (nextPos >= current.currentTrack.durationSeconds) {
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

    private fun startMediaPlayer(track: AudioTrackItem) {
        try {
            val uri = track.uri ?: return
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(context, uri)
                prepare()
                val durationSec = (duration / 1000).coerceAtLeast(1)
                _state.update { state ->
                    val updated = state.tracks.toMutableList()
                    if (state.currentIndex in updated.indices) {
                        updated[state.currentIndex] = updated[state.currentIndex].copy(durationSeconds = durationSec)
                    }
                    state.copy(tracks = updated)
                }
                val vol = _state.value.volume
                setVolume(vol, vol)
                start()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            startAmbientSynth(track)
        }
    }

    private fun startAmbientSynth(track: AudioTrackItem) {
        synthJob?.cancel()
        synthJob = scope.launch(Dispatchers.IO) {
            try {
                val sampleRate = 22050
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val at = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = at
                at.setVolume(_state.value.volume * 0.22f)
                at.play()

                val buffer = ShortArray(1024)
                var sampleIndex = 0L
                val f1 = track.baseFreqHz
                val f2 = track.chordFreqHz
                while (isActive && _state.value.isPlaying) {
                    for (i in buffer.indices) {
                        val t = (sampleIndex + i).toDouble() / sampleRate.toDouble()
                        val lfo = 0.5 + 0.5 * sin(2.0 * PI * 0.18 * t)
                        val wave = (sin(2.0 * PI * f1 * t) * 0.55 +
                            sin(2.0 * PI * f2 * t) * 0.35 +
                            sin(2.0 * PI * (f2 * 1.5) * t) * 0.10 * lfo)
                        buffer[i] = (wave * 3200.0).toInt().toShort()
                    }
                    sampleIndex += buffer.size
                    at.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // Gracefully degrade if audio hardware is unavailable in headless environments
            }
        }
    }

    private fun stopPlaybackResources() {
        tickerJob?.cancel()
        synthJob?.cancel()
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }

    fun release() {
        stopPlaybackResources()
    }
}
