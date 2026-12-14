package br.com.gavision.afericao.measurement

import br.com.gavision.afericao.calibration.BoardSpec
import br.com.gavision.afericao.calibration.CameraIntrinsics
import br.com.gavision.afericao.calibration.PlanePose
import br.com.gavision.afericao.calibration.Rodrigues
import br.com.gavision.afericao.core.MeasurementKind
import br.com.gavision.afericao.core.Vec2
import br.com.gavision.afericao.core.Vec3
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class ReferenceBoardTest {
    private val intr = CameraIntrinsics(3840, 2160, 3000.0, 3000.0, 1920.0, 1080.0, 0.0, 0.0, 0.0, 0.0, 0.2)
    private val board = BoardSpec(9, 6, 10.0)

    /** Plano da armacao a 500 mm, levemente inclinado; origem (canto do tabuleiro) a esquerda/acima do eixo optico. */
    private fun truePlane(rotationDeg: Double = 0.0) =
        PlanePose(
            Rodrigues.toMatrix(Vec3(Math.toRadians(4.0), Math.toRadians(-3.0), Math.toRadians(rotationDeg))),
            Vec3(-40.0, -30.0, 500.0),
        )

    private fun corners(p: PlanePose) = board.targetPoints().map { intr.project(p.toCamera(it)) }

    @Test
    fun recoversPoseAndMeasuresKnownPupilDistanceAndFrame() {
        val plane = truePlane()
        val ref = assertNotNull(ReferenceBoard.estimate(intr, board, corners(plane)))
        assertTrue(ref.rmsReprojectionPx < 0.01, "rms=${ref.rmsReprojectionPx}")

        // verdade: pupilas a 12 mm ATRAS do plano, DP 64 mm; armacao no plano (caixa 52x40, ponte 18)
        val pdTrue = 64.0
        val offset = 12.0

        fun px(
            x: Double,
            y: Double,
            depth: Double,
        ) = intr.project(plane.toCamera(Vec2(x, y), depth))
        val boxL = listOf(Vec2(-70.0, -25.0), Vec2(-18.0, -25.0), Vec2(-18.0, 15.0), Vec2(-70.0, 15.0))
        val boxR = boxL.map { Vec2(it.x + 70.0, it.y) } // vao entre caixas = 18 mm
        val mid = (-18.0 + 0.0) / 2.0 // linha media entre as bordas internas
        val pupils = listOf(Vec2(mid - pdTrue / 2, -5.0), Vec2(mid + pdTrue / 2, -5.0))
        val frame =
            FramePixels(
                pupilImageLeft = px(pupils[0].x, pupils[0].y, offset),
                pupilImageRight = px(pupils[1].x, pupils[1].y, offset),
                lensContourImageLeft = boxL.map { px(it.x, it.y, 0.0) },
                lensContourImageRight = boxR.map { px(it.x, it.y, 0.0) },
            )
        val cond =
            CaptureConditions(
                planeDepthMm = ref.pose.depthMm, yawDeg = 0.0, pitchDeg = 0.0, rollDeg = 0.0, jitterPx = 0.1,
                detectionConfidence = 0.9,
                referenceVisible = true,
                pupilPlaneOffsetMm = offset,
                pupilPlaneOffsetSigmaMm = 1.5,
            )
        val res = FrontalMeasurementEngine(intr, ref.pose).measure(frame, cond).associateBy { it.kind }
        assertEquals(pdTrue, res.getValue(MeasurementKind.PD_BINOCULAR).value, 0.05)
        assertEquals(122.0, res.getValue(MeasurementKind.FRAME_WIDTH).value, 0.05)
        assertEquals(18.0, res.getValue(MeasurementKind.BRIDGE).value, 0.05)
        assertEquals(20.0, res.getValue(MeasurementKind.FITTING_HEIGHT_RIGHT).value, 0.05)
        assertTrue(
            res.getValue(MeasurementKind.PD_BINOCULAR).validated,
            "${res.getValue(MeasurementKind.PD_BINOCULAR).rejections}",
        )
    }

    @Test
    fun boardFoundRotatedStillGivesImageAlignedAxes() {
        val plane = truePlane(rotationDeg = 90.0)
        val ref = assertNotNull(ReferenceBoard.estimate(intr, board, corners(plane)))
        assertTrue(abs(ref.pose.axisX.x) > 0.99, "axisX=${ref.pose.axisX}")
        assertTrue(ref.pose.axisY.y > 0.99, "axisY=${ref.pose.axisY}")
    }

    @Test
    fun rejectsWrongCornerCount() {
        assertEquals(null, ReferenceBoard.estimate(intr, board, listOf(Vec2(0.0, 0.0))))
    }
}
