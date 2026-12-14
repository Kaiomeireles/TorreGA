package br.com.gavision.afericao.torre

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

private val BASE_GREY = Color(0xFF5B5566)

/**
 * A torre GA Vision como ela e: cabeca com a tela grande e a lente no topo, faixa de luz rosa, corpo afunilado com a
 * logo e base escura. Dormindo, a lente emite aneis e a faixa respira; com [scanning], a faixa acelera e um feixe
 * sobe e desce pela torre.
 */
@Composable
fun TowerGlyph(
    modifier: Modifier = Modifier,
    scanning: Boolean = false,
    showLogo: Boolean = true,
) {
    val logo = ImageBitmap.imageResource(R.drawable.gavision_logo)
    val tr = rememberInfiniteTransition(label = "tower")
    val ring by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "ring")
    val beam by tr.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "beam",
    )
    val pulse by tr.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(if (scanning) 900 else 2600, easing = LinearEasing)),
        label = "pulse",
    )
    Canvas(modifier) {
        val h = size.height
        val w = minOf(size.width * 0.62f, h * 0.34f)
        val left = (size.width - w) / 2f
        val top = h * 0.04f
        val total = h * 0.9f
        val headH = total * 0.5f
        val corner = CornerRadius(w * 0.08f)
        val glow = 0.55f + 0.45f * ((sin(pulse * 6.2832f) + 1f) / 2f)

        drawOval(
            Ga.Brand.copy(alpha = 0.10f),
            Offset(left - w * 0.25f, top + total - w * 0.07f),
            Size(w * 1.5f, w * 0.24f),
        )
        // corpo afunilado
        val bodyTop = top + headH
        val waist = bodyTop + total * 0.2f
        val inset = w * 0.09f
        val body =
            Path().apply {
                moveTo(left, bodyTop)
                lineTo(left + w, bodyTop)
                lineTo(left + w - inset, waist)
                lineTo(left + w - inset, top + total)
                lineTo(left + inset, top + total)
                lineTo(left + inset, waist)
                close()
            }
        drawPath(body, Color.White)
        drawPath(body, Ga.Line, style = Stroke(3f))
        // base escura
        drawRoundRect(
            BASE_GREY,
            Offset(left - w * 0.1f, top + total - w * 0.04f),
            Size(w * 1.2f, w * 0.09f),
            CornerRadius(w * 0.04f),
        )
        // cabeca
        drawRoundRect(Color.White, Offset(left, top), Size(w, headH), corner)
        drawRoundRect(Ga.Line, Offset(left, top), Size(w, headH), corner, style = Stroke(3f))
        // tela
        val sx = left + w * 0.09f
        val sy = top + headH * 0.1f
        val sw = w * 0.82f
        val sh = headH * 0.82f
        drawRoundRect(Ga.SurfaceAlt, Offset(sx, sy), Size(sw, sh), CornerRadius(w * 0.04f))
        drawRoundRect(
            Ga.Brand.copy(alpha = 0.5f),
            Offset(sx, sy),
            Size(sw, sh),
            CornerRadius(w * 0.04f),
            style = Stroke(3f),
        )
        val cx = sx + sw / 2f
        drawCircle(Ga.Brand.copy(alpha = 0.18f), sw * 0.15f, Offset(cx, sy + sh * 0.36f))
        drawRoundRect(
            Ga.Brand.copy(alpha = 0.18f),
            Offset(cx - sw * 0.3f, sy + sh * 0.56f),
            Size(sw * 0.6f, sh * 0.4f),
            CornerRadius(sw * 0.2f),
        )
        // lente
        val lens = Offset(cx, top + headH * 0.05f)
        if (!scanning) {
            for (k in 0..1) {
                val p = (ring + k * 0.5f) % 1f
                drawCircle(Ga.Brand.copy(alpha = (1f - p) * 0.35f), w * (0.08f + p * 0.8f), lens, style = Stroke(3f))
            }
        }
        drawCircle(Ga.Ink, w * 0.032f, lens)
        drawCircle(Ga.Brand, w * 0.015f, lens)
        // faixa de luz rosa entre a cabeca e o corpo
        val stripY = bodyTop + total * 0.012f
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, Ga.Brand.copy(alpha = 0.35f * glow), Color.Transparent),
                stripY - w * 0.12f,
                stripY + w * 0.12f,
            ),
            Offset(left - w * 0.1f, stripY - w * 0.12f),
            Size(w * 1.2f, w * 0.24f),
        )
        drawRoundRect(Ga.Brand.copy(alpha = glow), Offset(left, stripY - 3f), Size(w, 6f), CornerRadius(3f))
        // logo no corpo
        val lw = (w * 0.66f).toInt()
        val lh = (lw * 649f / 2000f).toInt()
        if (showLogo) {
            drawImage(
                logo,
                dstOffset = IntOffset((cx - lw / 2f).toInt(), (bodyTop + total * 0.09f).toInt()),
                dstSize = IntSize(lw, lh),
                filterQuality = FilterQuality.High,
            )
        }
        // feixe de escaneamento
        if (scanning) {
            val y = top + total * (0.04f + 0.9f * beam)
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Ga.Brand.copy(alpha = 0.35f), Color.Transparent),
                    y - total * 0.06f,
                    y + total * 0.06f,
                ),
                Offset(left - w * 0.15f, y - total * 0.06f),
                Size(w * 1.3f, total * 0.12f),
            )
            drawLine(Ga.Brand, Offset(left - w * 0.15f, y), Offset(left + w * 1.15f, y), 4f)
        }
    }
}
