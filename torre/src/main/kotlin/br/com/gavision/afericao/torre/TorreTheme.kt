package br.com.gavision.afericao.torre

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Paleta e tipografia GA (as mesmas do app Android). */
object Ga {
    val Brand = Color(0xFFD6006E)
    val BrandDeep = Color(0xFFA8005A)
    val BrandSoft = Color(0xFFFCE4F0)
    val Ink = Color(0xFF1A1420)
    val InkSec = Color(0xFF453C50)
    val Muted = Color(0xFF7A7186)
    val Line = Color(0xFFE8E3EF)
    val Bg = Color(0xFFF4F1F7)
    val SurfaceAlt = Color(0xFFFAF8FC)
    val Good = Color(0xFF0E7A55)
    val GoodSoft = Color(0xFFE4F5EE)
    val Warn = Color(0xFFB26A00)
    val WarnSoft = Color(0xFFFFF1D9)
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val Montserrat =
        FontFamily(
            Font(R.font.montserrat_medium, FontWeight.Medium),
            Font(R.font.montserrat_semibold, FontWeight.SemiBold),
            Font(R.font.montserrat_bold, FontWeight.Bold),
        )
}

@Composable
fun T(
    text: String,
    size: Int,
    weight: FontWeight = FontWeight.Medium,
    color: Color = Ga.Ink,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) = Text(
    text = text,
    modifier = modifier,
    color = color,
    fontSize = size.sp,
    fontFamily = Ga.Montserrat,
    fontWeight = weight,
    textAlign = align,
    style = TextStyle(lineHeight = (size * 1.3f).sp),
)

/** Entra com fade e subida suave depois de [delayMs]. */
@Composable
fun Reveal(
    delayMs: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        a.animateTo(1f, tween(1100, easing = Ga.Out))
    }
    Box(
        modifier.graphicsLayer {
            alpha = a.value
            translationY = (1f - a.value) * 48f
        },
    ) { content() }
}

@Composable
fun BrandButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed = src.collectIsPressedAsState().value
    val scale =
        animateFloatAsState(
            if (pressed) 0.95f else 1f,
            spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
            label = "press",
        ).value
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(if (pressed) 4.dp else 14.dp, shape, ambientColor = Ga.Brand, spotColor = Ga.Brand)
            .background(Brush.horizontalGradient(listOf(Ga.Brand, Ga.BrandDeep)), shape)
            .clickable(src, null, onClick = onClick)
            .height(60.dp),
        Alignment.Center,
    ) { T(text, 17, FontWeight.Bold, Color.White) }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val scale =
        animateFloatAsState(
            if (src.collectIsPressedAsState().value) 0.96f else 1f,
            spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow),
            label = "gp",
        ).value
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(Color.White, RoundedCornerShape(28.dp))
            .clickable(src, null, onClick = onClick)
            .height(52.dp),
        Alignment.Center,
    ) { T(text, 15, FontWeight.SemiBold, Ga.InkSec) }
}

@Composable
fun GaLogo(
    height: Dp,
    modifier: Modifier = Modifier,
) = Image(
    ImageBitmap.imageResource(R.drawable.gavision_logo),
    "GA Vision",
    modifier.height(height).aspectRatio(2000f / 649f),
    filterQuality = FilterQuality.High,
)
