package br.com.gavision.afericao.torre

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.gavision.afericao.camera.DebugEngine
import br.com.gavision.afericao.camera.DebugState
import br.com.gavision.afericao.tracking.BodyCoverage
import br.com.gavision.afericao.tracking.EyewearDetector
import br.com.gavision.afericao.tracking.EyewearReading
import br.com.gavision.afericao.tracking.FaceProximity
import br.com.gavision.afericao.tracking.GrayImage
import br.com.gavision.afericao.tracking.IdleWatch
import br.com.gavision.afericao.tracking.LandmarkMotion
import br.com.gavision.afericao.tracking.PresenceGate
import br.com.gavision.afericao.tracking.ScanResult
import br.com.gavision.afericao.tracking.ScanSession
import br.com.gavision.afericao.tracking.ScanStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import android.graphics.Color as AColor

private enum class Screen { INTRO, SLEEP, WELCOME, SCAN, RESULT, MENU, TINT }

private const val TICK_MS = 150L
private const val MOTION_TICK_MS = 250L
private const val IDLE_SECONDS = 20.0
private const val COOLDOWN_SECONDS = 10.0
private const val MOTION_THRESHOLD = 0.02
private const val STAY_FACTOR = 1.6
private const val DEFAULT_NEAR_SPAN = 0.12f
private const val KEY_NEAR_SPAN = "near_span"
private const val KEY_CAMERA_BUBBLE = "camera_bubble"
private const val NOTICE_MS = 3000L
private const val MAX_YAW = 25.0
private const val MAX_PITCH = 20.0
private const val SKIP_BODY_AFTER_S = 12.0

