package com.pgmusic.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.audiofx.Equalizer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.media3.common.Player
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

private class CrossfadeCommandPlayer(
    initialPlayer: Player,
    private val requestCrossfade: (Int) -> Boolean
) : ForwardingPlayer(initialPlayer) {
    override fun seekToNextMediaItem() {
        if (!requestCrossfade(1)) super.seekToNextMediaItem()
    }

    override fun seekToPreviousMediaItem() {
        if (!requestCrossfade(-1)) super.seekToPreviousMediaItem()
    }
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var activeExoPlayer: ExoPlayer? = null
    private var standbyExoPlayer: ExoPlayer? = null
    private var standbyPreparedForIndex: Int = -1
    private var crossfadeRunning = false
    private var manualCrossfadeRequested = false
    private var crossfadeStartedAtMs = 0L
    private var crossfadeActiveDurationMs = 5000L
    private val crossfadePrefs by lazy { getSharedPreferences("pg_music_crossfade", MODE_PRIVATE) }
    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var artworkLoadJob: Job? = null
    private val queuePrefs by lazy { getSharedPreferences("pg_music_playback", MODE_PRIVATE) }
    private val stateHandler = Handler(Looper.getMainLooper())
    private var sleepTimerRunnable: Runnable? = null
    private val saveStateRunnable = object : Runnable {
        override fun run() {
            val activePlayer = activeExoPlayer
            if (activePlayer != null) {
                val sessionId = activePlayer.audioSessionId
                if (sessionId > 0 && sessionId != attachedEqualizerSessionId) attachEqualizer(sessionId)
            }
            mediaSession?.player?.let { savePlaybackState(it) }
            stateHandler.postDelayed(this, if (activePlayer?.isPlaying == true) 5000L else 15000L)
        }
    }
    private val playbackStateListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (!switchingCrossfadePlayer && crossfadeRunning) cancelCrossfade(clearPrepared = true)
            mediaSession?.player?.let { savePlaybackState(it) }
            mediaItem?.let(::loadLockScreenArtwork)
        }
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && crossfadeRunning) cancelCrossfade(clearPrepared = true)
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId > 0) attachEqualizer(audioSessionId)
        }
    }
    private var switchingCrossfadePlayer = false
    private var equalizer: Equalizer? = null
    private var standbyEqualizer: Equalizer? = null
    private var attachedEqualizerSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private val eqPrefs by lazy { getSharedPreferences("pg_music_equalizer", MODE_PRIVATE) }
    private val eqStatusPrefs by lazy { getSharedPreferences("pg_music_equalizer_status", MODE_PRIVATE) }
    private val eqListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyEqualizerSettings(); applyStandbyEqualizerSettings() }

    private fun publishEqualizerStatus(available: Boolean, bandCount: Int, message: String) {
        eqStatusPrefs.edit()
            .putBoolean("available", available)
            .putInt("bands", bandCount)
            .putString("message", message)
            .apply()
    }
    override fun onCreate() {
        super.onCreate()
        publishEqualizerStatus(false, 0, "Aguardando a sessão de áudio do player…")
        val player = buildCrossfadePlayer()
        activeExoPlayer = player
        restorePlaybackState(player)
        player.addListener(playbackStateListener)
        mediaSession = MediaSession.Builder(this, createSessionPlayer(player)).build()
        player.currentMediaItem?.let(::loadLockScreenArtwork)
        restoreSleepTimer()
        eqPrefs.registerOnSharedPreferenceChangeListener(eqListener)
        stateHandler.postDelayed(saveStateRunnable, 5000L)
        stateHandler.postDelayed(crossfadeMonitorRunnable, 1000L)
        if (player.audioSessionId > 0) attachEqualizer(player.audioSessionId)
    }

    private fun buildCrossfadePlayer(handleAudioFocus: Boolean = true): ExoPlayer {
        val diagnosticProcessor = AudioDiagnosticsProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean) =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(diagnosticProcessor))
                    .build()
        }
        return ExoPlayer.Builder(this, renderersFactory).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), handleAudioFocus
            )
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }
    }

    private fun createSessionPlayer(player: Player): Player =
        CrossfadeCommandPlayer(player) { direction -> requestManualCrossfade(direction) }

    private fun requestManualCrossfade(direction: Int): Boolean {
        val outgoing = activeExoPlayer ?: return false
        if (!crossfadePrefs.getBoolean("enabled", false) || !outgoing.isPlaying ||
            outgoing.shuffleModeEnabled || outgoing.repeatMode == Player.REPEAT_MODE_ONE ||
            outgoing.mediaItemCount < 2 || crossfadeRunning) return false

        val currentIndex = outgoing.currentMediaItemIndex
        val targetIndex = when {
            direction > 0 && currentIndex < outgoing.mediaItemCount - 1 -> currentIndex + 1
            direction > 0 && outgoing.repeatMode == Player.REPEAT_MODE_ALL -> 0
            direction < 0 && currentIndex > 0 -> currentIndex - 1
            direction < 0 && outgoing.repeatMode == Player.REPEAT_MODE_ALL -> outgoing.mediaItemCount - 1
            else -> -1
        }
        if (targetIndex < 0 || targetIndex == currentIndex) return false

        if (standbyPreparedForIndex != targetIndex || standbyExoPlayer == null) {
            prepareStandbyPlayer(outgoing, targetIndex)
        }
        manualCrossfadeRequested = true
        return true
    }

    private val crossfadeMonitorRunnable = object : Runnable {
        override fun run() {
            runCrossfadeMonitor()
            stateHandler.postDelayed(this, 200L)
        }
    }

    private val crossfadeFadeRunnable = object : Runnable {
        override fun run() {
            if (!crossfadeRunning) return
            val outgoing = activeExoPlayer
            val incoming = standbyExoPlayer
            if (outgoing == null || incoming == null || !outgoing.isPlaying) {
                cancelCrossfade(clearPrepared = true)
                return
            }
            val progress = ((android.os.SystemClock.elapsedRealtime() - crossfadeStartedAtMs).toFloat() /
                crossfadeActiveDurationMs.toFloat()).coerceIn(0f, 1f)
            val angle = progress * (Math.PI.toFloat() / 2f)
            outgoing.volume = kotlin.math.cos(angle).coerceIn(0f, 1f)
            incoming.volume = kotlin.math.sin(angle).coerceIn(0f, 1f)
            if (progress >= 1f) {
                finishCrossfade(outgoing, incoming)
            } else {
                stateHandler.postDelayed(this, 50L)
            }
        }
    }

    private fun runCrossfadeMonitor() {
        val outgoing = activeExoPlayer ?: return
        val enabled = crossfadePrefs.getBoolean("enabled", false)
        if (!enabled || crossfadeRunning || !outgoing.isPlaying || outgoing.shuffleModeEnabled ||
            outgoing.repeatMode == Player.REPEAT_MODE_ONE || outgoing.mediaItemCount < 2) {
            if (!enabled && standbyExoPlayer != null) cancelCrossfade(clearPrepared = true)
            return
        }
        if (manualCrossfadeRequested) {
            val incoming = standbyExoPlayer
            if (incoming != null && incoming.playbackState == Player.STATE_READY) {
                manualCrossfadeRequested = false
                incoming.volume = 0f
                incoming.play()
                crossfadeRunning = true
                crossfadeActiveDurationMs = crossfadePrefs.getInt("duration_ms", 5000).coerceIn(3000, 10000).toLong()
                crossfadeStartedAtMs = android.os.SystemClock.elapsedRealtime()
                stateHandler.removeCallbacks(crossfadeFadeRunnable)
                stateHandler.post(crossfadeFadeRunnable)
            }
            return
        }
        val currentIndex = outgoing.currentMediaItemIndex
        if (currentIndex !in 0 until outgoing.mediaItemCount) return
        val nextIndex = when {
            currentIndex < outgoing.mediaItemCount - 1 -> currentIndex + 1
            outgoing.repeatMode == Player.REPEAT_MODE_ALL -> 0
            else -> -1
        }
        if (nextIndex < 0 || nextIndex == currentIndex) return
        val configuredDurationMs = crossfadePrefs.getInt("duration_ms", 5000).coerceIn(3000, 10000).toLong()
        val trackDuration = outgoing.duration
        if (trackDuration <= 0L || trackDuration == C.TIME_UNSET) return
        val effectiveDurationMs = minOf(configuredDurationMs, trackDuration).coerceAtLeast(500L)
        val remainingMs = trackDuration - outgoing.currentPosition
        if (remainingMs > effectiveDurationMs + 4000L) return

        if (standbyPreparedForIndex != nextIndex || standbyExoPlayer == null) {
            prepareStandbyPlayer(outgoing, nextIndex)
            return
        }
        val incoming = standbyExoPlayer ?: return
        if (remainingMs <= effectiveDurationMs + 300L &&
            remainingMs > 300L && incoming.playbackState == Player.STATE_READY) {
            incoming.volume = 0f
            incoming.play()
            crossfadeRunning = true
            crossfadeActiveDurationMs = minOf(effectiveDurationMs, remainingMs - 250L).coerceAtLeast(200L)
            crossfadeStartedAtMs = android.os.SystemClock.elapsedRealtime()
            stateHandler.removeCallbacks(crossfadeFadeRunnable)
            stateHandler.post(crossfadeFadeRunnable)
        }
    }

    private fun prepareStandbyPlayer(outgoing: ExoPlayer, nextIndex: Int) {
        cancelCrossfade(clearPrepared = true)
        val incoming = buildCrossfadePlayer(handleAudioFocus = false)
        standbyExoPlayer = incoming
        standbyPreparedForIndex = nextIndex
        val items = (0 until outgoing.mediaItemCount).map(outgoing::getMediaItemAt)
        incoming.setMediaItems(items, nextIndex, 0L)
        incoming.setPlaybackParameters(outgoing.playbackParameters)
        incoming.repeatMode = outgoing.repeatMode
        incoming.shuffleModeEnabled = false
        incoming.volume = 0f
        incoming.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachStandbyEqualizer(audioSessionId)
            }
        })
        incoming.prepare()
        if (incoming.audioSessionId > 0) attachStandbyEqualizer(incoming.audioSessionId)
    }

    private fun finishCrossfade(outgoing: ExoPlayer, incoming: ExoPlayer) {
        stateHandler.removeCallbacks(crossfadeFadeRunnable)
        crossfadeRunning = false
        incoming.volume = 1f
        outgoing.volume = 1f
        outgoing.pause()
        switchingCrossfadePlayer = true
        activeExoPlayer = incoming
        standbyExoPlayer = null
        standbyPreparedForIndex = -1
        outgoing.removeListener(playbackStateListener)
        incoming.addListener(playbackStateListener)
        mediaSession?.player = createSessionPlayer(incoming)
        switchingCrossfadePlayer = false
        runCatching { standbyEqualizer?.release() }
        standbyEqualizer = null
        if (incoming.audioSessionId > 0) attachEqualizer(incoming.audioSessionId)
        runCatching { outgoing.release() }
    }

    private fun cancelCrossfade(clearPrepared: Boolean) {
        stateHandler.removeCallbacks(crossfadeFadeRunnable)
        crossfadeRunning = false
        manualCrossfadeRequested = false
        activeExoPlayer?.volume = 1f
        standbyExoPlayer?.let { standby ->
            standby.pause()
            standby.volume = 0f
            if (clearPrepared) {
                runCatching { standbyEqualizer?.release() }
                standbyEqualizer = null
                runCatching { standby.release() }
                standbyExoPlayer = null
                standbyPreparedForIndex = -1
            }
        }
    }

    private fun loadLockScreenArtwork(mediaItem: MediaItem) {
        artworkLoadJob?.cancel()
        artworkLoadJob = null
        val uri = mediaItem.localConfiguration?.uri ?: return
        val currentPlayer = activeExoPlayer ?: return
        if (mediaItem.mediaMetadata.artworkData != null) return

        artworkLoadJob = artworkScope.launch {
            val artwork = withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(this@PlaybackService, uri)
                    val embedded = retriever.embeddedPicture ?: return@withContext null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(embedded, 0, embedded.size, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                    var sampleSize = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 512) {
                        sampleSize *= 2
                    }
                    val bitmap = BitmapFactory.decodeByteArray(
                        embedded,
                        0,
                        embedded.size,
                        BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                    ) ?: return@withContext null
                    try {
                        java.io.ByteArrayOutputStream().use { output ->
                            if (bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) {
                                output.toByteArray()
                            } else {
                                null
                            }
                        }
                    } finally {
                        bitmap.recycle()
                    }
                } catch (_: Exception) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            } ?: return@launch

            if (activeExoPlayer !== currentPlayer) return@launch
            val index = currentPlayer.currentMediaItemIndex
            val current = currentPlayer.currentMediaItem ?: return@launch
            if (index < 0 || current.localConfiguration?.uri != uri) return@launch
            val updatedMetadata = current.mediaMetadata.buildUpon()
                .setArtworkData(artwork, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build()
            currentPlayer.replaceMediaItem(index, current.buildUpon()
                .setMediaMetadata(updatedMetadata)
                .build())
        }
    }

    private fun attachEqualizer(sessionId: Int) {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedEqualizerSessionId = C.AUDIO_SESSION_ID_UNSET
        if (sessionId <= 0) {
            publishEqualizerStatus(false, 0, "Aguardando a sessão de áudio…")
            return
        }
        runCatching { Equalizer(0, sessionId) }
            .onSuccess { effect ->
                equalizer = effect
                attachedEqualizerSessionId = sessionId
                applyEqualizerSettings()
            }
            .onFailure { error ->
                publishEqualizerStatus(false, 0, "Equalizador indisponível neste aparelho: ${error.message ?: "falha ao iniciar o efeito"}")
            }
    }

    private fun applyEqualizerCurve(effect: Equalizer) {
        check(effect.hasControl()) { "Outro efeito de áudio está com o controle do equalizador" }
        val range = effect.bandLevelRange
        val bandCount = effect.numberOfBands.toInt()
        val centers = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        for (band in 0 until bandCount) {
            val hz = (effect.getCenterFreq(band.toShort()).toInt() / 1000.0).coerceAtLeast(1.0)
            val upperIndex = centers.indexOfFirst { it.toDouble() >= hz }.let { if (it < 0) centers.lastIndex else it }
            val lowerIndex = (upperIndex - 1).coerceAtLeast(0)
            val lowerHz = centers[lowerIndex].toDouble()
            val upperHz = centers[upperIndex].toDouble()
            val lowerGain = eqPrefs.getFloat("band_" + lowerIndex, 0f)
            val upperGain = eqPrefs.getFloat("band_" + upperIndex, 0f)
            val fraction = if (upperIndex == lowerIndex || upperHz == lowerHz) 0.0 else
                ((kotlin.math.ln(hz) - kotlin.math.ln(lowerHz)) /
                    (kotlin.math.ln(upperHz) - kotlin.math.ln(lowerHz))).coerceIn(0.0, 1.0)
            val interpolatedGain = lowerGain + (upperGain - lowerGain) * fraction.toFloat()
            val level = (interpolatedGain * 100f).toInt().coerceIn(range[0].toInt(), range[1].toInt())
            effect.setBandLevel(band.toShort(), level.toShort())
        }
        effect.setEnabled(eqPrefs.getBoolean("enabled", false))
    }

    private fun applyEqualizerSettings() {
        val effect = equalizer
        if (effect == null) {
            publishEqualizerStatus(false, 0, "Aguardando a sessão de áudio do player…")
            return
        }
        runCatching {
            applyEqualizerCurve(effect)
            publishEqualizerStatus(
                true,
                effect.numberOfBands.toInt(),
                if (eqPrefs.getBoolean("enabled", false)) "Equalizador aplicado ao áudio" else "Efeito disponível; equalizador desativado"
            )
        }.onFailure { error ->
            publishEqualizerStatus(false, 0, "Não foi possível aplicar os ajustes: ${error.message ?: "erro do efeito de áudio"}")
        }
    }

    private fun attachStandbyEqualizer(sessionId: Int) {
        runCatching { standbyEqualizer?.release() }
        standbyEqualizer = null
        if (sessionId <= 0) return
        runCatching { Equalizer(0, sessionId) }
            .onSuccess { effect ->
                standbyEqualizer = effect
                runCatching { applyEqualizerCurve(effect) }
                    .onFailure {
                        runCatching { effect.release() }
                        if (standbyEqualizer === effect) standbyEqualizer = null
                    }
            }
    }

    private fun applyStandbyEqualizerSettings() {
        standbyEqualizer?.let { effect ->
            runCatching { applyEqualizerCurve(effect) }
        }
    }

    private fun scheduleSleepTimer(minutes: Int) {
        sleepTimerRunnable?.let { stateHandler.removeCallbacks(it) }
        sleepTimerRunnable = null
        if (minutes <= 0) {
            queuePrefs.edit().remove("sleep_deadline_ms").apply()
            return
        }
        val deadline = System.currentTimeMillis() + minutes * 60_000L
        queuePrefs.edit().putLong("sleep_deadline_ms", deadline).apply()
        val task = Runnable {
            mediaSession?.player?.pause()
            queuePrefs.edit().remove("sleep_deadline_ms").apply()
            sleepTimerRunnable = null
        }
        sleepTimerRunnable = task
        stateHandler.postDelayed(task, minutes * 60_000L)
    }

    private fun restoreSleepTimer() {
        val deadline = queuePrefs.getLong("sleep_deadline_ms", 0L)
        if (deadline <= 0L) return
        val remaining = deadline - System.currentTimeMillis()
        if (remaining <= 0L) {
            mediaSession?.player?.pause()
            queuePrefs.edit().remove("sleep_deadline_ms").apply()
        } else {
            val task = Runnable {
                mediaSession?.player?.pause()
                queuePrefs.edit().remove("sleep_deadline_ms").apply()
                sleepTimerRunnable = null
            }
            sleepTimerRunnable = task
            stateHandler.postDelayed(task, remaining)
        }
    }

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        intent?.takeIf { it.action == "com.pgmusic.player.SET_SLEEP_TIMER" }?.let {
            scheduleSleepTimer(it.getIntExtra("minutes", 0))
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun clearInvalidPlaybackState() {
        queuePrefs.edit()
            .remove("queue_json")
            .remove("current_index")
            .remove("position_ms")
            .remove("was_playing")
            .apply()
    }

    private fun restorePlaybackState(player: ExoPlayer) {
        val raw = queuePrefs.getString("queue_json", null) ?: return
        runCatching {
            val array = JSONArray(raw)
            val items = ArrayList<MediaItem>(array.length())
            val originalIndices = ArrayList<Int>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val uriString = item.optString("uri").takeIf { it.isNotBlank() } ?: continue
                val parsedUri = Uri.parse(uriString)
                if (parsedUri.scheme.isNullOrBlank()) continue
                val metadata = MediaMetadata.Builder()
                    .setTitle(item.optString("title").ifBlank { "Faixa sem título" })
                    .setArtist(item.optString("artist"))
                    .setAlbumTitle(item.optString("album"))
                    .build()
                items.add(MediaItem.Builder().setUri(parsedUri).setMediaMetadata(metadata).build())
                originalIndices.add(index)
            }
            if (items.isEmpty()) {
                clearInvalidPlaybackState()
                return
            }
            val savedIndex = queuePrefs.getInt("current_index", 0).coerceAtLeast(0)
            val currentIndex = originalIndices.indices.minByOrNull {
                kotlin.math.abs(originalIndices[it] - savedIndex)
            } ?: 0
            val position = queuePrefs.getLong("position_ms", 0L).coerceAtLeast(0L)
            player.setMediaItems(items, currentIndex, position)
            player.shuffleModeEnabled = queuePrefs.getBoolean("shuffle_enabled", false)
            player.repeatMode = queuePrefs.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
                .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
            player.setPlaybackParameters(PlaybackParameters(queuePrefs.getFloat("playback_speed", 1f).coerceIn(0.5f, 2f)))
            player.prepare()
            player.playWhenReady = queuePrefs.getBoolean("was_playing", false)
        }.onFailure {
            clearInvalidPlaybackState()
        }
    }

    private fun savePlaybackState(player: Player) {
        runCatching {
            val array = JSONArray()
            for (index in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(index)
                val uri = item.localConfiguration?.uri?.toString() ?: continue
                val metadata = item.mediaMetadata
                array.put(JSONObject().apply {
                    put("uri", uri)
                    put("title", metadata.title?.toString().orEmpty())
                    put("artist", metadata.artist?.toString().orEmpty())
                    put("album", metadata.albumTitle?.toString().orEmpty())
                })
            }
            queuePrefs.edit()
                .putString("queue_json", array.toString())
                .putInt("current_index", player.currentMediaItemIndex.coerceAtLeast(0))
                .putLong("position_ms", player.currentPosition.coerceAtLeast(0L))
                .putBoolean("shuffle_enabled", player.shuffleModeEnabled)
                .putInt("repeat_mode", player.repeatMode)
                .putFloat("playback_speed", player.playbackParameters.speed)
                .putBoolean("was_playing", player.playWhenReady && player.playbackState != Player.STATE_ENDED)
                .apply()
        }
    }

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        mediaSession?.player?.let { savePlaybackState(it) }
        val activePlayer=mediaSession?.player
        if(activePlayer==null||!activePlayer.isPlaying) stopSelf()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession
    override fun onDestroy() {
        artworkLoadJob?.cancel()
        artworkLoadJob = null
        artworkScope.cancel()
        stateHandler.removeCallbacks(saveStateRunnable)
        sleepTimerRunnable?.let(stateHandler::removeCallbacks)
        sleepTimerRunnable = null
        stateHandler.removeCallbacks(crossfadeMonitorRunnable)
        cancelCrossfade(clearPrepared = true)
        mediaSession?.player?.let {
            savePlaybackState(it)
            it.removeListener(playbackStateListener)
        }
        eqPrefs.unregisterOnSharedPreferenceChangeListener(eqListener)
        runCatching { equalizer?.release() }; equalizer=null; runCatching { standbyEqualizer?.release() }; standbyEqualizer=null; attachedEqualizerSessionId=C.AUDIO_SESSION_ID_UNSET
        mediaSession?.release()
        mediaSession = null
        activeExoPlayer?.let { runCatching { it.release() } }
        activeExoPlayer = null
        standbyExoPlayer?.let { runCatching { it.release() } }
        standbyExoPlayer = null
        super.onDestroy()
    }
}
