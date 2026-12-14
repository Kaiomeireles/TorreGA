package br.com.gavision.afericao.torre

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.gavision.afericao.tracking.ScanResult
import kotlinx.coroutines.delay

private enum class Step { FRAME, TUNE, SUMMARY }

private const val READ_TICK_MS = 100L
private const val READ_STEP = 0.04f
private const val SPLIT_START = 0.5f
private const val REVEAL_MS = 1600

/**
 * Coloracao em etapas: le a armacao, deixa o cliente personalizar (total ou degrade, cor, intensidade, altura,
 * comparar com e sem) e fecha com o resumo da escolha.
 */
@Composable
internal fun ColoracaoScreen(
    frame: br.com.gavision.afericao.camera.DebugState?,
    result: ScanResult?,
    spec: TintSpec,
    onSpec: (TintSpec) -> Unit,
    onMenu: () -> Unit,
) {
    var step by remember { mutableStateOf(Step.FRAME) }
    if (step == Step.SUMMARY) {
        Summary(spec, onAdjust = { step = Step.TUNE }, onMenu = onMenu)
        return
    }
    val px = LocalDensity.current.density
    var progress by remember { mutableFloatStateOf(0f) }
    var split by remember { mutableFloatStateOf(SPLIT_START) }
    val reveal = remember { Animatable(0f) }
    val latest by rememberUpdatedState(frame)
    // A leitura da armacao so avanca com o rosto na imagem.
    LaunchedEffect(Unit) {
        while (progress < 1f) {
            delay(READ_TICK_MS)
            if (latest?.face != null) progress = (progress + READ_STEP).coerceAtMost(1f)
        }
    }
    LaunchedEffect(step) {
        if (step == Step.TUNE) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(REVEAL_MS, easing = Ga.Out))
        }
    }
    val tint by animateColorAsState(TINT_COLORS[spec.color].color, tween(700), label = "tint")
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(spec.compare) {
            if (spec.compare) detectHorizontalDragGestures { c, _ -> split = (c.position.x / size.width).coerceIn(0.05f, 0.95f) }
        },
    ) {
        frame?.let { s ->
            Image(
                s.bitmap.asImageBitmap(),
                null,
                Modifier.fillMaxSize().graphicsLayer { scaleX = -1f },
                contentScale = ContentScale.Crop,
            )
            Canvas(Modifier.fillMaxSize()) {
                val ls = lenses(s, size.width, size.height)
                if (step == Step.FRAME) {
                    drawLensOutline(ls, 0.35f + 0.65f * progress, px)
                } else {
                    drawTint(ls, spec, tint, reveal.value, split, px)
                }
            }
        }
        Header(step)
        if (step == Step.TUNE && spec.compare) CompareLabels()
        Box(Modifier.align(Alignment.BottomCenter)) {
            if (step == Step.FRAME) {
                FrameSheet(result, progress, hasFace = frame?.face != null, onNext = { step = Step.TUNE }, onMenu = onMenu)
            } else {
                TuneSheet(spec, onSpec, onSummary = { step = Step.SUMMARY }, onMenu = onMenu)
            }
        }
    }
}

@Composable
private fun Header(step: Step) {
    Column(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0f))))
            .statusBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GaLogo(36.dp)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StagePill("Armação", step == Step.FRAME, step != Step.FRAME)
            StagePill("Personalizar", step == Step.TUNE, false)
            StagePill("Resumo", false, false)
        }
    }
}

@Composable
private fun CompareLabels() {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(top = 150.dp, start = 24.dp, end = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Pill("Com lente")
        Pill("Sem lente")
    }
}

@Composable
private fun Pill(text: String) {
    Box(Modifier.background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 7.dp)) {
        T(text, 13, FontWeight.SemiBold, Color.White)
    }
}

@Composable
private fun Sheet(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            .background(Color.White.copy(alpha = 0.95f)).navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun FrameSheet(
    result: ScanResult?,
    progress: Float,
    hasFace: Boolean,
    onNext: () -> Unit,
    onMenu: () -> Unit,
) {
    val done = progress >= 1f
    Sheet {
        T(
            when {
                !hasFace && !done -> "Olhe para a tela"
                done -> "Lentes localizadas"
                else -> "Lendo sua armação…"
            },
            20,
            FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        T(frameNote(result), 13, color = Ga.Muted)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Ga.Line)) {
            Box(Modifier.fillMaxWidth(progress).height(8.dp).background(Ga.Brand, CircleShape))
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GhostButton("Menu", Modifier.weight(1f), onMenu)
            if (done) BrandButton("Personalizar", Modifier.weight(2f), onNext)
        }
    }
}

