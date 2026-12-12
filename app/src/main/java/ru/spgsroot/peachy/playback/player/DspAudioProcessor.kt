package ru.spgsroot.peachy.playback.player

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import ru.spgsroot.peachy.domain.dsp.AudioAnalyzer
import ru.spgsroot.peachy.domain.dsp.HapticInputRouter
import ru.spgsroot.peachy.domain.dsp.HapticSource
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
class DspAudioProcessor(
    private val audioAnalyzer: AudioAnalyzer,
    private val hapticInputRouter: HapticInputRouter
) : BaseAudioProcessor() {

    private var lastAnalysisMs = 0L
    private val tempSamples = ShortArray(2048)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Требуем 16-битный PCM для нашего анализатора (RMS алгоритм)
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        // Возвращаем тот же формат, так как мы не меняем звук
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()

        val now = SystemClock.elapsedRealtime()
        if (now - lastAnalysisMs >= 33) {
            // The output starts at offset zero even when Media3 supplied a slice.
            // Reading a short view leaves its byte position unchanged for the sink.
            val shorts = outputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val sampleCount = minOf(shorts.remaining(), tempSamples.size)
            shorts.get(tempSamples, 0, sampleCount)
            val rawAmplitude = audioAnalyzer.analyze(tempSamples, sampleCount = sampleCount)
            val mappedAmplitude = mapPlayerAmplitude(rawAmplitude)
            hapticInputRouter.emit(HapticSource.PLAYER, mappedAmplitude)
            lastAnalysisMs = now
        }
    }

    override fun onReset() {
        hapticInputRouter.release(HapticSource.PLAYER)
    }

    private fun mapPlayerAmplitude(rawAmplitude: Float): Float {
        if (!rawAmplitude.isFinite()) return 0f
        return ((rawAmplitude - PLAYER_NOISE_FLOOR).coerceAtLeast(0f) * PLAYER_GAIN)
            .coerceIn(0f, 1f)
    }

    companion object {
        private const val PLAYER_NOISE_FLOOR = 0.004f
        private const val PLAYER_GAIN = 12f
    }
}
