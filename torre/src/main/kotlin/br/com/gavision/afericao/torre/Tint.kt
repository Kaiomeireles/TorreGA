package br.com.gavision.afericao.torre

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import br.com.gavision.afericao.camera.DebugState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Tecnologias do roadmap. So as marcadas como prontas abrem; as outras aparecem como "em breve". */
internal enum class Tech(
    val label: String,
    val tagline: String,
    val perks: List<String>,
    val accent: Color,
    val image: Int,
    val ready: Boolean,
) {
    TINT(
        "Coloração",
        "Escolha a cor da sua lente",
        listOf("Total ou degradê", "8 cores", "Comparar com e sem"),
        Color(0xFFD97A2B),
        R.drawable.oculos_coloracao,
        true,
    ),
    PHOTO(
        "Fotossensíveis",
        "Lentes que escurecem com a luz",
        listOf("Escurece e clareia", "Interno e externo"),
        Color(0xFF5B5F6B),
        R.drawable.oculos_fotossensiveis,
        false,
    ),
    MIRRORED(
        "Espelhadas",
        "Reflexos que mudam o visual",
        listOf("7 cores de espelho", "Intensidade"),
        Color(0xFF1E9BE0),
        R.drawable.oculos_espelhadas,
        false,
    ),
    AR(
        "Antirreflexo",
        "Menos reflexo, olhos à mostra",
        listOf("Residual verde", "Residual azul", "Residual violeta"),
        Color(0xFF2FB38A),
        R.drawable.oculos_antirreflexo,
        false,
    ),
    POLAR(
        "Polarizadas",
        "Sem o brilho da água e do asfalto",
        listOf("Com e sem", "Divisória deslizante"),
        Color(0xFF2B4BBF),
        R.drawable.oculos_polarizadas,
        false,
    ),
    BLENDED(
        "Blended",
        "Borda da lente sem marca",
        listOf("Com e sem", "Vista lateral"),
        Color(0xFFE08A8A),
        R.drawable.oculos_blended,
        false,
    ),
    THICK(
        "Espessuras",
        "Veja a lente mais fina para você",
        listOf("Índices 1.50 a 1.74", "Frontal e lateral"),
        Color(0xFF6B5BD6),
        R.drawable.oculos_espessuras,
        false,
    ),
    ASPHERIC(
        "Esféricas e asféricas",
        "A curvatura muda o seu olhar",
        listOf("Perfil da lente", "Biasféricas"),
        Color(0xFFD4A62A),
        R.drawable.oculos_asfericas,
        false,
    ),
    AMETROPIA(
        "Ametropias",
        "Entenda como cada olho enxerga",
        listOf("Miopia", "Hipermetropia", "Astigmatismo"),
        Color(0xFF8A5A2B),
        R.drawable.oculos_ametropias,
        false,
    ),
    BIFOCAL(
        "Bifocais",
        "O segmento certo na lente",
        listOf("Flat Top", "Executive", "Invisível"),
        Color(0xFF3C4350),
        R.drawable.oculos_bifocais,
        false,
    ),
    PROGRESSIVE(
        "Multifocais",
        "Longe, meio e perto sem corte",
        listOf("Campos de visão", "Mapa óptico"),
        Color(0xFFD6006E),
        R.drawable.oculos_multifocais,
        false,
    ),
    OCCUPATIONAL(
        "Ocupacionais",
        "Feitas para o trabalho e as telas",
        listOf("Computador", "Celular", "Leitura"),
        Color(0xFF3A6FD8),
        R.drawable.oculos_ocupacionais,
        false,
    ),
    VISAGISM(
        "Visagismo",
        "A armação que valoriza o seu rosto",
        listOf("Formato do rosto", "Cores"),
        Color(0xFFC2185B),
        R.drawable.oculos_visagismo,
        false,
    ),
}

internal class TintColor(val name: String, val color: Color)

internal val TINT_COLORS =
    listOf(
        TintColor("Marrom", Color(0xFF6B4A2B)),
        TintColor("Cinza", Color(0xFF6F6F78)),
        TintColor("Verde", Color(0xFF3D7A56)),
        TintColor("Azul", Color(0xFF3F5E8C)),
        TintColor("Rosa", Color(0xFFD6477F)),
        TintColor("Violeta", Color(0xFF7B4BA6)),
        TintColor("Amarelo", Color(0xFFC9A227)),
        TintColor("Laranja", Color(0xFFD1752B)),
    )

internal enum class TintMode(val label: String) { TOTAL("Total"), GRADIENT("Degradê") }

/** Escolhas do cliente na Coloracao. */
internal data class TintSpec(
    val color: Int = 0,
    val mode: TintMode = TintMode.TOTAL,
    val strength: Float = 0.55f,
    val gradient: Float = 0.7f,
    val compare: Boolean = false,
)

