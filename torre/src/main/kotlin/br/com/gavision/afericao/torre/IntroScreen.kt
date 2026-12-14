package br.com.gavision.afericao.torre

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private const val VIDEO_ASPECT = 9f / 16f

/** Abertura da torre (video do Blender, tools/blender/abertura.py), em tela cheia e sem som. */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White).clipToBounds(), Alignment.Center) {
        val fitsWidth = maxWidth / maxHeight > VIDEO_ASPECT
        val w = if (fitsWidth) maxWidth else maxHeight * VIDEO_ASPECT
        val h = if (fitsWidth) maxWidth / VIDEO_ASPECT else maxHeight
        AndroidView(
            modifier = Modifier.requiredSize(w, h),
            factory = {
                VideoView(it).apply {
                    setVideoURI(Uri.parse("android.resource://${ctx.packageName}/${R.raw.abertura}"))
                    setOnPreparedListener { mp -> mp.setVolume(0f, 0f) }
                    setOnCompletionListener { onDone() }
                    setOnErrorListener { _, _, _ ->
                        onDone()
                        true
                    }
                    start()
                }
            },
        )
    }
}
