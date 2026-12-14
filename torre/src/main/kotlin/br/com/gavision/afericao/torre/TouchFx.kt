package br.com.gavision.afericao.torre

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.pow

private const val LIFE_MS = 1800f
private const val WAVES = 3
private const val WAVE_GAP = 0.22f
private const val TRAIL_GAP_MS = 140L
internal const val NANOS_PER_MS = 1_000_000L

/** Um toque: onda rosa que se abre, brilho e faiscas. [big] = toque de verdade; falso = rastro do dedo. */
class Ripple(val at: Offset, val bornMs: Long, val big: Boolean)

/** Estado dos toques ativos. A camada [TouchFxLayer] desenha; o app chama [add] a cada toque ou arrasto. */
class TouchFx {
    val ripples: SnapshotStateList<Ripple> = mutableStateListOf()
    private var lastTrailMs = 0L

    fun add(
        at: Offset,
        nowMs: Long,
        big: Boolean,
    ) {
        if (!big) {
            if (nowMs - lastTrailMs < TRAIL_GAP_MS) return
            lastTrailMs = nowMs
        }
        ripples.add(Ripple(at, nowMs, big))
    }
}

@Composable
fun TouchFxLayer(fx: TouchFx) {
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(fx.ripples.isNotEmpty()) {
        while (fx.ripples.isNotEmpty()) {
            androidx.compose.runtime.withFrameNanos { now = it / NANOS_PER_MS }
            fx.ripples.removeAll { now - it.bornMs > LIFE_MS }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        for (r in fx.ripples) {
            val life = ((now - r.bornMs) / LIFE_MS).coerceIn(0f, 1f)
            val waves = if (r.big) WAVES else 1
            val k = if (r.big) 1f else 0.5f
            for (w in 0 until waves) {
                val t = ((life - w * WAVE_GAP) / (1f - w * WAVE_GAP)).coerceIn(0f, 1f)
                if (t <= 0f) continue
                val e = 1f - (1f - t).pow(2)
                val radius = (12f + 80f * e) * k
                val band = (9f + 10f * e) * k
                val alpha = (1f - t) * (1f - t) * if (w == 0) 0.55f else 0.35f
                val outer = radius + band
                drawCircle(
                    Brush.radialGradient(
                        0f to Color.Transparent,
                        ((radius - band) / outer).coerceAtLeast(0f) to Color.Transparent,
                        (radius / outer) to Ga.Brand.copy(alpha = alpha),
                        1f to Color.Transparent,
                        center = r.at,
                        radius = outer,
                    ),
                    outer,
                    r.at,
                )
            }
            if (r.big) {
                val glow = 46f * (1f - life * 0.4f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Ga.Brand.copy(alpha = 0.22f * (1f - life)), Color.Transparent),
                        r.at,
                        glow,
                    ),
                    glow,
                    r.at,
                )
            }
        }
    }
}