/** Uma lente na tela: contorno, centro e as pontas de cima e de baixo (no eixo da cabeca). */
internal class Lens(val points: List<Offset>, val top: Offset, val bottom: Offset)

// Cantos externo/interno de cada olho na malha do MediaPipe.
private val LEFT_EYE = 33 to 133
private val RIGHT_EYE = 362 to 263
private const val LENS_W_OF_IPD = 0.80f
private const val LENS_H_OF_W = 0.76f
private const val LENS_DROP = 0.10f
private const val LENS_ROUNDNESS = 2.8f
private const val LENS_POINTS = 48
private const val MAX_ALPHA = 0.82f

/**
 * Lentes estimadas pelo rosto: tamanho proporcional a distancia entre os olhos, inclinadas com a cabeca. Nao
 * segue o contorno da armacao real (ainda nao e segmentada): e uma aproximacao, nao uma medida.
 */
internal fun lenses(
    s: DebugState,
    w: Float,
    h: Float,
): List<Lens> {
    val pts = s.face?.landmarks ?: return emptyList()
    val map = FrameMap(w, h, s.bitmap.width.toFloat(), s.bitmap.height.toFloat())

    fun center(pair: Pair<Int, Int>): Offset {
        val a = map.at(pts[pair.first].x, pts[pair.first].y)
        val b = map.at(pts[pair.second].x, pts[pair.second].y)
        return Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    val c1 = center(LEFT_EYE)
    val c2 = center(RIGHT_EYE)
    val (l, r) = if (c1.x < c2.x) c1 to c2 else c2 to c1
    val ipd = hypot(r.x - l.x, r.y - l.y)
    if (ipd < 1f) return emptyList()
    val ux = (r.x - l.x) / ipd
    val uy = (r.y - l.y) / ipd
    val vx = -uy
    val vy = ux
    val lensW = ipd * LENS_W_OF_IPD
    val lensH = lensW * LENS_H_OF_W
    return listOf(l, r).map { e ->
        val c = Offset(e.x + vx * lensH * LENS_DROP, e.y + vy * lensH * LENS_DROP)
        val ring =
            List(LENS_POINTS) { k ->
                val t = 2.0 * PI * k / LENS_POINTS
                val cs = cos(t).toFloat()
                val sn = sin(t).toFloat()
                val x = sign(cs) * abs(cs).pow(2f / LENS_ROUNDNESS) * lensW / 2f
                val y = sign(sn) * abs(sn).pow(2f / LENS_ROUNDNESS) * lensH / 2f
                Offset(c.x + ux * x + vx * y, c.y + uy * x + vy * y)
            }
        Lens(
            ring,
            Offset(c.x - vx * lensH / 2f, c.y - vy * lensH / 2f),
            Offset(c.x + vx * lensH / 2f, c.y + vy * lensH / 2f),
        )
    }
}

private fun Lens.path() =
    Path().apply {
        points.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
        close()
    }

/** Contorno das lentes, usado enquanto a torre "le" a armacao. */
internal fun DrawScope.drawLensOutline(
    ls: List<Lens>,
    alpha: Float,
    px: Float,
) {
    for (lens in ls) {
        val p = lens.path()
        drawPath(p, Ga.Brand.copy(alpha = 0.22f * alpha), style = Stroke(9f * px))
        drawPath(p, Color.White.copy(alpha = alpha), style = Stroke(4f * px))
        drawPath(p, Ga.Brand.copy(alpha = alpha), style = Stroke(2f * px))
    }
}

/**
 * Pinta as lentes. [reveal] (0..1) faz a cor entrar devagar; [split] (0..1 da largura) separa "com" e "sem" quando
 * o cliente compara.
 */
internal fun DrawScope.drawTint(
    ls: List<Lens>,
    spec: TintSpec,
    color: Color,
    reveal: Float,
    split: Float,
    px: Float,
) {
    if (ls.isEmpty()) return
    val alpha = spec.strength * MAX_ALPHA * reveal
    val paint = {
        for (lens in ls) {
            val p = lens.path()
            if (spec.mode == TintMode.TOTAL) {
                drawPath(p, color.copy(alpha = alpha))
            } else {
                val fade = spec.gradient.coerceIn(0.1f, 1f)
                drawPath(
                    p,
                    Brush.linearGradient(
                        colorStops = arrayOf(0f to color.copy(alpha = alpha), fade to color.copy(alpha = 0f), 1f to color.copy(alpha = 0f)),
                        start = lens.top,
                        end = lens.bottom,
                    ),
                )
            }
            drawPath(p, Color.White.copy(alpha = 0.5f * reveal), style = Stroke(2f * px))
        }
    }
    if (spec.compare) {
        clipRect(right = size.width * split) { paint() }
        val x = size.width * split
        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 3f * px)
        drawCircle(Color.White, 22f * px, Offset(x, size.height * 0.42f))
        drawCircle(Ga.Brand, 8f * px, Offset(x, size.height * 0.42f))
    } else {
        paint()
    }
}