/** Fluxo da torre: dorme ate alguem chegar, recebe, escaneia rosto e corpo, mostra o resultado. */
@Composable
fun TorreApp(engine: DebugEngine) {
    val frame by engine.state.collectAsState()
    var present by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(Screen.INTRO) }
    // Depois de dispensar (ou ficar ociosa) a torre espera um pouco antes de acordar de novo para quem ainda esta perto.
    var blockUntil by remember { mutableDoubleStateOf(0.0) }
    val fx = remember { TouchFx() }
    // Sessao aberta por toque: quem manda e a ociosidade (20 s sem toque), nao a presenca do rosto.
    var touchSession by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ScanResult?>(null) }
    var tint by remember { mutableStateOf(TintSpec()) }
    val gate = remember { PresenceGate() }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("torre", Context.MODE_PRIVATE) }
    var bubbleOn by remember { mutableStateOf(prefs.getBoolean(KEY_CAMERA_BUBBLE, true)) }
    var nearSpan by remember { mutableDoubleStateOf(prefs.getFloat(KEY_NEAR_SPAN, DEFAULT_NEAR_SPAN).toDouble()) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(NOTICE_MS)
            notice = null
        }
    }

    // So conta quem esta perto: para acordar, o rosto precisa estar dentro da distancia de ativacao.
    // Depois de acordada, a torre tolera um pouco mais de distancia (e o corpo no escaneamento).
    LaunchedEffect(frame?.timeSeconds) {
        frame?.let { f ->
            val span = f.face?.let { FaceProximity.eyeSpan(it) } ?: 0.0
            val seen =
                if (screen == Screen.SLEEP) {
                    span >= nearSpan
                } else {
                    span >= nearSpan / STAY_FACTOR || (screen == Screen.SCAN && f.pose != null)
                }
            present = gate.update(f.timeSeconds, seen)
            if (screen != Screen.INTRO) {
                // Menu e Coloracao sao conduzidos por toque: so a ociosidade encerra, nao um rosto que sumiu um instante.
                if (!present && !touchSession && screen != Screen.MENU && screen != Screen.TINT) {
                    blockUntil = 0.0
                    screen = Screen.SLEEP
                } else if (screen == Screen.SLEEP && f.timeSeconds >= blockUntil) {
                    screen = Screen.WELCOME
                }
            }
        }
    }
    val idleWatch = remember { IdleWatch(IDLE_SECONDS) }
    val faceMotion = remember { LandmarkMotion() }
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(screen) {
        if (screen == Screen.SLEEP) {
            touchSession = false
            tint = TintSpec()
        }
        frame?.let { idleWatch.reset(it.timeSeconds) }
        var seenTouches = touches
        while (screen != Screen.SLEEP && screen != Screen.INTRO) {
            val s = engine.state.value
            if (s != null) {
                val face = s.face
                val span = face?.let { FaceProximity.eyeSpan(it) } ?: 0.0
                val m = face?.let { faceMotion.update(FaceProximity.motionPoints(it), span * it.imageWidth) } ?: 0.0
                if (face == null) faceMotion.reset()
                val moved = span >= nearSpan / STAY_FACTOR && m >= MOTION_THRESHOLD
                val touched = touches != seenTouches
                seenTouches = touches
                if (idleWatch.update(s.timeSeconds, moved || touched)) {
                    blockUntil = s.timeSeconds + COOLDOWN_SECONDS
                    screen = Screen.SLEEP
                }
            }
            delay(MOTION_TICK_MS)
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.White).pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val now = System.nanoTime() / NANOS_PER_MS
                    for (c in ev.changes) {
                        if (c.changedToDown()) {
                            touches++
                            fx.add(c.position, now, big = true)
                        } else if (c.pressed && c.positionChanged()) {
                            fx.add(c.position, now, big = false)
                        }
                    }
                }
            }
        },
    ) {
        Crossfade(screen, animationSpec = tween(1000), label = "screen") { sc ->
            when (sc) {
                Screen.INTRO ->
                    IntroScreen {
                        screen = if (present) Screen.WELCOME else Screen.SLEEP
                    }
                Screen.SLEEP ->
                    SleepScreen(
                        notice,
                        onWake = {
                            blockUntil = 0.0
                            touchSession = true
                            screen = Screen.WELCOME
                        },
                    ) {
                        val face = engine.state.value?.face
                        if (face == null) {
                            notice = "Não vi um rosto. Fique na frente da câmera e segure de novo."
                        } else {
                            val span = FaceProximity.eyeSpan(face)
                            nearSpan = span
                            prefs.edit().putFloat(KEY_NEAR_SPAN, span.toFloat()).apply()
                            notice = "Distância de ativação ajustada para onde você está."
                        }
                    }
                Screen.WELCOME ->
                    WelcomeScreen(
                        onStart = { screen = Screen.SCAN },
                        onLater = {
                            blockUntil = (frame?.timeSeconds ?: 0.0) + COOLDOWN_SECONDS
                            screen = Screen.SLEEP
                        },
                    )
                Screen.SCAN ->
                    ScanScreen(engine, onDone = {
                        result = it
                        screen = Screen.RESULT
                    })
                Screen.RESULT ->
                    ResultScreen(
                        result,
                        onAgain = { screen = Screen.SCAN },
                        onMenu = { screen = Screen.MENU },
                        onFinish = {
                            blockUntil = (frame?.timeSeconds ?: 0.0) + COOLDOWN_SECONDS
                            screen = Screen.SLEEP
                        },
                    )
                Screen.MENU ->
                    MenuScreen(
                        result,
                        onPick = { if (it == Tech.TINT) screen = Screen.TINT },
                        onRescan = { screen = Screen.SCAN },
                        onFinish = {
                            blockUntil = (frame?.timeSeconds ?: 0.0) + COOLDOWN_SECONDS
                            screen = Screen.SLEEP
                        },
                    )
                Screen.TINT ->
                    ColoracaoScreen(frame, result, tint, { tint = it }, onMenu = { screen = Screen.MENU })
            }
        }
        if (screen == Screen.SLEEP || screen == Screen.WELCOME || screen == Screen.RESULT || screen == Screen.MENU) {
            CameraBubble(
                frame,
                bubbleOn,
                onToggle = {
                    bubbleOn = !bubbleOn
                    prefs.edit().putBoolean(KEY_CAMERA_BUBBLE, bubbleOn).apply()
                },
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 16.dp, end = 20.dp),
            )
        }
        TouchFxLayer(fx)
    }
}

