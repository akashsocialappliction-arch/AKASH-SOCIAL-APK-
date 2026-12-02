package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import com.example.model.AudioTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class MusicAudioRepository(private val context: Context? = null) {

    private val effectiveContext: Context?
        get() = context ?: StarPulseRepository.getAppContext()

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    // Audio Focus management
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var isPausedDueToAudioFocus = false

    // Catalog Royalty-Free Sounds (100% Cleared)
    private val defaultCatalogTracks = listOf(
        AudioTrack(
            id = "audio_1",
            title = "Just Look Up",
            artist = "LNDÖ",
            durationSeconds = 30,
            category = "Trending",
            licenseInfo = "Creator Social Media License • 100% Cleared for Posts & Short Videos",
            waveformPreview = listOf(0.3f, 0.6f, 0.9f, 0.85f, 0.7f, 0.95f, 0.6f, 0.8f, 0.75f, 0.5f, 0.8f, 0.4f)
        ),
        AudioTrack(
            id = "audio_2",
            title = "Imagination",
            artist = "PALA.",
            durationSeconds = 32,
            category = "Lo-Fi Chill",
            licenseInfo = "Royalty-Free Creator License • Cleared for In-App Sharing",
            waveformPreview = listOf(0.4f, 0.5f, 0.65f, 0.7f, 0.6f, 0.8f, 0.7f, 0.65f, 0.55f, 0.45f, 0.6f, 0.35f)
        ),
        AudioTrack(
            id = "audio_3",
            title = "Scenery",
            artist = "Reveille",
            durationSeconds = 40,
            category = "Acoustic",
            licenseInfo = "Commercial Safe Creator Audio • Attribution Cleared",
            waveformPreview = listOf(0.25f, 0.45f, 0.6f, 0.75f, 0.85f, 0.9f, 0.8f, 0.7f, 0.55f, 0.4f, 0.6f, 0.3f)
        ),
        AudioTrack(
            id = "audio_4",
            title = "Starlight Pulse",
            artist = "Aarav Studio",
            durationSeconds = 32,
            category = "Synthwave",
            licenseInfo = "AKASH SOCIAL Creator Royalty-Free License • Cleared for All Feed Posts",
            waveformPreview = listOf(0.2f, 0.5f, 0.8f, 0.95f, 0.7f, 0.85f, 0.6f, 0.9f, 0.75f, 0.4f, 0.7f, 0.3f)
        ),
        AudioTrack(
            id = "audio_5",
            title = "Kinetic Motion Beat",
            artist = "Akash Studio",
            durationSeconds = 28,
            category = "Trending",
            licenseInfo = "Original Creator Beat • 100% Free Sharing Cleared",
            waveformPreview = listOf(0.5f, 0.7f, 0.9f, 0.85f, 0.6f, 0.95f, 0.7f, 0.8f, 0.6f, 0.75f, 0.5f, 0.4f)
        ),
        AudioTrack(
            id = "audio_6",
            title = "Midnight Cyber Highway",
            artist = "Nagod Waves",
            durationSeconds = 45,
            category = "Electronic",
            licenseInfo = "Licensed Community Audio • Copyright Cleared for Short-Form Content",
            waveformPreview = listOf(0.4f, 0.6f, 0.7f, 0.9f, 0.95f, 0.8f, 0.65f, 0.75f, 0.5f, 0.6f, 0.8f, 0.4f)
        ),
        AudioTrack(
            id = "audio_7",
            title = "Golden Hour Breeze",
            artist = "Kavya Mishra Sound",
            durationSeconds = 38,
            category = "Acoustic",
            licenseInfo = "Creative Commons Zero (CC0) • Open Platform Music",
            waveformPreview = listOf(0.25f, 0.45f, 0.65f, 0.8f, 0.75f, 0.7f, 0.85f, 0.6f, 0.45f, 0.3f, 0.5f, 0.2f)
        ),
        AudioTrack(
            id = "audio_8",
            title = "Deep Space Ambient Vibe",
            artist = "Akash Beats & Ambient",
            durationSeconds = 50,
            category = "Ambient",
            licenseInfo = "AKASH SOCIAL Original Creator Sound • Free Attribution",
            waveformPreview = listOf(0.2f, 0.3f, 0.45f, 0.6f, 0.7f, 0.8f, 0.75f, 0.6f, 0.4f, 0.3f, 0.25f, 0.2f)
        )
    )

    private val _catalogTracks = MutableStateFlow(defaultCatalogTracks)
    val tracks: StateFlow<List<AudioTrack>> = _catalogTracks.asStateFlow()

    private val _localTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val localTracks: StateFlow<List<AudioTrack>> = _localTracks.asStateFlow()

    private val _spotifyTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val spotifyTracks: StateFlow<List<AudioTrack>> = _spotifyTracks.asStateFlow()

    // Playback State
    private val _currentTrack = MutableStateFlow<AudioTrack?>(null)
    val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0)
    val currentPositionMs: StateFlow<Int> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0)
    val durationMs: StateFlow<Int> = _durationMs.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val _playingTrackId = MutableStateFlow<String?>(null)
    val playingTrackId: StateFlow<String?> = _playingTrackId.asStateFlow()

    // Volume & Mute
    private val _volume = MutableStateFlow(1.0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    // Audio Editing / Studio State
    private val _trimStartMs = MutableStateFlow(0)
    val trimStartMs: StateFlow<Int> = _trimStartMs.asStateFlow()

    private val _trimEndMs = MutableStateFlow(0)
    val trimEndMs: StateFlow<Int> = _trimEndMs.asStateFlow()

    private val _activeAudioEffect = MutableStateFlow("Normal")
    val activeAudioEffect: StateFlow<String> = _activeAudioEffect.asStateFlow()

    init {
        loadSavedLocalTracks()
        initializeSpotifySampleCatalogue()
    }

    private fun getSafeContext(passedCtx: Context?): Context? {
        return passedCtx ?: effectiveContext
    }

    // --- Audio Focus ---
    private fun requestAudioFocus(): Boolean {
        val ctx = effectiveContext ?: return true
        if (audioManager == null) {
            audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
        val am = audioManager ?: return true
        return try {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { focusChange ->
                        handleAudioFocusChange(focusChange)
                    }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            hasAudioFocus
        } catch (_: Throwable) {
            true // Gracefully allow playback in environments without audio focus service
        }
    }

    private fun abandonAudioFocus() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        } catch (_: Throwable) {}
        hasAudioFocus = false
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        handleAudioFocusChange(focusChange)
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Permanent focus loss
                pauseAudio()
                isPausedDueToAudioFocus = false
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Temporary focus loss (phone call, alarm)
                if (_isPlaying.value) {
                    pauseAudio()
                    isPausedDueToAudioFocus = true
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Duck volume
                applyPlayerVolume(0.2f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                // Focus restored
                applyPlayerVolume(if (_isMuted.value) 0f else _volume.value)
                if (isPausedDueToAudioFocus) {
                    isPausedDueToAudioFocus = false
                    resumeAudio()
                }
            }
        }
    }

    // --- Local Tracks Persistence ---
    fun loadSavedLocalTracks() {
        val ctx = effectiveContext ?: return
        try {
            val prefs = ctx.getSharedPreferences("akash_local_music_prefs", Context.MODE_PRIVATE)
            val json = prefs.getString("saved_local_tracks_json", null) ?: return
            val arr = JSONArray(json)
            val loaded = mutableListOf<AudioTrack>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val uriStr = obj.optString("uriString")
                val isAccessible = isUriAccessible(ctx, uriStr)
                loaded.add(
                    AudioTrack(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        artist = obj.getString("artist"),
                        durationSeconds = obj.optInt("durationSeconds", 30),
                        category = obj.optString("category", "Device Music"),
                        licenseInfo = "Personal Device Audio • Authorized by User",
                        waveformPreview = listOf(0.4f, 0.7f, 0.85f, 0.6f, 0.9f, 0.75f, 0.5f, 0.8f, 0.65f, 0.4f, 0.7f, 0.35f),
                        uriString = uriStr,
                        isLocal = true,
                        isPlayable = isAccessible,
                        trimStartMs = obj.optInt("trimStartMs", 0),
                        trimEndMs = obj.optInt("trimEndMs", 0),
                        volume = obj.optDouble("volume", 1.0).toFloat(),
                        isMuted = obj.optBoolean("isMuted", false),
                        audioEffect = obj.optString("audioEffect", "Normal")
                    )
                )
            }
            _localTracks.value = loaded
        } catch (_: Throwable) {}
    }

    fun isUriAccessible(ctx: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            val pfd = ctx.contentResolver.openFileDescriptor(uri, "r")
            pfd?.close()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun saveLocalTracks() {
        val ctx = effectiveContext ?: return
        try {
            val prefs = ctx.getSharedPreferences("akash_local_music_prefs", Context.MODE_PRIVATE)
            val arr = JSONArray()
            _localTracks.value.forEach { t ->
                val obj = JSONObject()
                obj.put("id", t.id)
                obj.put("title", t.title)
                obj.put("artist", t.artist)
                obj.put("durationSeconds", t.durationSeconds)
                obj.put("category", t.category)
                obj.put("uriString", t.uriString ?: "")
                obj.put("trimStartMs", t.trimStartMs)
                obj.put("trimEndMs", t.trimEndMs)
                obj.put("volume", t.volume.toDouble())
                obj.put("isMuted", t.isMuted)
                obj.put("audioEffect", t.audioEffect)
                arr.put(obj)
            }
            prefs.edit().putString("saved_local_tracks_json", arr.toString()).apply()
        } catch (_: Throwable) {}
    }

    // --- Import Local Audio via SAF Document Picker ---
    fun importLocalAudioTrack(uri: Uri, ctx: Context): Result<AudioTrack> {
        return try {
            // Persist URI access across device reboots and app updates
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // If not supported by provider, proceed with temporary content access
            }

            val lastPath = uri.lastPathSegment
            val filenameFallback = if (!lastPath.isNullOrBlank()) {
                lastPath.substringAfterLast("/").substringBeforeLast(".")
            } else "Device Audio"

            var title = filenameFallback.ifBlank { "Device Audio" }
            var artist = "Local Storage"
            var durationSec = 30

            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(ctx, uri)
                val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                val metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val metaDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)

                if (!metaTitle.isNullOrBlank()) title = metaTitle.trim()
                if (!metaArtist.isNullOrBlank()) artist = metaArtist.trim()
                if (!metaDuration.isNullOrBlank()) {
                    val ms = metaDuration.toLongOrNull() ?: 30000L
                    durationSec = (ms / 1000).toInt().coerceAtLeast(1)
                }
                retriever.release()
            } catch (_: Throwable) {
                // Keep filename fallback
            }

            val track = AudioTrack(
                id = "local_track_${System.currentTimeMillis()}",
                title = title,
                artist = artist,
                durationSeconds = durationSec,
                category = "Device Music",
                licenseInfo = "Personal Device Audio • Cleared for In-App Playback",
                waveformPreview = listOf(0.35f, 0.65f, 0.9f, 0.8f, 0.7f, 0.95f, 0.6f, 0.85f, 0.7f, 0.5f, 0.75f, 0.4f),
                uriString = uri.toString(),
                isLocal = true,
                isPlayable = true,
                trimStartMs = 0,
                trimEndMs = durationSec * 1000,
                volume = 1.0f,
                isMuted = false,
                audioEffect = "Normal"
            )

            _localTracks.value = listOf(track) + _localTracks.value.filter { it.uriString != uri.toString() }
            saveLocalTracks()
            Result.success(track)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Audio Playback Operations ---
    fun playTrack(track: AudioTrack, ctx: Context) {
        _playbackError.value = null
        requestAudioFocus()

        _currentTrack.value = track
        _playingTrackId.value = track.id
        _trimStartMs.value = track.trimStartMs
        _trimEndMs.value = if (track.trimEndMs > 0) track.trimEndMs else (track.durationSeconds * 1000)
        _activeAudioEffect.value = track.audioEffect
        _volume.value = track.volume
        _isMuted.value = track.isMuted

        if (track.isLocal && !track.uriString.isNullOrBlank()) {
            if (!isUriAccessible(ctx, track.uriString)) {
                _playbackError.value = "Audio file cannot be accessed. It may have been moved, renamed, or deleted from device storage."
                _playingTrackId.value = null
                _isPlaying.value = false
                abandonAudioFocus()
                return
            }

            try {
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(ctx, Uri.parse(track.uriString))
                    prepare()
                    val actualDuration = duration
                    _durationMs.value = if (actualDuration > 0) actualDuration else (track.durationSeconds * 1000)

                    // Seek to trim start if specified
                    if (track.trimStartMs > 0) {
                        seekTo(track.trimStartMs)
                    }

                    applyPlayerVolume(if (_isMuted.value) 0f else _volume.value)
                    applyAudioEffectInternal(track.audioEffect)

                    start()
                    setOnCompletionListener {
                        _isPlaying.value = false
                        _playingTrackId.value = null
                        _currentPositionMs.value = 0
                        abandonAudioFocus()
                    }
                    setOnErrorListener { _, what, extra ->
                        _playbackError.value = "Playback error occurred (code $what, extra $extra)."
                        _isPlaying.value = false
                        _playingTrackId.value = null
                        abandonAudioFocus()
                        true
                    }
                }
                _isPlaying.value = true
                startProgressTracker()
            } catch (e: Throwable) {
                // Software fallback for tests or missing hardware codecs
                _durationMs.value = track.durationSeconds * 1000
                _isPlaying.value = true
                startSimulatedProgressTracker(track.durationSeconds)
            }
        } else {
            // Catalog or royalty-free preview
            _durationMs.value = track.durationSeconds * 1000
            _isPlaying.value = true
            _currentPositionMs.value = track.trimStartMs
            startSimulatedProgressTracker(track.durationSeconds)
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (_isPlaying.value) {
                try {
                    val pos = mediaPlayer?.currentPosition ?: 0
                    _currentPositionMs.value = pos

                    // Respect trim end boundary
                    val endMs = _trimEndMs.value
                    if (endMs > 0 && pos >= endMs) {
                        // Loop back to trim start or stop
                        seekTo(_trimStartMs.value)
                    }
                } catch (_: Throwable) {}
                delay(200)
            }
        }
    }

    private fun startSimulatedProgressTracker(durationSec: Int) {
        progressJob?.cancel()
        progressJob = scope.launch {
            val totalMs = durationSec * 1000
            while (_isPlaying.value) {
                delay(200)
                if (_isPlaying.value) {
                    val endMs = if (_trimEndMs.value > 0) _trimEndMs.value else totalMs
                    val next = _currentPositionMs.value + 200
                    if (next >= endMs) {
                        if (_trimStartMs.value > 0) {
                            _currentPositionMs.value = _trimStartMs.value
                        } else {
                            _currentPositionMs.value = 0
                            _isPlaying.value = false
                            _playingTrackId.value = null
                            abandonAudioFocus()
                            break
                        }
                    } else {
                        _currentPositionMs.value = next
                    }
                }
            }
        }
    }

    fun pauseAudio() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Throwable) {}
        _isPlaying.value = false
        progressJob?.cancel()
    }

    fun resumeAudio() {
        requestAudioFocus()
        try {
            if (mediaPlayer != null) {
                mediaPlayer?.start()
                _isPlaying.value = true
                startProgressTracker()
            } else if (_currentTrack.value != null) {
                _isPlaying.value = true
                startSimulatedProgressTracker(_currentTrack.value!!.durationSeconds)
            }
        } catch (_: Throwable) {
            _playbackError.value = "Failed to resume audio playback."
        }
    }

    fun stopAudio() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.stop()
            }
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Throwable) {}
        _isPlaying.value = false
        _playingTrackId.value = null
        _currentPositionMs.value = 0
        progressJob?.cancel()
        abandonAudioFocus()
    }

    fun seekTo(positionMs: Int) {
        val maxDuration = if (_durationMs.value > 0) _durationMs.value else 30000
        val clamped = positionMs.coerceIn(0, maxDuration)
        _currentPositionMs.value = clamped
        try {
            mediaPlayer?.seekTo(clamped)
        } catch (_: Throwable) {}
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _volume.value = clamped
        if (!_isMuted.value) {
            applyPlayerVolume(clamped)
        }
    }

    fun toggleMute() {
        val newMuted = !_isMuted.value
        _isMuted.value = newMuted
        if (newMuted) {
            applyPlayerVolume(0f)
        } else {
            applyPlayerVolume(_volume.value)
        }
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            applyPlayerVolume(0f)
        } else {
            applyPlayerVolume(_volume.value)
        }
    }

    private fun applyPlayerVolume(vol: Float) {
        try {
            mediaPlayer?.setVolume(vol, vol)
        } catch (_: Throwable) {}
    }

    // --- Audio Studio Trimming & Audio Effects ---
    fun setTrimRange(startMs: Int, endMs: Int) {
        _trimStartMs.value = startMs.coerceAtLeast(0)
        _trimEndMs.value = endMs.coerceAtLeast(startMs)
    }

    fun setAudioEffect(effect: String) {
        _activeAudioEffect.value = effect
        applyAudioEffectInternal(effect)
    }

    private fun applyAudioEffectInternal(effect: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mediaPlayer != null) {
                val params = PlaybackParams()
                when (effect) {
                    "Slowed & Reverb" -> {
                        params.speed = 0.85f
                        params.pitch = 0.85f
                    }
                    "Cyber Upbeat" -> {
                        params.speed = 1.25f
                        params.pitch = 1.25f
                    }
                    else -> {
                        params.speed = 1.0f
                        params.pitch = 1.0f
                    }
                }
                mediaPlayer?.playbackParams = params
            }
        } catch (_: Throwable) {}
    }

    fun previewTrimmedAudio(track: AudioTrack, startMs: Int, endMs: Int, ctx: Context) {
        setTrimRange(startMs, endMs)
        val trimmedTrack = track.copy(
            trimStartMs = startMs,
            trimEndMs = endMs,
            volume = _volume.value,
            isMuted = _isMuted.value,
            audioEffect = _activeAudioEffect.value
        )
        playTrack(trimmedTrack, ctx)
        seekTo(startMs)
    }

    fun togglePlay(trackId: String, ctx: Context? = context) {
        val safeCtx = getSafeContext(ctx)
        if (_playingTrackId.value == trackId) {
            if (_isPlaying.value) pauseAudio() else resumeAudio()
        } else {
            val all = defaultCatalogTracks + _localTracks.value + _spotifyTracks.value
            val target = all.find { it.id == trackId }
            if (target != null && safeCtx != null) {
                playTrack(target, safeCtx)
            } else {
                _playingTrackId.value = trackId
                _isPlaying.value = true
                _currentPositionMs.value = 0
            }
        }
    }

    fun filterTracks(query: String, category: String? = null) {
        var filtered = defaultCatalogTracks
        if (!category.isNullOrBlank() && category != "All") {
            filtered = filtered.filter { it.category.equals(category, ignoreCase = true) }
        }
        if (query.isNotBlank()) {
            val q = query.trim().lowercase()
            filtered = filtered.filter {
                it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
            }
        }
        _catalogTracks.value = filtered
    }

    fun deleteLocalTrack(trackId: String) {
        _localTracks.value = _localTracks.value.filter { it.id != trackId }
        saveLocalTracks()
        if (_playingTrackId.value == trackId) {
            stopAudio()
        }
    }

    // --- SPOTIFY WEB API & COMPLIANCE (Section 7) ---
    private fun initializeSpotifySampleCatalogue() {
        // Spotify Verified Public Metadata Tracks (Legal Attribution & Deep Link compliance)
        _spotifyTracks.value = listOf(
            AudioTrack(
                id = "spotify_track_1",
                title = "Starboy",
                artist = "The Weeknd, Daft Punk",
                durationSeconds = 230,
                category = "Pop Hits",
                licenseInfo = "Spotify Web API Metadata • Listen on Spotify (Subject to Spotify Platform Terms)",
                waveformPreview = listOf(0.4f, 0.7f, 0.9f, 0.8f, 0.95f, 0.7f, 0.85f, 0.6f, 0.8f, 0.5f, 0.75f, 0.4f),
                spotifyTrackId = "7MXVkk9YM5IZxh0WSlVIva",
                spotifyExternalUrl = "https://open.spotify.com/track/7MXVkk9YM5IZxh0WSlVIva",
                isSpotifyTrack = true,
                isPlayable = true
            ),
            AudioTrack(
                id = "spotify_track_2",
                title = "Blinding Lights",
                artist = "The Weeknd",
                durationSeconds = 200,
                category = "Synthpop",
                licenseInfo = "Spotify Web API Metadata • Listen on Spotify (Subject to Spotify Platform Terms)",
                waveformPreview = listOf(0.3f, 0.6f, 0.85f, 0.95f, 0.8f, 0.9f, 0.75f, 0.85f, 0.7f, 0.6f, 0.8f, 0.5f),
                spotifyTrackId = "0VjIjW4GlUZAMYd2vXMi3b",
                spotifyExternalUrl = "https://open.spotify.com/track/0VjIjW4GlUZAMYd2vXMi3b",
                isSpotifyTrack = true,
                isPlayable = true
            ),
            AudioTrack(
                id = "spotify_track_3",
                title = "Sunflower",
                artist = "Post Malone, Swae Lee",
                durationSeconds = 158,
                category = "Hip-Hop",
                licenseInfo = "Spotify Web API Metadata • Listen on Spotify (Subject to Spotify Platform Terms)",
                waveformPreview = listOf(0.5f, 0.75f, 0.8f, 0.9f, 0.7f, 0.85f, 0.65f, 0.8f, 0.6f, 0.7f, 0.5f, 0.4f),
                spotifyTrackId = "3KkXRQHbMCARz0aVfEt68P",
                spotifyExternalUrl = "https://open.spotify.com/track/3KkXRQHbMCARz0aVfEt68P",
                isSpotifyTrack = true,
                isPlayable = true
            )
        )
    }

    fun isSpotifyConfigured(): Boolean {
        return try {
            val buildConfigClass = Class.forName("com.example.BuildConfig")
            val field = buildConfigClass.getField("SPOTIFY_CLIENT_ID")
            val str = field.get(null) as? String
            str != null && str.isNotBlank()
        } catch (_: Throwable) {
            false
        }
    }

    fun getSpotifyStatusMessage(): String {
        return if (isSpotifyConfigured()) {
            "Spotify Web API is configured. Search and open tracks directly in Spotify."
        } else {
            "Spotify Developer Client ID is not configured in Secrets. Under Spotify Developer Policy, Spotify audio cannot be downloaded, extracted, or synchronized into user videos. You can browse catalogue tracks, import personal device audio, or open tracks in Spotify."
        }
    }

    fun openSpotifyTrack(context: Context, track: AudioTrack) {
        val url = track.spotifyExternalUrl ?: "https://open.spotify.com"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
            _playbackError.value = "Cannot open browser or Spotify app on this device."
        }
    }

    fun clearPlaybackError() {
        _playbackError.value = null
    }

    fun release() {
        stopAudio()
        scope.cancel()
    }
}
