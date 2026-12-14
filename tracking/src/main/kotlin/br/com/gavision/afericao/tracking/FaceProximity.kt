package br.com.gavision.afericao.tracking

import br.com.gavision.afericao.core.Vec2
import kotlin.math.hypot

/**
 * Proximidade pelo tamanho do rosto na imagem. Sem calibracao de camera nao ha como converter para cm; entao a torre
 * guarda a largura dos olhos (fracao da largura da imagem) medida na distancia de ativacao e compara: a distancia
 * varia na proporcao inversa da largura. A diferenca de tamanho de rosto entre pessoas (alguns %) e premissa declarada.
 */
object FaceProximity {
    private val MOTION_POINTS =
        intArrayOf(
            FaceMesh.NOSE_TIP,
            FaceMesh.CHIN,
            FaceMesh.EYE_OUTER_IMAGE_LEFT,
            FaceMesh.EYE_OUTER_IMAGE_RIGHT,
            FaceMesh.FACE_SIDE_A,
            FaceMesh.FACE_SIDE_B,
        )

    /** Distancia entre os cantos externos dos olhos, como fracao da largura da imagem. */
    fun eyeSpan(face: FaceObservation): Double {
        val a = face.pixel(FaceMesh.EYE_OUTER_IMAGE_LEFT)
        val b = face.pixel(FaceMesh.EYE_OUTER_IMAGE_RIGHT)
        return hypot(b.x - a.x, b.y - a.y) / face.imageWidth
    }

    /** Distancia estimada (cm) dado o par de referencia (distancia, largura) medido na calibracao. */
    fun estimateCm(
        referenceCm: Double,
        referenceSpan: Double,
        span: Double,
    ): Double = if (span <= 0.0) Double.POSITIVE_INFINITY else referenceCm * referenceSpan / span

    /** Pontos do rosto usados para medir movimento, em pixels. */
    fun motionPoints(face: FaceObservation): List<Vec2> = MOTION_POINTS.map { face.pixel(it) }
}

/** Movimento medio dos pontos entre chamadas, em larguras de olhos (independe da distancia e do fundo). */
class LandmarkMotion {
    private var prev: List<Vec2>? = null

    fun reset() {
        prev = null
    }

    fun update(
        points: List<Vec2>,
        scalePx: Double,
    ): Double {
        val p = prev
        prev = points
        if (p == null || p.size != points.size || scalePx <= 0.0) return 0.0
        return points.indices.map { points[it].distanceTo(p[it]) }.average() / scalePx
    }
}
