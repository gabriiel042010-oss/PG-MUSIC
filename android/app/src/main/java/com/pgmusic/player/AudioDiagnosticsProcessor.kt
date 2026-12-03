package com.pgmusic.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.sqrt

data class AudioDiagnosticSnapshot(
    val peak: Float,
    val rms: Float,
    val clippedSamples: Long,
    val nearLimitSamples: Long,
    val totalSamples: Long
)

object AudioDiagnosticMetrics {
    private val peakBits = AtomicLong(java.lang.Float.floatToRawIntBits(0f).toLong())
    private val squareSum = AtomicLong(0L)
    private val sampleCount = AtomicLong(0L)
    private val clippedCount = AtomicLong(0L)
    private val nearLimitCount = AtomicLong(0L)
    private val livePeakBits = AtomicLong(java.lang.Float.floatToRawIntBits(0f).toLong())

    fun takeLivePeak(): Float =
        java.lang.Float.intBitsToFloat(livePeakBits.getAndSet(java.lang.Float.floatToRawIntBits(0f).toLong()).toInt())

    fun publishLivePeak(peak: Float) {
        val magnitude = if (peak.isFinite()) peak.coerceIn(0f, 1f) else 0f
        val bits = java.lang.Float.floatToRawIntBits(magnitude).toLong()
        while (true) {
            val old = livePeakBits.get()
            if (java.lang.Float.intBitsToFloat(old.toInt()) >= magnitude || livePeakBits.compareAndSet(old, bits)) break
        }
    }

    fun record(sample: Float) {
        val magnitude = if (sample.isFinite()) abs(sample).coerceAtMost(4f) else 0f
        val bits = java.lang.Float.floatToRawIntBits(magnitude).toLong()
        while (true) {
            val old = peakBits.get()
            if (java.lang.Float.intBitsToFloat(old.toInt()) >= magnitude || peakBits.compareAndSet(old, bits)) break
        }
        squareSum.addAndGet((magnitude * magnitude * 1_000_000.0).toLong())
        sampleCount.incrementAndGet()
        if (abs(sample) >= 0.98f) nearLimitCount.incrementAndGet()
        if (abs(sample) >= 1.0f) clippedCount.incrementAndGet()
    }

    fun reset() {
        peakBits.set(java.lang.Float.floatToRawIntBits(0f).toLong())
        livePeakBits.set(java.lang.Float.floatToRawIntBits(0f).toLong())
        squareSum.set(0L)
        sampleCount.set(0L)
        clippedCount.set(0L)
        nearLimitCount.set(0L)
    }

    fun takeSnapshot(): AudioDiagnosticSnapshot {
        val count = sampleCount.getAndSet(0L)
        val sum = squareSum.getAndSet(0L)
        val clipped = clippedCount.getAndSet(0L)
        val nearLimit = nearLimitCount.getAndSet(0L)
        val peak = java.lang.Float.intBitsToFloat(peakBits.getAndSet(java.lang.Float.floatToRawIntBits(0f).toLong()).toInt())
        val rms = if (count > 0) sqrt(sum.toDouble() / 1_000_000.0 / count).toFloat() else 0f
        return AudioDiagnosticSnapshot(peak, rms, clipped, nearLimit, count)
    }
}

@OptIn(UnstableApi::class)
class AudioDiagnosticsProcessor : BaseAudioProcessor() {
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val view = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        var bufferPeak = 0f
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (view.remaining() >= 4) {
                val sample = view.float
                if (sample.isFinite()) bufferPeak = maxOf(bufferPeak, abs(sample))
                AudioDiagnosticMetrics.record(sample)
            }
        } else if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            while (view.remaining() >= 2) {
                val sample = view.short / 32768f
                bufferPeak = maxOf(bufferPeak, abs(sample))
                AudioDiagnosticMetrics.record(sample)
            }
        }
        AudioDiagnosticMetrics.publishLivePeak(bufferPeak)
        val output = replaceOutputBuffer(size)
        output.put(inputBuffer)
        output.flip()
    }
}
