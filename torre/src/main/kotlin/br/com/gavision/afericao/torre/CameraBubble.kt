package br.com.gavision.afericao.torre

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.gavision.afericao.camera.DebugState

private const val NOSE_TIP = 1
private const val FOLLOW_MS = 450
private val BUBBLE = 104.dp

/**
 * Mostra o que a camera esta vendo nas telas que nao usam a imagem em tela cheia. A borda fica rosa quando ha um
 * rosto na imagem e cinza quando nao ha; tocar na bolha esconde, e a etiqueta "Mostrar câmera" traz de volta.
 */
@Composable
internal fun CameraBubble(
    frame: DebugState?,
    visible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) {
        Box(
            modifier.background(Ga.SurfaceAlt, CircleShape).border(1.dp, Ga.Line, CircleShape).clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) { T("Mostrar câmera", 12, FontWeight.SemiBold, Ga.InkSec) }
        return
    }
    val face = frame?.face
    // Acompanha o rosto na horizontal: a imagem e larga e a bolha, quadrada.
    val noseX = face?.landmarks?.getOrNull(NOSE_TIP)?.x?.toFloat() ?: 0.5f
    val bias by animateFloatAsState(noseX * 2f - 1f, tween(FOLLOW_MS), label = "follow")
    Box(
        modifier.size(BUBBLE).shadow(10.dp, CircleShape, ambientColor = Ga.Brand.copy(alpha = 0.35f))
            .border(3.dp, if (face != null) Ga.Brand else Ga.Line, CircleShape).padding(3.dp).clip(CircleShape)
            .background(Ga.Bg).clickable(onClick = onToggle),
    ) {
        frame?.let {
            Image(
                it.bitmap.asImageBitmap(),
                null,
                Modifier.size(BUBBLE).graphicsLayer { scaleX = -1f },
                alignment = BiasAlignment(bias, 0f),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
