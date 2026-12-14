package br.com.gavision.afericao.torre

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.gavision.afericao.camera.DebugState
import kotlin.math.atan2
import kotlin.math.hypot

/** Tecnologias do roadmap. So as marcadas como prontas reagem; o resto e honesto: "em breve". */
private enum class Tech(val label: String, val ready: Boolean) {
    TINT("Coloração", true),
    PHOTO("Fotossensíveis", false),
    MIRRORED("Espelhadas", false),
    AR("Antirreflexo", false),
    POLAR("Polarizadas", false),
    BLENDED("Blended", false),
    THICK("Espessuras", false),
    ASPHERIC("Asféricas", false),
    AMETROPIA("Ametropias", false),
    BIFOCAL("Bifocais", false),
    PROGRESSIVE("Multifocais", false),
    OCCUPATIONAL("Ocupacionais", false),
    VISAGISM("Visagismo", false),
}

private val SWATCHES =
    listOf(
        Color(0xFF6B4A2B),
        Color(0xFF3F5E8C),
        Color(0xFF3D7A56),
        Color(0xFF7A7A82),
        Color(0xFFD6006E),
        Color(0xFF7B4BA6),
    )

// Cantos externo/interno de cada olho na malha do MediaPipe.
private val LEFT_EYE = 33 to 133
private val RIGHT_EYE = 362 to 263
private const val LENS_RX = 0.95f
private const val LENS_RY = 0.78f
private const val MAX_TINT_ALPHA = 0.78f

/**
 * Espelho ao vivo: a camera preenche a tela e a lente e pintada em cima dos olhos, quadro a quadro. A mascara e
 * provisoria (oval a partir dos cantos dos olhos): a armacao ainda nao e segmentada.
 */
@Composable
fun MirrorScreen(
    frame: DebugState?,
    onClose: () -> Unit,
) {
    var tech by remember { mutableIntStateOf(0) }
    var color by remember { mutableIntStateOf(0) }
    var strength by remember { mutableFloatStateOf(0.55f) }
    val selected = Tech.entries[tech]
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        frame?.let { s ->
            Image(
                s.bitmap.asImageBitmap(),
                null,
                Modifier.fillMaxSize().graphicsLayer { scaleX = -1f },
                contentScale = ContentScale.Crop,
            )
            if (selected == Tech.TINT) {
                Canvas(Modifier.fillMaxSize()) { drawTint(s, SWATCHES[color], strength) }
            }
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Glass(Modifier.clickable(onClick = onClose)) {
                Text("Voltar", Modifier.padding(horizontal = 20.dp, vertical = 12.dp), Color.White, fontSize = 15.sp)
            }
            GaLogo(30.dp)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (selected == Tech.TINT) TintControls(color, strength, { color = it }, { strength = it })
            Glass {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Tech.entries.forEachIndexed { i, t -> TechChip(t, i == tech) { if (t.ready) tech = i } }
                }
            }
            Text(
                if (selected.ready) "Lente aproximada pelos olhos; a armação ainda não é rastreada." else "Em breve",
                Modifier.align(Alignment.CenterHorizontally),
                Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun Glass(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape),
    ) { content() }
}

@Composable
private fun TechChip(
    tech: Tech,
    active: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (active) Ga.Brand else Color.White.copy(alpha = if (tech.ready) 0.18f else 0.08f)
    Box(Modifier.clip(shape).background(bg).clickable(onClick = onClick)) {
        Text(
            tech.label,
            Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            Color.White.copy(alpha = if (tech.ready) 1f else 0.5f),
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun TintControls(
    color: Int,
    strength: Float,
    onColor: (Int) -> Unit,
    onStrength: (Float) -> Unit,
) {
    Glass {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SWATCHES.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(c)
                            .border(if (i == color) 3.dp else 1.dp, Color.White.copy(alpha = if (i == color) 1f else 0.4f), CircleShape)
                            .clickable { onColor(i) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Slider(
                strength,
                onStrength,
                colors =
                    SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Ga.Brand,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                    ),
            )
        }
    }
}

private fun DrawScope.drawTint(
    s: DebugState,
    color: Color,
    strength: Float,
) {
    val f = s.face ?: return
    val map = FrameMap(size.width, size.height, s.bitmap.width.toFloat(), s.bitmap.height.toFloat())
    val pts = f.landmarks
    for ((outer, inner) in listOf(LEFT_EYE, RIGHT_EYE)) {
        val a = map.at(pts[outer].x, pts[outer].y)
        val b = map.at(pts[inner].x, pts[inner].y)
        val width = hypot(b.x - a.x, b.y - a.y)
        val center = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
        val angle = Math.toDegrees(atan2(b.y - a.y, b.x - a.x).toDouble()).toFloat()
        rotate(angle, center) {
            drawOval(
                color.copy(alpha = strength * MAX_TINT_ALPHA),
                Offset(center.x - width * LENS_RX, center.y - width * LENS_RY),
                androidx.compose.ui.geometry.Size(width * 2f * LENS_RX, width * 2f * LENS_RY),
            )
        }
    }
}
