package br.com.gavision.afericao.torre

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import br.com.gavision.afericao.camera.DebugState
import br.com.gavision.afericao.tracking.BodyCoverage
import br.com.gavision.afericao.tracking.ScanStage
import br.com.gavision.afericao.vision.Connectors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val FACE_OVAL =
    intArrayOf(
        10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400, 377,
        152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67, 109,
    )

private val BONES =
    listOf(
        11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16, 11 to 23, 12 to 24, 23 to 24, 23 to 25, 25 to 27,
        24 to 26, 26 to 28, 27 to 29, 29 to 31, 28 to 30, 30 to 32, 27 to 31, 28 to 32,
    )

private const val MIN_VIS = 0.5

/** Estado do escaneamento que o desenho precisa. */
class ScanUi(
    val stage: ScanStage,
    val progress: Float,
    val body: BodyCoverage,
)

/** Mapeia o quadro (normalizado 0..1) para a tela: preenche cortando e espelha, como a imagem exibida. */
internal class FrameMap(val w: Float, val h: Float, bw: Float, bh: Float) {
    private val sc = max(w / bw, h / bh)
    private val ox = (w - bw * sc) / 2f
    private val oy = (h - bh * sc) / 2f
    private val fw = bw * sc
    private val fh = bh * sc

    fun at(
        nx: Double,
        ny: Double,
    ) = Offset(w - (ox + nx.toFloat() * fw), oy + ny.toFloat() * fh)
}

/** [phase] 0..1 em loop continuo; [px] e o tamanho de 1dp em pixels. */
fun DrawScope.drawScan(
    s: DebugState,
    ui: ScanUi,
    phase: Float,
    px: Float,
) {
    val map = FrameMap(size.width, size.height, s.bitmap.width.toFloat(), s.bitmap.height.toFloat())
    val faceStage = ui.stage == ScanStage.FACE
    s.face?.let { f -> drawFace(f.landmarks.map { l -> map.at(l.x, l.y) }, faceStage, ui.progress, px) }
    s.pose?.takeIf { !faceStage }?.let {
        drawBody(
            it.landmarks.map {
                    l ->
                Triple(map.at(l.x, l.y), l.visibility ?: 0.0, l)
            },
            ui.body,
            ui.stage == ScanStage.BODY,
            phase,
            px,
        )
    }
}

private const val BAND_FRACTION = 0.12f

/**
 * Escaneamento do rosto: a faixa de luz desce da testa ao queixo no ritmo da leitura real ([progress]) e deixa para
 * trás a malha facial e os tracos de olhos, sobrancelhas e boca. Fora do rosto, a imagem fica suavizada.
 */
private fun DrawScope.drawFace(
    pts: List<Offset>,
    scanning: Boolean,
    progress: Float,
    px: Float,
) {
    val ring = FACE_OVAL.map { pts[it] }
    val top = ring.minOf { it.y }
    val bottom = ring.maxOf { it.y }
    val left = ring.minOf { it.x }
    val right = ring.maxOf { it.x }
    val oval =
        Path().apply {
            ring.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            close()
        }
    val reach = if (scanning) progress else 1f
    val sweepY = top + (bottom - top) * reach
    val band = (bottom - top) * BAND_FRACTION
    if (scanning) {
        val scrim =
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                addPath(oval)
            }
        drawPath(scrim, Color.White.copy(alpha = 0.5f))
    }
    val far = Path()
    val near = Path()
    for ((a, b) in Connectors.tesselation) {
        val p = pts[a]
        val q = pts[b]
        val my = (p.y + q.y) / 2f
        if (my > sweepY) continue
        val target = if (scanning && sweepY - my < band) near else far
        target.moveTo(p.x, p.y)
        target.lineTo(q.x, q.y)
    }
    drawPath(far, Color.White.copy(alpha = if (scanning) 0.6f else 0.18f), style = Stroke(1f * px))
    if (!scanning) return
    drawPath(near, Ga.Brand.copy(alpha = 0.75f), style = Stroke(1f * px))
    val features = Path()
    for ((a, b) in Connectors.eyes + Connectors.brows + Connectors.lips + Connectors.irises) {
        if ((pts[a].y + pts[b].y) / 2f > sweepY) continue
        features.moveTo(pts[a].x, pts[a].y)
        features.lineTo(pts[b].x, pts[b].y)
    }
    drawPath(features, Color.White, style = Stroke(5f * px, cap = StrokeCap.Round))
    drawPath(features, Ga.Brand, style = Stroke(2.4f * px, cap = StrokeCap.Round))
    clipPath(oval) {
        val glow =
            Brush.verticalGradient(
                listOf(Color.Transparent, Ga.Brand.copy(alpha = 0.4f), Color.Transparent),
                sweepY - band,
                sweepY + band,
            )
        drawRect(glow, Offset(left, sweepY - band), Size(right - left, band * 2f))
        drawLine(Color.White, Offset(left, sweepY), Offset(right, sweepY), 4f * px)
        drawLine(Ga.Brand, Offset(left, sweepY), Offset(right, sweepY), 2f * px)
    }
    drawPath(oval, Color.White.copy(alpha = 0.7f), style = Stroke(2f * px))
}

private fun DrawScope.drawBody(
    pts: List<Triple<Offset, Double, Any>>,
    coverage: BodyCoverage,
    active: Boolean,
    phase: Float,
    px: Float,
) {
    val tone = if (coverage >= BodyCoverage.TORSO) Ga.Good else Ga.Brand
    val alpha = if (active) 1f else 0.45f
    val vis = pts.map { it.second >= MIN_VIS }
    for ((a, b) in BONES) {
        if (a >= pts.size || b >= pts.size || !vis[a] || !vis[b]) continue
        drawLine(Color.White.copy(alpha = 0.8f * alpha), pts[a].first, pts[b].first, 9f * px, StrokeCap.Round)
        drawLine(tone.copy(alpha = alpha), pts[a].first, pts[b].first, 4.5f * px, StrokeCap.Round)
    }
    val pulse = 1f + 0.25f * sin(phase * 6.2832f)
    for (i in 11 until min(pts.size, 33)) {
        if (!vis[i]) continue
        drawCircle(Color.White, 8f * px * pulse, pts[i].first)
        drawCircle(tone, 5f * px, pts[i].first)
    }
    if (active) {
        val seen = pts.filterIndexed { i, _ -> vis[i] }.map { it.first }
        if (seen.size > 4) {
            brackets(
                Offset(
                    seen.minOf {
                        it.x
                    } - 24f * px,
                    seen.minOf {
                        it.y
                    } - 24f * px,
                ),
                Offset(seen.maxOf { it.x } + 24f * px, seen.maxOf { it.y } + 24f * px),
                30f * px,
                tone,
                4f * px,
            )
        }
    }
}

private fun DrawScope.brackets(
    tl: Offset,
    br: Offset,
    len: Float,
    color: Color,
    width: Float,
) {
    val st = Stroke(width, cap = StrokeCap.Round)

    fun l(
        o: Offset,
        dx: Float,
        dy: Float,
    ) {
        drawLine(color, o, Offset(o.x + dx, o.y), st.width, StrokeCap.Round)
        drawLine(color, o, Offset(o.x, o.y + dy), st.width, StrokeCap.Round)
    }
    l(tl, len, len)
    l(Offset(br.x, tl.y), -len, len)
    l(Offset(tl.x, br.y), len, -len)
    l(br, -len, -len)
}
