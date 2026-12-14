@file:Suppress("MagicNumber")

package br.com.gavision.afericao.tracking

import br.com.gavision.afericao.core.Vec2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Imagem em tons de cinza (0..255). Coordenadas fora da imagem sao ajustadas para a borda. */
interface GrayImage {
    val width: Int
    val height: Int

    fun at(
        x: Int,
        y: Int,
    ): Int
}

/**
 * Leitura de um quadro. [bridge] e [rim] sao a forca de borda (ponte do nariz e borda inferior dos aros) em
 * multiplos da textura tipica da pele do proprio rosto: sem armacao ficam perto de 1, com armacao sobem.
 * [darkness] e a razao entre a luminancia da regiao dos olhos e a da bochecha (oculos escuros < 0,4).
 */
data class EyewearReading(
    val bridge: Double,
    val rim: Double,
    val darkness: Double,
    val hasFrame: Boolean,
    val confidence: Double,
)

/**
 * Detector HEURISTICO de armacao de oculos a partir das bordas, no referencial do proprio rosto (alinhado a linha
 * dos olhos, escala = distancia entre os cantos internos). Usa os pontos do rosto do MediaPipe.
 *
 * Limites: os limiares sao premissas ajustadas em cena sintetica e em rosto sem armacao; precisam ser validados com
 * fotos reais de armacoes (aro fino, sem aro, lente transparente com reflexo). Por isso a UI combina varios quadros
 * e permite ao operador corrigir. Nao e um classificador treinado.
 */
object EyewearDetector {
    const val BRIDGE_THRESHOLD = 2.4
    const val RIM_THRESHOLD = 2.8
    const val DARK_THRESHOLD = 0.40

    private const val MIN_EYE_PX = 8.0
    private const val MIN_BASE = 2.0
    private const val SUNGLASS_CONFIDENCE = 0.9

    fun analyze(
        img: GrayImage,
        point: (Int) -> Vec2,
    ): EyewearReading? {
        val frame = FaceFrame.from(img, point) ?: return null
        val face = frame.sample(-1.5, 1.5, -1.0, 1.7, frame::gradient)
        if (face.isEmpty()) return null
        val base = max(percentile(face, 0.5), MIN_BASE)
        val bridgeSamples = frame.sample(-0.30, 0.30, -0.10, 0.30, frame::gradient)
        val rimLeft = frame.sample(-frame.eyeU - 0.5, -frame.eyeU + 0.5, 0.45, 0.80, frame::gradient)
        val rimRight = frame.sample(frame.eyeU - 0.5, frame.eyeU + 0.5, 0.45, 0.80, frame::gradient)
        if (bridgeSamples.isEmpty() || rimLeft.isEmpty() || rimRight.isEmpty()) return null
        val bridge = percentile(bridgeSamples, 0.92) / base
        val rim = (percentile(rimLeft, 0.9) + percentile(rimRight, 0.9)) / 2 / base
        return classify(bridge, rim, frame.darkness())
    }

    private fun classify(
        bridge: Double,
        rim: Double,
        darkness: Double,
    ): EyewearReading {
        val combined = min(bridge / BRIDGE_THRESHOLD, rim / RIM_THRESHOLD)
        val sunglasses = darkness < DARK_THRESHOLD
        val has = combined >= 1.0 || sunglasses
        val margin = if (has) combined - 1.0 else 1.0 - combined
        val confidence = if (sunglasses) SUNGLASS_CONFIDENCE else (0.5 + 0.5 * margin).coerceIn(0.5, 1.0)
        return EyewearReading(bridge, rim, darkness, has, confidence)
    }

    private fun percentile(
        xs: List<Double>,
        q: Double,
    ): Double = xs.sorted()[min(xs.size - 1, (xs.size * q).toInt())]

    /** Referencial do rosto: origem entre os cantos internos, eixo u pela linha dos olhos, unidade = d. */
    private class FaceFrame(
        val img: GrayImage,
        val origin: Vec2,
        val u: Vec2,
        val v: Vec2,
        val d: Double,
        val eyeU: Double,
    ) {
        private val step = max(1, (d / 28.0).toInt())

        fun at(
            uu: Double,
            vv: Double,
        ) = Vec2(origin.x + u.x * uu * d + v.x * vv * d, origin.y + u.y * uu * d + v.y * vv * d)

        fun gradient(p: Vec2): Double {
            val x = p.x.toInt()
            val y = p.y.toInt()
            val gx = img.at(x + step, y) - img.at(x - step, y)
            val gy = img.at(x, y + step) - img.at(x, y - step)
            return sqrt((gx * gx + gy * gy).toDouble()) / (2 * step)
        }

        private fun inside(p: Vec2) = p.x >= 0 && p.y >= 0 && p.x < img.width && p.y < img.height

        fun luminance(p: Vec2): Double = img.at(p.x.toInt(), p.y.toInt()).toDouble()

        /** Amostra uma grade na regiao (em unidades do rosto); vazia se qualquer ponto sai da imagem. */
        fun sample(
            u0: Double,
            u1: Double,
            v0: Double,
            v1: Double,
            f: (Vec2) -> Double,
        ): List<Double> {
            val out = ArrayList<Double>()
            for (i in 0..GRID) {
                for (j in 0..GRID) {
                    val p = at(u0 + (u1 - u0) * i / GRID, v0 + (v1 - v0) * j / GRID)
                    if (!inside(p)) return emptyList()
                    out += f(p)
                }
            }
            return out
        }

        /** Luminancia da regiao dos olhos sobre a das bochechas (oculos escuros dao valor baixo). */
        fun darkness(): Double {
            val eyes = both(-0.4, 0.4, -0.2, 0.3, ::luminance)
            val cheeks = both(-0.3, 0.3, 1.0, 1.4, ::luminance)
            if (eyes.isEmpty() || cheeks.isEmpty()) return 1.0
            return eyes.average() / max(cheeks.average(), 1.0)
        }

        /** A mesma regiao ao redor de cada olho (centros em -eyeU e +eyeU). */
        private fun both(
            du0: Double,
            du1: Double,
            v0: Double,
            v1: Double,
            f: (Vec2) -> Double,
        ) = sample(-eyeU + du0, -eyeU + du1, v0, v1, f) + sample(eyeU + du0, eyeU + du1, v0, v1, f)

        companion object {
            private const val GRID = 14

            fun from(
                img: GrayImage,
                point: (Int) -> Vec2,
            ): FaceFrame? {
                val innerL = point(FaceMesh.EYE_INNER_IMAGE_LEFT)
                val innerR = point(FaceMesh.EYE_INNER_IMAGE_RIGHT)
                val outerL = point(FaceMesh.EYE_OUTER_IMAGE_LEFT)
                val outerR = point(FaceMesh.EYE_OUTER_IMAGE_RIGHT)
                val d = innerL.distanceTo(innerR)
                val axis = outerR - outerL
                val len = hypot(axis.x, axis.y)
                if (d < MIN_EYE_PX || len < 1e-6) return null
                val u = Vec2(axis.x / len, axis.y / len)
                val eyeU = innerR.distanceTo(outerR) / d / 2
                return FaceFrame(img, innerL.midpoint(innerR), u, Vec2(-u.y, u.x), d, eyeU)
            }
        }
    }
}
