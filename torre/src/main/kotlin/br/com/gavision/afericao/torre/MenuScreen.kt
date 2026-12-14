package br.com.gavision.afericao.torre

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.gavision.afericao.tracking.BodyCoverage
import br.com.gavision.afericao.tracking.ScanResult

/** Menu das funcionalidades: aparece quando a leitura termina. */
@Composable
internal fun MenuScreen(
    result: ScanResult?,
    onPick: (Tech) -> Unit,
    onRescan: () -> Unit,
    onFinish: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ga.BrandSoft, Color.White)))
            .statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        GaLogo(40.dp)
        Spacer(Modifier.height(28.dp))
        Reveal(100) {
            Column {
                T("O que você quer experimentar?", 28, FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                T("Toque numa tecnologia para ver nas suas lentes.", 15, color = Ga.Muted)
            }
        }
        Spacer(Modifier.height(18.dp))
        Reveal(250) { ReadSummary(result) }
        Spacer(Modifier.height(22.dp))
        Tech.entries.chunked(2).forEachIndexed { row, techs ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                techs.forEachIndexed { col, t ->
                    Reveal(350 + (row * 2 + col) * 90, Modifier.weight(1f)) { TechCard(t) { onPick(t) } }
                }
                if (techs.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
        GhostButton("Nova leitura", Modifier.fillMaxWidth(), onRescan)
        Spacer(Modifier.height(10.dp))
        GhostButton("Concluir atendimento", Modifier.fillMaxWidth(), onFinish)
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun ReadSummary(result: ScanResult?) {
    val body =
        when (result?.body ?: BodyCoverage.NONE) {
            BodyCoverage.FULL -> "Corpo inteiro"
            BodyCoverage.TORSO -> "Ombros ao quadril"
            BodyCoverage.NONE -> "Só o rosto"
        }
    val frame =
        when (result?.hasFrame) {
            true -> "Com armação"
            false -> "Sem armação"
            null -> "Armação não lida"
        }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Chip("Rosto lido")
        Chip(body)
        Chip(frame)
    }
}

@Composable
private fun Chip(text: String) {
    Box(Modifier.background(Color.White, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp)) {
        T(text, 13, FontWeight.SemiBold, Ga.InkSec)
    }
}

@Composable
private fun TechCard(
    tech: Tech,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().shadow(if (tech.ready) 12.dp else 2.dp, shape, ambientColor = Ga.Brand.copy(alpha = 0.3f))
            .background(if (tech.ready) Color.White else Ga.SurfaceAlt, shape)
            .clickable(enabled = tech.ready, onClick = onClick).padding(18.dp),
    ) {
        LensGlyph(tech.ready)
        Spacer(Modifier.height(14.dp))
        T(tech.label, 17, FontWeight.Bold, if (tech.ready) Ga.Ink else Ga.Muted)
        Spacer(Modifier.height(4.dp))
        T(tech.blurb, 12, color = Ga.Muted)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.background(if (tech.ready) Ga.GoodSoft else Ga.Line, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) { T(if (tech.ready) "Pronto" else "Em breve", 11, FontWeight.SemiBold, if (tech.ready) Ga.Good else Ga.Muted) }
    }
}

/** Par de lentes desenhado, no lugar de um icone generico. */
@Composable
private fun LensGlyph(active: Boolean) {
    val fill = if (active) Ga.Brand else Ga.Line
    Canvas(Modifier.size(width = 56.dp, height = 28.dp)) {
        val w = size.width * 0.44f
        val h = size.height
        for (x in listOf(0f, size.width - w)) {
            drawRoundRect(fill.copy(alpha = 0.18f), Offset(x, 0f), Size(w, h), androidx.compose.ui.geometry.CornerRadius(h * 0.45f))
            drawRoundRect(
                fill,
                Offset(x, 0f),
                Size(w, h),
                androidx.compose.ui.geometry.CornerRadius(h * 0.45f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(3f),
            )
        }
        drawLine(fill, Offset(w, h * 0.35f), Offset(size.width - w, h * 0.35f), 3f)
    }
}
