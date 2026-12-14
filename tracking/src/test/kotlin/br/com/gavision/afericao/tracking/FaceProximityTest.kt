package br.com.gavision.afericao.tracking

import br.com.gavision.afericao.core.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FaceProximityTest {
    private fun face(eyeSpanFraction: Double): FaceObservation {
        val half = eyeSpanFraction / 2
        val lms =
            List(FaceMesh.LANDMARK_COUNT) {
                when (it) {
                    FaceMesh.EYE_OUTER_IMAGE_LEFT -> Landmark(0.5 - half, 0.4)
                    FaceMesh.EYE_OUTER_IMAGE_RIGHT -> Landmark(0.5 + half, 0.4)
                    else -> Landmark(0.5, 0.5)
                }
            }
        return FaceObservation(lms, null, emptyMap(), 1000, 1000)
    }

    @Test
    fun eyeSpanIsFractionOfImageWidth() {
        assertEquals(0.2, FaceProximity.eyeSpan(face(0.2)), 1e-9)
    }

    @Test
    fun distanceScalesInverselyWithSpan() {
        assertEquals(90.0, FaceProximity.estimateCm(90.0, 0.10, 0.10), 1e-9)
        assertEquals(45.0, FaceProximity.estimateCm(90.0, 0.10, 0.20), 1e-9)
        assertEquals(180.0, FaceProximity.estimateCm(90.0, 0.10, 0.05), 1e-9)
        assertTrue(FaceProximity.estimateCm(90.0, 0.10, 0.0).isInfinite())
    }

    @Test
    fun motionIsNormalisedByScaleAndZeroWhenStill() {
        val m = LandmarkMotion()
        val a = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0))
        assertEquals(0.0, m.update(a, 100.0))
        assertEquals(0.0, m.update(a, 100.0))
        val b = a.map { Vec2(it.x + 5.0, it.y) }
        assertEquals(0.05, m.update(b, 100.0), 1e-9)
    }
}
