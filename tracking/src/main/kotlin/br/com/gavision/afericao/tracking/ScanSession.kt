package br.com.gavision.afericao.tracking

import kotlin.math.max

/** Quanto do corpo a pose enxerga. Ordem importa: FULL > TORSO > NONE. */
enum class BodyCoverage {
    NONE,
    TORSO,
    FULL,
    ;

    companion object {
        private const val MIN_VISIBILITY = 0.5
        private val SHOULDERS = listOf(11, 12)
        private val HIPS = listOf(23, 24)
        private val LEGS = listOf(25, 26, 27, 28)

        fun of(pose: PoseObservation?): BodyCoverage {
            if (pose == null || pose.landmarks.size < PoseObservation.LANDMARK_COUNT) return NONE

            fun seen(ids: List<Int>) =
                ids.all {
                    val l = pose.landmarks[it]
                    (l.visibility ?: 0.0) >= MIN_VISIBILITY && l.x in 0.0..1.0 && l.y in 0.0..1.0
                }
            return when {
                !seen(SHOULDERS) || !seen(HIPS) -> NONE
                seen(LEGS) -> FULL
                else -> TORSO
            }
        }
    }
}

enum class ScanStage { FACE, BODY, DONE }

/** Resultado do escaneamento. [hasFrame] vem da votacao de varios quadros; null se nao houve leitura suficiente. */
data class ScanResult(
    val body: BodyCoverage,
    val hasFrame: Boolean?,
    val frameConfidence: Double,
    val readings: Int,
)

/**
 * Progresso do escaneamento: ROSTO (mantido firme, coletando leituras de armacao) depois CORPO. Como a lente da
 * torre e fechada, o corpo conta como lido com ombros e quadril (TORSO); as pernas (FULL) sao bonus, se couberem.
 * O progresso so avanca com deteccao real; quando a condicao some, ele recua devagar.
 */
class ScanSession(
    private val faceHoldSeconds: Double = 3.0,
    private val bodyHoldSeconds: Double = 1.5,
    private val minReadings: Int = 6,
) {
    var stage = ScanStage.FACE
        private set
    var progress = 0.0
        private set
    var bestBody = BodyCoverage.NONE
        private set
    private val readings = ArrayList<EyewearReading>()
    private var lastTime: Double? = null

    fun update(
        timeSeconds: Double,
        faceOk: Boolean,
        body: BodyCoverage,
        reading: EyewearReading?,
    ) {
        val dt = lastTime?.let { (timeSeconds - it).coerceIn(0.0, MAX_DT) } ?: 0.0
        lastTime = timeSeconds
        if (body > bestBody) bestBody = body
        when (stage) {
            ScanStage.FACE -> {
                if (faceOk && reading != null) readings += reading
                progress = advance(progress, faceOk, dt, faceHoldSeconds)
                if (progress >= 1.0 && readings.size >= minReadings) next(ScanStage.BODY)
            }
            ScanStage.BODY -> {
                progress = advance(progress, body >= BodyCoverage.TORSO, dt, bodyHoldSeconds)
                if (progress >= 1.0) next(ScanStage.DONE)
            }
            ScanStage.DONE -> Unit
        }
    }

    /** Segue sem ombros e quadril visiveis; o resultado registra a cobertura real. */
    fun skipBody() {
        if (stage == ScanStage.BODY) next(ScanStage.DONE)
    }

    fun result(): ScanResult? {
        if (stage != ScanStage.DONE) return null
        if (readings.size < minReadings) return ScanResult(bestBody, null, 0.0, readings.size)
        val withFrame = readings.filter { it.hasFrame }
        val has = withFrame.size * 2 > readings.size
        val agree = if (has) withFrame else readings.filter { !it.hasFrame }
        val confidence = agree.map { it.confidence }.average() * agree.size / readings.size
        return ScanResult(bestBody, has, confidence, readings.size)
    }

    private fun next(s: ScanStage) {
        stage = s
        progress = if (s == ScanStage.DONE) 1.0 else 0.0
    }

    private fun advance(
        p: Double,
        ok: Boolean,
        dt: Double,
        hold: Double,
    ) = if (ok) (p + dt / hold).coerceAtMost(1.0) else max(0.0, p - dt * DECAY / hold)

    private companion object {
        const val MAX_DT = 0.25
        const val DECAY = 1.5
    }
}
