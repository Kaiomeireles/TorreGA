package br.com.gavision.afericao.torre

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import br.com.gavision.afericao.camera.DebugEngine

/** Torre GA Vision: retrato bloqueado, tela cheia imersiva, camera sempre ligada (e ela que detecta a chegada). */
class TorreActivity : ComponentActivity() {
    private var engine: DebugEngine? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            var granted by remember { mutableStateOf(hasCamera()) }
            val launcher =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
            if (!granted) {
                LaunchedEffect(Unit) { launcher.launch(Manifest.permission.CAMERA) }
                Box(
                    Modifier.fillMaxSize(),
                    Alignment.Center,
                ) { T("Aguardando permissão da câmera…", 20, color = Ga.Muted) }
            } else {
                val e =
                    remember {
                        DebugEngine(applicationContext, this@TorreActivity).also {
                            it.start()
                            engine = it
                        }
                    }
                TorreApp(e)
            }
        }
    }

    private fun hasCamera() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        engine?.shutdown()
        super.onDestroy()
    }
}
