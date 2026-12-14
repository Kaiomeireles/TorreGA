package br.com.gavision.afericao.torre

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val BREATH_MS = 6200
private const val DRIFT_MS = 15000
private const val GLINT_MS = 7200
private const val GLINT_RUN_MS = 2400
private const val AUTOPLAY_MS = 7000
private const val SLIDE_MS = 1700
private const val NEIGHBOR_SCALE = 0.7f
private const val NEIGHBOR_ALPHA = 0.28f
private const val TILT_DEG = 26f
private const val BLOBS = 3

/**
 * Carrossel das funcionalidades: nunca para. A armacao flutua e respira, um reflexo cruza a lente, o fundo derrama
 * a cor da funcionalidade e, a cada troca, titulo e texto mudam. Sem toque, avanca sozinho.
 */
@Composable
internal fun MenuScreen(
    onPick: (Tech) -> Unit,
    onRescan: () -> Unit,
    onFinish: () -> Unit,
) {
    val techs = Tech.entries
    val pager = rememberPagerState { techs.size }
    val tech = techs[pager.currentPage]
    val accent by animateColorAsState(tech.accent, tween(1300), label = "accent")
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(pager.settledPage, dragged) {
        progress.snapTo(0f)
        if (dragged) return@LaunchedEffect
        progress.animateTo(1f, tween(AUTOPLAY_MS, easing = LinearEasing))
        pager.animateScrollToPage((pager.settledPage + 1) % techs.size, animationSpec = tween(SLIDE_MS, easing = FastOutSlowInEasing))
    }
    val life = rememberInfiniteTransition(label = "life")
    val breath by life.animateFloat(0f, 1f, infiniteRepeatable(tween(BREATH_MS, easing = LinearEasing)), label = "breath")
    val drift by life.animateFloat(0f, 1f, infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing)), label = "drift")
    val glint by life.animateFloat(
        0f,
        1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = GLINT_MS
                0f at 0
                1f at GLINT_RUN_MS using FastOutSlowInEasing
                1f at GLINT_MS
            },
            RepeatMode.Restart,
        ),
        label = "glint",
    )
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Canvas(Modifier.fillMaxSize()) { drawAura(accent, drift) }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) { GaLogo(38.dp) }
            HorizontalPager(
                pager,
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 36.dp),
                pageSpacing = (-24).dp,
                beyondViewportPageCount = 1,
            ) { page ->
                HeroPage(techs[page], page, pager, accent, breath, glint) { onPick(techs[page]) }
            }
            TechText(tech, accent)
            Spacer(Modifier.height(16.dp))
            Dots(pager.currentPage, techs.size, progress.value, accent)
            Spacer(Modifier.height(18.dp))
            Column(Modifier.padding(horizontal = 28.dp)) {
                if (tech.ready) {
                    BrandButton("Experimentar ${tech.label.lowercase()}", Modifier.fillMaxWidth()) { onPick(tech) }
                } else {
                    Box(
                        Modifier.fillMaxWidth().height(60.dp).background(Ga.Line.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) { T("Chega na próxima etapa", 16, FontWeight.SemiBold, Ga.Muted) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextAction("Nova leitura", onRescan)
                    TextAction("Concluir", onFinish)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Manchas de cor que derivam devagar atras de tudo. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAura(
    accent: Color,
    drift: Float,
) {
    drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.13f), Color.White), endY = size.height * 0.8f))
    for (i in 0 until BLOBS) {
        val p = 2f * PI.toFloat() * (drift + i / BLOBS.toFloat())
        val cx = size.width * (0.5f + 0.42f * sin(p + i))
        val cy = size.height * (0.28f + 0.16f * sin(p * 0.8f + i * 2f))
        val r = size.width * (0.55f + 0.1f * i)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.26f), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
    }
}

@Composable
private fun HeroPage(
    tech: Tech,
    page: Int,
    pager: androidx.compose.foundation.pager.PagerState,
    accent: Color,
    breath: Float,
    glint: Float,
    onClick: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
            val near = 1f - abs(off).coerceIn(0f, 1f)
            val k = NEIGHBOR_SCALE + (1f - NEIGHBOR_SCALE) * near
            scaleX = k
            scaleY = k
            alpha = NEIGHBOR_ALPHA + (1f - NEIGHBOR_ALPHA) * near
            rotationY = off * TILT_DEG
            cameraDistance = 14f * density
            translationX = -off * size.width * 0.1f
        }.clickable(enabled = tech.ready, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val pulse = 0.85f + 0.15f * sin(2f * PI.toFloat() * breath)
            val r = size.width * 0.5f * pulse
            val c = Offset(size.width / 2f, size.height * 0.56f)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), Color.Transparent), c, r), r, c)
        }
        Image(
            painterResource(tech.image),
            tech.label,
            Modifier.fillMaxWidth().graphicsLayer {
                val w = 2f * PI.toFloat() * breath
                translationY = sin(w) * 14.dp.toPx()
                rotationZ = sin(w + 1f) * 1.8f
                val s = 1f + 0.025f * sin(w + 2f)
                scaleX = s
                scaleY = s
                compositingStrategy = CompositingStrategy.Offscreen
            }.drawWithContent {
                drawContent()
                val x = glint * size.width * 1.7f - size.width * 0.35f
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.8f), Color.Transparent),
                        Offset(x, 0f),
                        Offset(x + size.width * 0.22f, size.height * 0.45f),
                    ),
                    blendMode = BlendMode.SrcAtop,
                )
                drawRect(
                    Brush.verticalGradient(0.55f to Color.Black, 0.92f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
            contentScale = ContentScale.FillWidth,
        )
    }
}

@Composable
private fun TechText(
    tech: Tech,
    accent: Color,
) {
    AnimatedContent(
        tech,
        Modifier.fillMaxWidth().padding(horizontal = 28.dp),
        transitionSpec = {
            (fadeIn(tween(800, 250)) + slideInVertically(tween(900, 250)) { it / 4 }) togetherWith
                (fadeOut(tween(350)) + slideOutVertically(tween(450)) { -it / 5 })
        },
        label = "text",
    ) { t ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            T(t.label, 32, FontWeight.Bold, Ga.Ink, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            T(t.tagline, 16, color = Ga.InkSec, align = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                t.perks.forEach { perk ->
                    Box(Modifier.background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        T(perk, 12, FontWeight.SemiBold, accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun Dots(
    current: Int,
    count: Int,
    progress: Float,
    accent: Color,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(count) { i ->
            val on = i == current
            val w by animateDpAsState(if (on) 40.dp else 8.dp, tween(600), label = "dot")
            Box(Modifier.width(w).height(8.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.22f))) {
                if (on) Box(Modifier.fillMaxSize(progress.coerceIn(0f, 1f)).background(accent))
            }
        }
    }
}

@Composable
private fun TextAction(
    text: String,
    onClick: () -> Unit,
) {
    Box(Modifier.clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp)) {
        T(text, 15, FontWeight.SemiBold, Ga.Muted)
    }
}
