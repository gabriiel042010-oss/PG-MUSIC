package com.pgmusic.player

import android.media.audiofx.Equalizer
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
    private var equalizer: Equalizer? = null
    private val eqPrefs by lazy { getSharedPreferences("pg_music_equalizer", MODE_PRIVATE) }
    private val eqListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyEqualizerSettings() }
    override fun onCreate() {
        super.onCreate()
        val diagnosticProcessor = AudioDiagnosticsProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean) =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioProcessors(arrayOf(diagnosticProcessor))
                    .build()
        }
        val player = ExoPlayer.Builder(this, renderersFactory).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
        }
        mediaSession = MediaSession.Builder(this, player).build()
        eqPrefs.registerOnSharedPreferenceChangeListener(eqListener)
        if (player.audioSessionId > 0) attachEqualizer(player.audioSessionId)
    }
    private fun attachEqualizer(sessionId: Int) {
        runCatching { equalizer?.release() }
        equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        applyEqualizerSettings()
    }
    private fun applyEqualizerSettings() {
        val effect = equalizer ?: return
        runCatching {
            val range = effect.bandLevelRange
            val centers = listOf(31,62,125,250,500,1000,2000,4000,8000,16000)
            for (band in 0 until effect.numberOfBands.toInt()) {
                val hz = effect.getCenterFreq(band.toShort()).toInt().coerceAtLeast(1)
                val index = centers.indices.minByOrNull { kotlin.math.abs(kotlin.math.ln(hz.toDouble())-kotlin.math.ln(centers[it].toDouble())) } ?: 0
                val level = (eqPrefs.getFloat("band_"+index,0f)*100f).toInt().coerceIn(range[0].toInt(),range[1].toInt())
                effect.setBandLevel(band.toShort(),level.toShort())
            }
            effect.setEnabled(eqPrefs.getBoolean("enabled",false))
        }
    }
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val activePlayer=mediaSession?.player
        if(activePlayer==null||!activePlayer.isPlaying) stopSelf()
    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession
    override fun onDestroy() {
        eqPrefs.unregisterOnSharedPreferenceChangeListener(eqListener)
        runCatching { equalizer?.release() }; equalizer=null
        mediaSession?.run { val p=player; release(); p.release() }; mediaSession=null
        super.onDestroy()
    }
}