private fun frameNote(result: ScanResult?) =
    when (result?.hasFrame) {
        true -> "Armação detectada na leitura (${(result.frameConfidence * 100).toInt()}%). A lente é estimada pelo rosto."
        false -> "Sem armação na leitura. Vou simular a lente no seu rosto."
        null -> "Armação não lida. Vou simular a lente no seu rosto."
    }

@Composable
private fun TuneSheet(
    spec: TintSpec,
    onSpec: (TintSpec) -> Unit,
    onSummary: () -> Unit,
    onMenu: () -> Unit,
) {
    Sheet {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TintMode.entries.forEach { m -> Seg(m.label, spec.mode == m) { onSpec(spec.copy(mode = m)) } }
            Seg("Comparar", spec.compare) { onSpec(spec.copy(compare = !spec.compare)) }
            Spacer(Modifier.weight(1f))
            T(TINT_COLORS[spec.color].name, 13, FontWeight.SemiBold, Ga.InkSec)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TINT_COLORS.forEachIndexed { i, c ->
                val on = i == spec.color
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(c.color)
                        .border(if (on) 3.dp else 1.dp, if (on) Ga.Ink else Ga.Line, CircleShape)
                        .clickable { onSpec(spec.copy(color = i)) },
                )
            }
        }
        Labeled("Intensidade", spec.strength, 0.1f..1f) { onSpec(spec.copy(strength = it)) }
        if (spec.mode == TintMode.GRADIENT) {
            Labeled("Altura do degradê", spec.gradient, 0.2f..1f) { onSpec(spec.copy(gradient = it)) }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Compact("Menu", false, Modifier.weight(1f), onMenu)
            Compact("Ver resumo", true, Modifier.weight(2f), onSummary)
        }
    }
}

@Composable
private fun Compact(
    text: String,
    primary: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.height(46.dp).clip(RoundedCornerShape(23.dp)).background(if (primary) Ga.Brand else Color.White)
            .border(1.dp, if (primary) Ga.Brand else Ga.Line, RoundedCornerShape(23.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { T(text, 15, FontWeight.Bold, if (primary) Color.White else Ga.InkSec) }
}

@Composable
private fun Seg(
    label: String,
    on: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) Ga.Brand else Ga.BrandSoft).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) { T(label, 13, FontWeight.SemiBold, if (on) Color.White else Ga.InkSec) }
}

@Composable
private fun Labeled(
    label: String,
    v: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(label, 13, FontWeight.SemiBold, Ga.InkSec, Modifier.width(130.dp))
        Slider(
            v,
            onChange,
            Modifier.weight(1f).height(40.dp),
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Ga.Brand, activeTrackColor = Ga.Brand, inactiveTrackColor = Ga.Line),
        )
        T("${(v * 100).toInt()}%", 13, FontWeight.Bold, Ga.Brand, Modifier.width(44.dp), TextAlign.End)
    }
}

@Composable
private fun Summary(
    spec: TintSpec,
    onAdjust: () -> Unit,
    onMenu: () -> Unit,
) {
    val color = TINT_COLORS[spec.color]
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ga.BrandSoft, Color.White))).statusBarsPadding()
            .padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        GaLogo(40.dp)
        Spacer(Modifier.height(32.dp))
        Reveal(100) { T("Sua escolha", 28, FontWeight.Bold) }
        Spacer(Modifier.height(24.dp))
        Reveal(250) {
            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(26.dp)).padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(color.color.copy(alpha = 0.3f + spec.strength * 0.7f)))
                    Spacer(Modifier.size(18.dp))
                    Column {
                        T("Coloração", 13, FontWeight.SemiBold, Ga.Muted)
                        T("${spec.mode.label} · ${color.name}", 20, FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                SummaryLine("Intensidade", "${(spec.strength * 100).toInt()}%")
                if (spec.mode == TintMode.GRADIENT) SummaryLine("Altura do degradê", "${(spec.gradient * 100).toInt()}%")
            }
        }
        Spacer(Modifier.height(14.dp))
        T("Simulação feita pelo rosto; a cor final depende da lente e do tratamento.", 12, color = Ga.Muted)
        Spacer(Modifier.weight(1f))
        BrandButton("Ajustar", Modifier.fillMaxWidth(), onAdjust)
        Spacer(Modifier.height(14.dp))
        GhostButton("Voltar ao menu", Modifier.fillMaxWidth(), onMenu)
        Spacer(Modifier.height(64.dp))
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        T(label, 15, color = Ga.InkSec)
        T(value, 15, FontWeight.Bold)
    }
}
