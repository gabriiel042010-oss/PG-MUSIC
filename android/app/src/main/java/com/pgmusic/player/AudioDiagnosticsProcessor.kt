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
    private val liveLeftPeakBits = AtomicLong(java.lang.Float.floatToRawIntBits(0f).toLong())
    private val liveRightPeakBits = AtomicLong(java.lang.Float.floatToRawIntBits(0f).toLong())

    fun takeLivePeaks(): Pair<Float, Float> {
        val zero = java.lang.Float.floatToRawIntBits(0f).toLong()
        val left = java.lang.Float.intBitsToFloat(liveLeftPeakBits.getAndSet(zero).toInt())
        val right = java.lang.Float.intBitsToFloat(liveRightPeakBits.getAndSet(zero).toInt())
        return left to right
    }

    fun publishLivePeaks(leftPeak: Float, rightPeak: Float) {
        publishPeak(liveLeftPeakBits, leftPeak)
        publishPeak(liveRightPeakBits, rightPeak)
    }

    private fun publishPeak(target: AtomicLong, peak: Float) {
        val magnitude = if (peak.isFinite()) peak.coerceIn(0f, 1f) else 0f
        val bits = java.lang.Float.floatToRawIntBits(magnitude).toLong()
        while (true) {
            val old = target.get()
            if (java.lang.Float.intBitsToFloat(old.toInt()) >= magnitude || target.compareAndSet(old, bits)) break
        }
    }

    fun recordBuffer(peak: Float, sumSquaresScaled: Long, count: Long, clipped: Long, nearLimit: Long) {
        val magnitude = if (peak.isFinite()) abs(peak).coerceAtMost(4f) else 0f
        val bits = java.lang.Float.floatToRawIntBits(magnitude).toLong()
        while (true) {
            val old = peakBits.get()
            if (java.lang.Float.intBitsToFloat(old.toInt()) >= magnitude || peakBits.compareAndSet(old, bits)) break
        }
        squareSum.addAndGet(sumSquaresScaled)
        sampleCount.addAndGet(count)
        clippedCount.addAndGet(clipped)
        nearLimitCount.addAndGet(nearLimit)
    }

    fun reset() {
        peakBits.set(java.lang.Float.floatToRawIntBits(0f).toLong())
        liveLeftPeakBits.set(java.lang.Float.floatToRawIntBits(0f).toLong())
        liveRightPeakBits.set(java.lang.Float.floatToRawIntBits(0f).toLong())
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
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        var leftPeak = 0f
        var rightPeak = 0f
        var bufferPeak = 0f
        var sumSquaresScaled = 0L
        var sampleCount = 0L
        var clippedCount = 0L
        var nearLimitCount = 0L
        var sampleIndex = 0
        fun recordSample(sample: Float) {
            val channel = sampleIndex % channels
            sampleIndex++
            val magnitude = if (sample.isFinite()) abs(sample) else 0f
            if (channel == 0 || channel > 1 && channel % 2 == 0) {
                leftPeak = maxOf(leftPeak, magnitude)
            } else {
                rightPeak = maxOf(rightPeak, magnitude)
            }
            val metricMagnitude = magnitude.coerceAtMost(4f)
            bufferPeak = maxOf(bufferPeak, metricMagnitude)
            sumSquaresScaled += (metricMagnitude * metricMagnitude * 1_000_000.0).toLong()
            sampleCount++
            if (magnitude >= 0.98f) nearLimitCount++
            if (magnitude >= 1.0f) clippedCount++
        }
        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (view.remaining() >= 4) recordSample(view.float)
        } else if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            while (view.remaining() >= 2) recordSample(view.short / 32768f)
        }
        AudioDiagnosticMetrics.recordBuffer(bufferPeak, sumSquaresScaled, sampleCount, clippedCount, nearLimitCount)
        if (channels == 1) rightPeak = leftPeak
        AudioDiagnosticMetrics.publishLivePeaks(leftPeak, rightPeak)
        val output = replaceOutputBuffer(size)
        output.put(inputBuffer)
        output.flip()
    }
}
