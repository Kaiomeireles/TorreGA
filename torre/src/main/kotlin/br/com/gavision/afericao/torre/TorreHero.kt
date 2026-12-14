package br.com.gavision.afericao.torre

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * A torre renderizada no Blender (tools/blender/torre.py), com flutuacao suave e halo rosa que respira.
 * Com [scanning], um feixe rosa sobe e desce pela torre.
 */
@Composable
fun TorreHero(
    modifier: Modifier = Modifier,
    scanning: Boolean = false,
) {
    val tr = rememberInfiniteTransition(label = "hero")
    val float by tr.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float",
    )
    val halo by tr.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(if (scanning) 2400 else 4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "halo",
    )
    val beam by tr.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(4600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "beam",
    )
    Box(modifier, Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height * 0.52f)
            val r = size.minDimension * (0.55f + 0.08f * halo)
            drawCircle(
                Brush.radialGradient(listOf(Ga.Brand.copy(alpha = 0.16f + 0.08f * halo), Color.Transparent), c, r),
                r,
                c,
            )
        }
        Image(
            painterResource(R.drawable.torre_hero),
            "Torre GA Vision",
            Modifier.fillMaxSize().graphicsLayer { translationY = (float - 0.5f) * 18f },
            contentScale = ContentScale.Fit,
        )
        if (scanning) {
            Canvas(Modifier.fillMaxSize()) {
                val y = size.height * (0.10f + 0.68f * beam)
                val c = Offset(size.width / 2f, y)
                val r = size.width * 0.42f
                withTransform({ scale(1f, 0.16f, c) }) {
                    drawCircle(
                        Brush.radialGradient(listOf(Ga.Brand.copy(alpha = 0.40f), Color.Transparent), c, r),
                        r,
                        c,
                    )
                }
                drawLine(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Ga.Brand, Color.Transparent),
                        c.x - r,
                        c.x + r,
                    ),
                    Offset(c.x - r, y),
                    Offset(c.x + r, y),
                    3f,
                )
            }
        }
    }
}
