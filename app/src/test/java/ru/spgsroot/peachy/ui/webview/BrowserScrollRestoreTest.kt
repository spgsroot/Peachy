package ru.spgsroot.peachy.ui.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserScrollRestoreTest {
    @Test
    fun computeCssScrollTargetConvertsPhysicalPixelsAcrossDensities() {
        assertEquals(1500, computeCssScrollTarget(physicalY = 1500, viewScale = 1.0f, displayDensity = 1.0f))
        assertEquals(1500, computeCssScrollTarget(physicalY = 3938, viewScale = 2.625f, displayDensity = 2.625f))
        assertEquals(1500, computeCssScrollTarget(physicalY = 4500, viewScale = 3.0f, displayDensity = 3.0f))
        assertEquals(1500, computeCssScrollTarget(physicalY = 5250, viewScale = 3.5f, displayDensity = 3.5f))
    }

    @Test
    fun computeCssScrollTargetRespectsPageZoomAndFallbacks() {
        // Zoomed WebView reports scale > displayDensity; scrollY scales with viewScale.
        assertEquals(1000, computeCssScrollTarget(physicalY = 4500, viewScale = 4.5f, displayDensity = 3.0f))
        // Non-positive viewScale falls back to displayDensity.
        assertEquals(1500, computeCssScrollTarget(physicalY = 4500, viewScale = 0f, displayDensity = 3.0f))
        assertEquals(0, computeCssScrollTarget(physicalY = 0, viewScale = 3.0f, displayDensity = 3.0f))
        assertEquals(0, computeCssScrollTarget(physicalY = -50, viewScale = 3.0f, displayDensity = 3.0f))
    }

    @Test
    fun shouldFallbackCssScrollPreventsMultiplyingScrollPositionOnHighDpiDevices() {
        // On a 3.0x device, physical Y = 4500 corresponds to window.scrollY = 1500 CSS px.
        val cssTarget = computeCssScrollTarget(physicalY = 4500, viewScale = 3.0f, displayDensity = 3.0f)
        assertFalse(shouldFallbackCssScroll(currentCssY = 1500f, targetCssY = cssTarget))
        assertFalse(shouldFallbackCssScroll(currentCssY = 1499.5f, targetCssY = cssTarget))
        assertTrue(shouldFallbackCssScroll(currentCssY = 0f, targetCssY = cssTarget))
        assertTrue(shouldFallbackCssScroll(currentCssY = 1200f, targetCssY = cssTarget))
    }
}
