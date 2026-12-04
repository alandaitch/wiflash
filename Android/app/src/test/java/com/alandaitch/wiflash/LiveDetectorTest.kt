package com.alandaitch.wiflash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de la lectura en vivo: dos lecturas iguales, cuatro vacías y un cuadro por vez. */
class LiveDetectorTest {
    private val home = WiFiCredentials("CasaPerez", "mate2024!")
    private val office = WiFiCredentials("Oficina", "oficina2026")

    @Test
    fun needsTwoEqualReadingsInARow() {
        val detector = LiveDetector()
        assertNull(detector.update(home))
        assertEquals(LiveDetector.Event.DETECTED, detector.update(home))
    }

    @Test
    fun differentReadingsDoNotDetect() {
        val detector = LiveDetector()
        assertNull(detector.update(home))
        assertNull(detector.update(office))
        assertEquals(LiveDetector.Event.DETECTED, detector.update(office))
    }

    @Test
    fun emptyReadingBreaksTheStreak() {
        val detector = LiveDetector()
        assertNull(detector.update(home))
        assertNull(detector.update(null))
        assertNull(detector.update(home))
        assertEquals(LiveDetector.Event.DETECTED, detector.update(home))
    }

    @Test
    fun reportsTheSameNetworkOnce() {
        val detector = LiveDetector()
        detector.update(home)
        detector.update(home)
        assertNull(detector.update(home))
        assertNull(detector.update(home))
    }

    @Test
    fun losesAfterFourEmptyReadings() {
        val detector = LiveDetector()
        detector.update(home)
        detector.update(home)
        assertNull(detector.update(null))
        assertNull(detector.update(null))
        assertNull(detector.update(null))
        assertEquals(LiveDetector.Event.LOST, detector.update(null))
        assertNull(detector.update(null))
    }

    @Test
    fun aReadingResetsTheEmptyCount() {
        val detector = LiveDetector()
        detector.update(home)
        detector.update(home)
        repeat(3) { detector.update(null) }
        assertNull(detector.update(home))
        repeat(3) { assertNull(detector.update(null)) }
        assertEquals(LiveDetector.Event.LOST, detector.update(null))
    }

    @Test
    fun emptyReadingsWithoutDetectionDoNotReportLost() {
        val detector = LiveDetector()
        repeat(6) { assertNull(detector.update(null)) }
    }

    @Test
    fun resetForgetsTheReportedNetwork() {
        val detector = LiveDetector()
        detector.update(home)
        detector.update(home)
        detector.reset()
        assertNull(detector.update(home))
        assertEquals(LiveDetector.Event.DETECTED, detector.update(home))
    }

    @Test
    fun throttleReadsOneFrameAtATime() {
        val throttle = FrameThrottle(intervalMillis = 400)
        assertTrue(throttle.tryBegin(now = 0))
        assertFalse(throttle.tryBegin(now = 1_000))
        throttle.finish(now = 1_000)
        assertFalse(throttle.tryBegin(now = 1_399))
        assertTrue(throttle.tryBegin(now = 1_400))
    }
}