@Composable
private fun SleepScreen(
    notice: String?,
    onWake: () -> Unit,
    onSetDistance: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Ga.BrandSoft, Color.White), Offset(540f, 1100f), 1400f),
        ).pointerInput(Unit) { detectTapGestures(onTap = { onWake() }) },
    ) {
        // Toque na tela acorda a torre; toque longo na torre: define a distancia de ativacao (ficar onde ela deve acordar e segurar).
        TorreHero(
            Modifier.align(Alignment.Center).padding(bottom = 130.dp).fillMaxWidth().height(640.dp)
                .pointerInput(Unit) { detectTapGestures(onTap = { onWake() }, onLongPress = { onSetDistance() }) },
        )
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp, start = 32.dp, end = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            T("Aproxime-se", 28, FontWeight.Bold, Ga.Ink, align = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            T("A torre acorda sozinha quando você chega.", 15, color = Ga.Muted, align = TextAlign.Center)
            if (notice != null) {
                Spacer(Modifier.height(20.dp))
                T(notice, 14, FontWeight.SemiBold, Ga.Brand, align = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun WelcomeScreen(
    onStart: () -> Unit,
    onLater: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ga.BrandSoft, Color.White, Color.White)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Reveal(0) { GaLogo(44.dp) }
            Spacer(Modifier.height(24.dp))
            Reveal(150, Modifier.weight(1f).fillMaxWidth()) {
                TorreHero(Modifier.fillMaxSize(), scanning = true)
            }
            Spacer(Modifier.height(12.dp))
            Reveal(350) { T("Olá! Seja bem-vindo.", 28, FontWeight.Bold, Ga.Ink, align = TextAlign.Center) }
            Spacer(Modifier.height(14.dp))
            Reveal(
                500,
            ) { T("Quer que eu escaneie seu rosto e seu corpo?", 16, color = Ga.InkSec, align = TextAlign.Center) }
            Spacer(Modifier.height(28.dp))
            Reveal(700) { BrandButton("Começar", Modifier.fillMaxWidth(), onStart) }
            Spacer(Modifier.height(14.dp))
            Reveal(820) { GhostButton("Agora não", Modifier.fillMaxWidth(), onLater) }
            Spacer(Modifier.height(64.dp))
        }
    }
}

private class UiState(
    val stage: ScanStage,
    val progress: Float,
    val faceOk: Boolean,
    val body: BodyCoverage,
    val canSkip: Boolean,
)

@Composable
private fun ScanScreen(
    engine: DebugEngine,
    onDone: (ScanResult?) -> Unit,
) {
    val frame by engine.state.collectAsState()
    var ui by remember { mutableStateOf(UiState(ScanStage.FACE, 0f, false, BodyCoverage.NONE, false)) }
    val session = remember { ScanSession() }

    LaunchedEffect(Unit) {
        var bodyStart: Double? = null
        while (session.stage != ScanStage.DONE) {
            val s = engine.state.value
            if (s != null) {
                val straight = s.head?.let { abs(it.yawDeg) <= MAX_YAW && abs(it.pitchDeg) <= MAX_PITCH } ?: true
                val faceOk = s.face != null && straight
                val reading = if (faceOk) withContext(Dispatchers.Default) { eyewear(s) } else null
                val body = BodyCoverage.of(s.pose)
                session.update(s.timeSeconds, faceOk, body, reading)
                if (session.stage == ScanStage.BODY && bodyStart == null) bodyStart = s.timeSeconds
                val canSkip = bodyStart?.let { s.timeSeconds - it > SKIP_BODY_AFTER_S } ?: false
                ui = UiState(session.stage, session.progress.toFloat(), faceOk, body, canSkip)
            }
            delay(TICK_MS)
        }
        delay(900)
        onDone(session.result())
    }

    val phase by rememberInfiniteTransition(
        label = "scan",
    ).animateFloat(0f, 1f, infiniteRepeatable(tween(4800, easing = LinearEasing)), label = "phase")
    val px = LocalDensity.current.density
    val smooth by animateFloatAsState(ui.progress, tween(TICK_MS.toInt() + 40, easing = LinearEasing), label = "sweep")
    val scanUi = ScanUi(ui.stage, smooth, ui.body)
    Box(Modifier.fillMaxSize().background(Ga.Bg)) {
        frame?.let { s ->
            Image(
                s.bitmap.asImageBitmap(),
                null,
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = -1f
                },
                contentScale = ContentScale.Crop,
            )
            Canvas(Modifier.fillMaxSize()) { drawScan(s, scanUi, phase, px) }
        }
        ScanHeader(ui.stage, Modifier.align(Alignment.TopCenter))
        ScanSheet(ui, onSkip = { session.skipBody() }, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun ScanHeader(
    stage: ScanStage,
    modifier: Modifier,
) {
    Column(
        modifier.fillMaxWidth().background(
            Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0f))),
        ).statusBarsPadding().padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GaLogo(36.dp)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StagePill("Rosto", stage == ScanStage.FACE, stage != ScanStage.FACE)
            StagePill("Corpo", stage == ScanStage.BODY, stage == ScanStage.DONE)
        }
    }
}

