package br.com.gavision.afericao.tracking

import br.com.gavision.afericao.core.Vec2
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class EyewearDetectorTest {
    private class Img(override val width: Int, override val height: Int, val px: IntArray) : GrayImage {
        override fun at(
            x: Int,
            y: Int,
        ) = px[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]
    }

    private val pts =
        mapOf(
            FaceMesh.EYE_OUTER_IMAGE_LEFT to Vec2(110.0, 200.0),
            FaceMesh.EYE_INNER_IMAGE_LEFT to Vec2(170.0, 200.0),
            FaceMesh.EYE_INNER_IMAGE_RIGHT to Vec2(230.0, 200.0),
            FaceMesh.EYE_OUTER_IMAGE_RIGHT to Vec2(290.0, 200.0),
        )

    /** Pele lisa com ruido leve, olhos e sobrancelhas escuros; opcionalmente aros e ponte de armacao. */
    private fun scene(
        frame: Boolean,
        sun: Boolean = false,
    ): Img {
        val w = 400
        val h = 400
        val rnd = Random(7)
        val px = IntArray(w * h) { 175 + rnd.nextInt(-4, 5) }

        fun dark(
            x0: Int,
            x1: Int,
            y0: Int,
            y1: Int,
            c: Int,
        ) {
            for (y in y0..y1) for (x in x0..x1) px[y * w + x] = c
        }
        for (cx in listOf(140, 260)) dark(cx - 18, cx + 18, 195, 205, 70) // olhos
        for (cx in listOf(140, 260)) dark(cx - 25, cx + 25, 165, 170, 90) // sobrancelhas
        if (frame) {
            for (cx in listOf(140, 260)) {
                dark(cx - 42, cx + 42, 242, 248, 50) // aro inferior
                dark(cx - 42, cx + 42, 158, 162, 50) // aro superior
                dark(cx - 44, cx - 40, 160, 246, 50)
                dark(cx + 40, cx + 44, 160, 246, 50)
            }
            dark(195, 205, 188, 196, 50) // ponte
        }
        if (sun) for (cx in listOf(140, 260)) dark(cx - 42, cx + 42, 165, 245, 30)
        return Img(w, h, px)
    }

    private fun read(img: Img) = EyewearDetector.analyze(img) { pts.getValue(it) }

    @Test
    fun bareFaceIsNotFlagged() {
        val r = assertNotNull(read(scene(false)))
        assertTrue(!r.hasFrame, "bridge=${r.bridge} rim=${r.rim}")
    }

    @Test
    fun frameIsDetected() {
        val r = assertNotNull(read(scene(true)))
        assertTrue(r.hasFrame, "bridge=${r.bridge} rim=${r.rim}")
        assertTrue(r.confidence > 0.5)
    }

    @Test
    fun sunglassesAreDetectedByDarkness() {
        val r = assertNotNull(read(scene(true, sun = true)))
        assertTrue(r.hasFrame && r.darkness < EyewearDetector.DARK_THRESHOLD, "dark=${r.darkness}")
    }

    @Test
    fun tooSmallFaceIsRejected() {
        val tiny = pts.mapValues { Vec2(it.value.x / 100, it.value.y / 100) }
        assertEquals(null, EyewearDetector.analyze(scene(false)) { tiny.getValue(it) })
    }
}
