package br.com.gavision.afericao.measurement

import br.com.gavision.afericao.calibration.BoardSpec
import br.com.gavision.afericao.calibration.CameraIntrinsics
import br.com.gavision.afericao.calibration.Homography
import br.com.gavision.afericao.calibration.IntrinsicCalibrator
import br.com.gavision.afericao.calibration.Mat3
import br.com.gavision.afericao.calibration.PlanePose
import br.com.gavision.afericao.core.Vec2

/**
 * Pose do tabuleiro de referencia fixado no plano da armacao, a partir dos cantos detectados na captura.
 * [rmsReprojectionPx] e o residuo da propria pose: mede se o tabuleiro esta plano, nitido e bem detectado.
 * Os eixos X/Y do plano ficam alinhados a imagem (X para a direita, Y para baixo), seja qual for a orientacao
 * em que o tabuleiro foi achado, para que "largura" e "altura" das medidas sejam as do paciente.
 */
class ReferenceBoard(val pose: PlanePose, val rmsReprojectionPx: Double) {
    companion object {
        /** Residuo maximo aceito da pose do tabuleiro (px). Premissa de engenharia, a revisar na validacao fisica. */
        const val MAX_RMS_PX = 0.8

        fun estimate(
            intrinsics: CameraIntrinsics,
            board: BoardSpec,
            corners: List<Vec2>,
        ): ReferenceBoard? {
            if (corners.size != board.cornerCount) return null
            // Homografia em pixels SEM distorcao: a pose assume camera pinhole.
            val undistorted =
                corners.map {
                    val n = intrinsics.undistortToNormalized(it)
                    Vec2(intrinsics.fx * n.x + intrinsics.cx, intrinsics.fy * n.y + intrinsics.cy)
                }
            val h = Homography.estimate(board.targetPoints(), undistorted) ?: return null
            val k =
                Mat3(doubleArrayOf(intrinsics.fx, 0.0, intrinsics.cx, 0.0, intrinsics.fy, intrinsics.cy, 0.0, 0.0, 1.0))
            val raw = IntrinsicCalibrator.poseFromHomography(h, k) ?: return null
            // normal para longe da camera: "pupilas atras do plano" (offset > 0) so faz sentido assim
            if (raw.normal.z <= 0.0) return null
            val pose = alignedToImage(raw)
            val rms = reprojectionRms(intrinsics, board, corners, raw)
            return ReferenceBoard(pose, rms)
        }

        /** Gira o plano em passos de 90 graus ate X ficar o mais proximo possivel do eixo x da imagem. */
        private fun alignedToImage(p: PlanePose): PlanePose {
            val x = p.axisX
            val y = p.axisY
            val candidates = listOf(x to y, y to (x * -1.0), (x * -1.0) to (y * -1.0), (y * -1.0) to x)
            val (a, b) = candidates.maxBy { it.first.x }
            return PlanePose(Mat3.fromColumns(a, b, a.cross(b)), p.translation)
        }

        private fun reprojectionRms(
            intrinsics: CameraIntrinsics,
            board: BoardSpec,
            corners: List<Vec2>,
            pose: PlanePose,
        ): Double {
            val target = board.targetPoints()
            var sum = 0.0
            for (i in target.indices) {
                val projected = intrinsics.project(pose.toCamera(target[i]))
                val d = projected.distanceTo(corners[i])
                sum += d * d
            }
            return kotlin.math.sqrt(sum / target.size)
        }
    }
}
