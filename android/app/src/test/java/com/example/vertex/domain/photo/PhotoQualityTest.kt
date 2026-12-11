package com.example.vertex.domain.photo

import com.example.vertex.domain.model.PhotoIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoQualityTest {
    private fun checker(w: Int, h: Int, a: Int, b: Int) = IntArray(w * h) { i -> if ((i % w + i / w) % 2 == 0) a else b }

    private fun assess(gray: IntArray, w: Int, h: Int, storedW: Int = 1200, storedH: Int = 900) =
        PhotoQuality.assess(storedW, storedH, gray, w, h)

    @Test fun `thresholds match the server`() {
        assertEquals(480, PhotoQuality.MIN_SIDE)
        assertEquals(60.0, PhotoQuality.BLUR_THRESHOLD, 0.0)
        assertEquals(55.0, PhotoQuality.DARK_THRESHOLD, 0.0)
        assertEquals(210.0, PhotoQuality.BRIGHT_THRESHOLD, 0.0)
        assertEquals(640, PhotoQuality.PROBE_SIDE)
        assertEquals(1600, PhotoQuality.MAX_SIDE)
    }

    @Test fun `luma equals PIL grayscale conversion`() {
        assertEquals(255, PhotoQuality.luma(255, 255, 255))
        assertEquals(0, PhotoQuality.luma(0, 0, 0))
        assertEquals(76, PhotoQuality.luma(255, 0, 0))
        assertEquals(150, PhotoQuality.luma(0, 255, 0))
        assertEquals(29, PhotoQuality.luma(0, 0, 255))
        assertEquals(141, PhotoQuality.luma(100, 150, 200))
    }

    @Test fun `laplacian variance and brightness equal the reference computed with the server formula`() {
        val gray = intArrayOf(
            126, 223, 44, 245, 138, 251, 24, 113, 86, 215, 196, 173, 226, 115, 48, 169, 46, 207, 92, 101, 58, 235, 72, 225,
            6, 199, 244, 29, 146, 99, 96, 25, 222, 191, 140, 213, 234, 219, 120, 81, 182, 183, 36, 141, 66, 83, 144, 137,
        )
        val m = PhotoQuality.metrics(gray, width = 8, height = 6)
        assertEquals(97742.22222222223, m.blur, 1e-6)
        assertEquals(138.83333333333334, m.brightness, 1e-9)
    }

    @Test fun `probe fits 640 and never upscales`() {
        assertEquals(640 to 480, PhotoQuality.probeSize(1600, 1200))
        assertEquals(300 to 200, PhotoQuality.probeSize(300, 200))
        assertEquals(128 to 640, PhotoQuality.probeSize(250, 1250))
    }

    @Test fun `stored size fits 1600 and never upscales`() {
        assertEquals(1600 to 1200, PhotoQuality.storedSize(4000, 3000))
        assertEquals(800 to 600, PhotoQuality.storedSize(800, 600))
        assertEquals(900 to 1600, PhotoQuality.storedSize(1800, 3200))
    }

    @Test fun `sharp evenly lit photo passes`() {
        assertTrue(assess(checker(64, 48, 60, 200), 64, 48).isEmpty())
    }

    @Test fun `flat image is blurry`() {
        assertEquals(setOf(PhotoIssue.BLURRY), assess(IntArray(64 * 48) { 128 }, 64, 48))
    }

    @Test fun `dark sharp image is too dark only`() {
        assertEquals(setOf(PhotoIssue.TOO_DARK), assess(checker(64, 48, 0, 40), 64, 48))
    }

    @Test fun `bright sharp image is too bright only`() {
        assertEquals(setOf(PhotoIssue.TOO_BRIGHT), assess(checker(64, 48, 200, 255), 64, 48))
    }

    @Test fun `black frame is both blurry and dark`() {
        assertEquals(setOf(PhotoIssue.BLURRY, PhotoIssue.TOO_DARK), assess(IntArray(64 * 48), 64, 48))
    }

    @Test fun `small side is reported even if the picture is fine`() {
        val issues = assess(checker(64, 48, 60, 200), 64, 48, storedW = 479, storedH = 900)
        assertEquals(setOf(PhotoIssue.TOO_SMALL), issues)
        assertTrue(assess(checker(64, 48, 60, 200), 64, 48, storedW = 480, storedH = 480).isEmpty())
    }

    @Test fun `brightness boundaries are exclusive on both ends`() {
        val atDark = assess(checker(64, 48, 0, 110), 64, 48)
        val atBright = assess(checker(64, 48, 165, 255), 64, 48)
        assertTrue(atDark.isEmpty()); assertTrue(atBright.isEmpty())
    }

    @Test fun `tiny probe cannot be analysed and counts as blurry`() {
        assertEquals(setOf(PhotoIssue.BLURRY), assess(intArrayOf(120, 130, 125, 128), 2, 2))
    }
}
