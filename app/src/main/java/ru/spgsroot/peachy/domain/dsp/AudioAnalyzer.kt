package ru.spgsroot.peachy.domain.dsp

import kotlin.math.sqrt
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioAnalyzer @Inject constructor() {

    /** RMS is independent of sample rate. Ignore stale samples after a short read. */
    fun analyze(pcmBuffer: ShortArray, sampleCount: Int = pcmBuffer.size): Float {
        require(sampleCount in 0..pcmBuffer.size)
        if (sampleCount == 0) return 0f

        // Calculate RMS amplitude
        var sum = 0.0
        for (i in 0 until sampleCount) {
            val normalized = pcmBuffer[i] / 32768.0
            sum += normalized * normalized
        }
        val rms = sqrt(sum / sampleCount)

        return rms.toFloat()
    }
}