@Composable
internal fun StagePill(
    label: String,
    active: Boolean,
    done: Boolean,
) {
    val bg = animateFloatAsState(if (active || done) 1f else 0f, tween(800), label = "pill").value
    val fill = if (done) Ga.Good else Ga.Brand
    Row(
        Modifier.shadow(
            6.dp,
            RoundedCornerShape(50),
        ).background(
            Color.White.copy(alpha = 0.95f),
            RoundedCornerShape(50),
        ).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(lerp(Ga.Line, fill, bg), CircleShape))
        Spacer(Modifier.size(10.dp))
        T(label, 14, FontWeight.SemiBold, if (active || done) Ga.Ink else Ga.Muted)
    }
}

@Composable
private fun ScanSheet(
    ui: UiState,
    onSkip: () -> Unit,
    modifier: Modifier,
) {
    val p = animateFloatAsState(ui.progress, tween(500), label = "prog").value
    val hint =
        when (ui.stage) {
            ScanStage.FACE -> if (ui.faceOk) "Lendo seu rosto… fique parado" else "Olhe para a câmera, de frente"
            ScanStage.BODY ->
                when (ui.body) {
                    BodyCoverage.NONE -> "Afaste-se um pouco, até aparecerem ombros e quadril"
                    BodyCoverage.TORSO, BodyCoverage.FULL -> "Perfeito. Fique parado"
                }
            ScanStage.DONE -> "Pronto!"
        }
    Column(
        modifier.fillMaxWidth().shadow(
            24.dp,
            RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        ).background(
            Color.White,
            RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        ).padding(horizontal = 32.dp, vertical = 32.dp),
    ) {
        Crossfade(hint, animationSpec = tween(600), label = "hint") { T(it, 19, FontWeight.Bold, Ga.Ink) }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).background(Ga.Line, RoundedCornerShape(50))) {
            Box(
                Modifier.fillMaxWidth(
                    p.coerceIn(0f, 1f),
                ).height(
                    10.dp,
                ).background(Brush.horizontalGradient(listOf(Ga.Brand, Ga.BrandDeep)), RoundedCornerShape(50)),
            )
        }
        if (ui.stage == ScanStage.BODY && ui.canSkip) {
            Spacer(Modifier.height(20.dp))
            GhostButton("Continuar só com o rosto", Modifier.fillMaxWidth(), onSkip)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ResultScreen(
    result: ScanResult?,
    onAgain: () -> Unit,
    onMenu: () -> Unit,
    onFinish: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Ga.BrandSoft, Color.White)),
        ).statusBarsPadding().padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(36.dp))
        Reveal(0) { GaLogo(40.dp) }
        Spacer(Modifier.height(40.dp))
        Reveal(100) { T("Leitura concluída", 28, FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        Reveal(180) { T("Foi isto que a torre enxergou.", 15, color = Ga.Muted) }
        Spacer(Modifier.height(32.dp))
        val body = result?.body ?: BodyCoverage.NONE
        ResultRow(300, "Rosto", "Detectado", Tone.GOOD)
        ResultRow(
            450,
            "Corpo",
            when (body) {
                BodyCoverage.FULL -> "Inteiro, da cabeça aos pés"
                BodyCoverage.TORSO -> "Ombros ao quadril"
                BodyCoverage.NONE -> "Não captado"
            },
            if (body >= BodyCoverage.TORSO) Tone.GOOD else Tone.WARN,
        )
        val frame = result?.hasFrame
        ResultRow(
            600,
            "Armação",
            when (frame) {
                true -> "Com armação · confiança ${(result.frameConfidence * 100).toInt()}%"
                false -> "Sem armação · confiança ${(result.frameConfidence * 100).toInt()}%"
                null -> "Não deu para ler"
            },
            if (frame == null) Tone.WARN else Tone.GOOD,
        )
        Spacer(Modifier.weight(1f))
        Reveal(800) { BrandButton("Menu", Modifier.fillMaxWidth(), onMenu) }
        Spacer(Modifier.height(14.dp))
        Reveal(850) { GhostButton("Nova leitura", Modifier.fillMaxWidth(), onAgain) }
        Spacer(Modifier.height(10.dp))
        Reveal(900) { GhostButton("Concluir", Modifier.fillMaxWidth(), onFinish) }
        Spacer(Modifier.height(64.dp))
    }
}

