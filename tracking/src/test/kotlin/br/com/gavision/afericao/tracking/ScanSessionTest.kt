package br.com.gavision.afericao.tracking

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScanSessionTest {
    private fun reading(has: Boolean) = EyewearReading(1.0, 1.0, 1.0, has, 0.8)

    private fun pose(visible: Set<Int>) =
        PoseObservation(
            List(PoseObservation.LANDMARK_COUNT) { PoseLandmark(0.5, 0.5, 0.0, if (it in visible) 0.9 else 0.1, 1.0) },
            960,
            1280,
        )

    @Test
    fun presenceNeedsHoldToWakeAndGraceToSleep() {
        val g = PresenceGate(0.8, 3.0)
        assertFalse(g.update(0.0, true))
        assertFalse(g.update(0.5, true))
        assertTrue(g.update(0.9, true))
        assertTrue(g.update(2.0, false))
        assertTrue(g.update(3.8, false))
        assertFalse(g.update(4.0, false))
    }

    @Test
    fun passingByDoesNotWake() {
        val g = PresenceGate(0.8, 3.0)
        g.update(0.0, true)
        g.update(0.4, true)
        g.update(0.6, false)
        assertFalse(g.update(1.2, true))
    }

    @Test
    fun bodyCoverageFromPose() {
        assertEquals(BodyCoverage.NONE, BodyCoverage.of(null))
        assertEquals(BodyCoverage.NONE, BodyCoverage.of(pose(setOf(11, 12))))
        assertEquals(BodyCoverage.TORSO, BodyCoverage.of(pose(setOf(11, 12, 23, 24))))
        assertEquals(BodyCoverage.FULL, BodyCoverage.of(pose(setOf(11, 12, 23, 24, 25, 26, 27, 28))))
    }

    @Test
    fun scanGoesFaceThenBodyThenDoneWithMajorityVote() {
        val s = ScanSession()
        var t = 0.0
        while (s.stage == ScanStage.FACE && t < 10) {
            s.update(t, true, BodyCoverage.NONE, reading(true))
            t += 0.1
        }
        assertEquals(ScanStage.BODY, s.stage)
        assertNull(s.result())
        while (s.stage == ScanStage.BODY && t < 20) {
            s.update(t, true, BodyCoverage.FULL, null)
            t += 0.1
        }
        val r = assertNotNull(s.result())
        assertEquals(true, r.hasFrame)
        assertEquals(BodyCoverage.FULL, r.body)
    }

    @Test
    fun progressDecaysWhenFaceIsLostAndSkipKeepsRealCoverage() {
        val s = ScanSession()
        for (i in 0..10) s.update(i * 0.1, true, BodyCoverage.NONE, reading(false))
        val before = s.progress
        s.update(1.2, false, BodyCoverage.NONE, null)
        s.update(1.4, false, BodyCoverage.NONE, null)
        assertTrue(s.progress < before)
        var t = 2.0
        while (s.stage == ScanStage.FACE && t < 12) {
            s.update(t, true, BodyCoverage.TORSO, reading(false))
            t += 0.1
        }
        s.skipBody()
        val r = assertNotNull(s.result())
        assertEquals(false, r.hasFrame)
        assertEquals(BodyCoverage.TORSO, r.body)
    }
}
