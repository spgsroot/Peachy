package ru.spgsroot.peachy.domain.dsp

import org.junit.Assert.*
import org.junit.Test

class AudioAnalyzerTest {
    private val analyzer = AudioAnalyzer()

    @Test fun shortReadsIgnoreOldSamplesAndUseTheActualDivisor() {
        val samples = shortArrayOf(16384, -16384, Short.MIN_VALUE, Short.MAX_VALUE)
        assertEquals(0f, analyzer.analyze(samples, sampleCount = 0), 0f)
        assertEquals(0.5f, analyzer.analyze(samples, sampleCount = 2), 0f)
        for (n in 0..samples.size) {
            assertEquals(analyzer.analyze(samples.copyOf(n)), analyzer.analyze(samples, sampleCount = n), 0f)
        }
        assertThrows(IllegalArgumentException::class.java) { analyzer.analyze(samples, sampleCount = -1) }
        assertThrows(IllegalArgumentException::class.java) { analyzer.analyze(samples, sampleCount = samples.size + 1) }
    }
}