private enum class Tone { GOOD, WARN }

@Composable
private fun ResultRow(
    delayMs: Int,
    title: String,
    value: String,
    tone: Tone,
) {
    Reveal(delayMs, Modifier.padding(bottom = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(
                10.dp,
                RoundedCornerShape(26.dp),
                ambientColor = Ga.Brand.copy(alpha = 0.25f),
            ).background(Color.White, RoundedCornerShape(26.dp)).padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tick(tone, delayMs)
            Spacer(Modifier.size(20.dp))
            Column {
                T(title, 13, FontWeight.SemiBold, Ga.Muted)
                Spacer(Modifier.height(4.dp))
                T(value, 17, FontWeight.Bold, Ga.Ink)
            }
        }
    }
}

/** Circulo que se preenche e ganha o visto (ou o aviso) desenhado. */
@Composable
private fun Tick(
    tone: Tone,
    delayMs: Int,
) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs + 300L)
        a.animateTo(1f, tween(1100, easing = Ga.Out))
    }
    val color = if (tone == Tone.GOOD) Ga.Good else Ga.Warn
    val soft = if (tone == Tone.GOOD) Ga.GoodSoft else Ga.WarnSoft
    Canvas(Modifier.size(56.dp)) {
        drawCircle(soft, size.minDimension / 2f * a.value)
        drawArc(color, -90f, 360f * a.value, false, style = Stroke(5f, cap = StrokeCap.Round))
        val w = size.width
        if (tone == Tone.GOOD) {
            val t = ((a.value - 0.4f) / 0.6f).coerceIn(0f, 1f)
            val p1 = Offset(w * 0.28f, w * 0.52f)
            val p2 = Offset(w * 0.44f, w * 0.67f)
            val p3 = Offset(w * 0.73f, w * 0.36f)
            drawLine(
                color,
                p1,
                Offset(p1.x + (p2.x - p1.x) * minOf(t * 2f, 1f), p1.y + (p2.y - p1.y) * minOf(t * 2f, 1f)),
                6f,
                StrokeCap.Round,
            )
            if (t > 0.5f) {
                val u = (t - 0.5f) * 2f
                drawLine(color, p2, Offset(p2.x + (p3.x - p2.x) * u, p2.y + (p3.y - p2.y) * u), 6f, StrokeCap.Round)
            }
        } else if (a.value > 0.5f) {
            drawLine(color, Offset(w / 2f, w * 0.28f), Offset(w / 2f, w * 0.55f), 6f, StrokeCap.Round)
            drawCircle(color, 3.5f, Offset(w / 2f, w * 0.7f))
        }
    }
}

private class BitmapGray(private val b: Bitmap) : GrayImage {
    override val width = b.width
    override val height = b.height

    override fun at(
        x: Int,
        y: Int,
    ): Int {
        val p = b.getPixel(x.coerceIn(0, width - 1), y.coerceIn(0, height - 1))
        return (AColor.red(p) * 299 + AColor.green(p) * 587 + AColor.blue(p) * 114) / 1000
    }
}

private fun eyewear(s: DebugState): EyewearReading? {
    val face = s.face ?: return null
    return try {
        EyewearDetector.analyze(BitmapGray(s.bitmap)) { face.pixel(it) }
    } catch (_: IllegalStateException) {
        null
    }
}
