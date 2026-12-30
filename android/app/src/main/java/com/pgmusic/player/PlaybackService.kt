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
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var artworkLoadJob: Job? = null
    private val queuePrefs by lazy { getSharedPreferences("pg_music_playback", MODE_PRIVATE) }
    private val stateHandler = Handler(Looper.getMainLooper())
    private var sleepTimerRunnable: Runnable? = null
    private val saveStateRunnable = object : Runnable {
        override fun run() {
            val activePlayer = mediaSession?.player as? ExoPlayer
            if (activePlayer != null) {
                val sessionId = activePlayer.audioSessionId
                if (sessionId > 0 && sessionId != attachedEqualizerSessionId) attachEqualizer(sessionId)
                savePlaybackState(activePlayer)
            }
            stateHandler.postDelayed(this, if (activePlayer?.isPlaying == true) 5000L else 15000L)
        }
    }
    private val playbackStateListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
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
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            mediaSession?.player?.let { savePlaybackState(it) }
        }
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId > 0) attachEqualizer(audioSessionId)
        }
    }
    private var equalizer: Equalizer? = null
    private var attachedEqualizerSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private val eqPrefs by lazy { getSharedPreferences("pg_music_equalizer", MODE_PRIVATE) }
    private val eqStatusPrefs by lazy { getSharedPreferences("pg_music_equalizer_status", MODE_PRIVATE) }
    private val eqListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyEqualizerSettings() }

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
        val diagnosticProcessor = AudioDiagnosticsProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean) =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(diagnosticProcessor))
                    .build()
        }
        val player = ExoPlayer.Builder(this, renderersFactory).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
        }
        restorePlaybackState(player)
        player.addListener(playbackStateListener)
        mediaSession = MediaSession.Builder(this, player).build()
        player.currentMediaItem?.let(::loadLockScreenArtwork)
        restoreSleepTimer()
        eqPrefs.registerOnSharedPreferenceChangeListener(eqListener)
        stateHandler.postDelayed(saveStateRunnable, 5000L)
        if (player.audioSessionId > 0) attachEqualizer(player.audioSessionId)
    }
    private fun loadLockScreenArtwork(mediaItem: MediaItem) {
        artworkLoadJob?.cancel()
        artworkLoadJob = null
        val uri = mediaItem.localConfiguration?.uri ?: return
        val currentPlayer = mediaSession?.player as? ExoPlayer ?: return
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

            if (mediaSession?.player !== currentPlayer) return@launch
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

    private fun applyEqualizerSettings() {
        val effect = equalizer
        if (effect == null) {
            publishEqualizerStatus(false, 0, "Aguardando a sessão de áudio do player…")
            return
        }
        runCatching {
            check(effect.hasControl()) { "Outro efeito de áudio está com o controle do equalizador" }
            val range = effect.bandLevelRange
            val bandCount = effect.numberOfBands.toInt()
            val centers = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
            for (band in 0 until bandCount) {
                // Android Equalizer.getCenterFreq() returns milli-hertz, not hertz.
                // Convert before mapping the device's bands to the app's 10-band curve.
                val hz = (effect.getCenterFreq(band.toShort()).toInt() / 1000.0).coerceAtLeast(1.0)
                val upperIndex = centers.indexOfFirst { it.toDouble() >= hz }.let { if (it < 0) centers.lastIndex else it }
                val lowerIndex = (upperIndex - 1).coerceAtLeast(0)
                val lowerHz = centers[lowerIndex].toDouble()
                val upperHz = centers[upperIndex].toDouble()
                val lowerGain = eqPrefs.getFloat("band_" + lowerIndex, 0f)
                val upperGain = eqPrefs.getFloat("band_" + upperIndex, 0f)
                val fraction = if (upperIndex == lowerIndex || upperHz == lowerHz) 0.0 else
                    ((kotlin.math.ln(hz.toDouble()) - kotlin.math.ln(lowerHz)) /
                        (kotlin.math.ln(upperHz) - kotlin.math.ln(lowerHz))).coerceIn(0.0, 1.0)
                val interpolatedGain = lowerGain + (upperGain - lowerGain) * fraction.toFloat()
                val level = (interpolatedGain * 100f).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                effect.setBandLevel(band.toShort(), level.toShort())
            }
            effect.setEnabled(eqPrefs.getBoolean("enabled", false))
            publishEqualizerStatus(true, bandCount, if (eqPrefs.getBoolean("enabled", false)) "Equalizador aplicado ao áudio" else "Efeito disponível; equalizador desativado")
        }.onFailure { error ->
            publishEqualizerStatus(false, 0, "Não foi possível aplicar os ajustes: ${error.message ?: "erro do efeito de áudio"}")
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
        mediaSession?.player?.let {
            savePlaybackState(it)
            it.removeListener(playbackStateListener)
        }
        eqPrefs.unregisterOnSharedPreferenceChangeListener(eqListener)
        runCatching { equalizer?.release() }; equalizer=null; attachedEqualizerSessionId=C.AUDIO_SESSION_ID_UNSET
        mediaSession?.run { val p=player; release(); p.release() }; mediaSession=null
        super.onDestroy()
    }
}
