package io.playervrz.app.vr

import android.content.Context
import android.graphics.Path
import io.playervrz.app.data.PlayerVrzSettings
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared optical lens parameters and exact Brown-Conrady contour math used by
 * both SiteVrLensRenderer (OpenGL GPU distortion) and SiteVrLensMaskView
 * (direct-view OLED optical contour mask for site-native VR players).
 *
 * Guarantees a pure OLED black outer bezel and curved center nose-bridge divider
 * so stereo site players never display a harsh flat pixel seam down the middle.
 */
data class SiteVrLensConfig(
    val distortionEnabled: Boolean = true,
    val k1: Float = 0.34f,
    val k2: Float = 0.55f,
    val k3: Float = 0f,
    val chroma: Float = 0f,
    val eyeScale: Float = 1.0f,
    val eyeWindow: Float = 1.0f,
    val eyeShiftPercent: Float = 0f,
    val lensSpacingMm: Float = 64f,
    val centerBridgePercent: Float = DEFAULT_BRIDGE_PERCENT,
    val softEdge: Boolean = false,
    val sbsMode: Boolean = true,
    val eyeSwap: Boolean = false,
    val physicalXdpi: Float = 0f
) {
    /**
     * Exact half-screen UV shift formula matching VrShaderRenderer.drawLensPass()
     * so site VR lenses align seamlessly with the user's physical IPD.
     */
    fun computeEyeShift(viewW: Int): Float {
        val halfWmm = if (physicalXdpi >= 120f) ((viewW * 0.5f) / physicalXdpi) * 25.4f else 0f
        val autoShift = if (halfWmm in 57.5f..95f) {
            val targetHalfIpdMm = (lensSpacingMm * 0.5f).coerceIn(25f, 37f)
            ((halfWmm * 0.5f - targetHalfIpdMm) / halfWmm).coerceIn(-0.04f, 0.14f)
        } else {
            0.065f
        }
        val manualShift = (eyeShiftPercent / 100f).coerceIn(-0.06f, 0.06f)
        return (autoShift + manualShift).coerceIn(-0.06f, 0.16f)
    }

    /**
     * Minimum contour curvature matching VrShaderRenderer's K1=0.34 / K2=0.55 silhouette
     * so every preset and device frames each eye with the exact rounded barrel shape.
     */
    val maskK1: Float get() = if (distortionEnabled) max(k1, 0.34f) else 0.34f
    val maskK2: Float get() = if (distortionEnabled) max(k2, 0.55f) else 0.55f
    val maskK3: Float get() = if (distortionEnabled) k3 else 0f

    /** Per-eye bridge ratio (total black divider width = bridgeRatio * viewW). */
    val bridgeRatio: Float get() = (centerBridgePercent / 100f).coerceIn(0f, 0.16f)

    /**
     * Evaluates the Brown-Conrady radial distortion factor at centered coordinate (px, py).
     */
    fun distortScale(px: Float, py: Float, k1Val: Float = k1, k2Val: Float = k2, k3Val: Float = k3, extra: Float = 0f): Float {
        val r2 = px * px + py * py
        val r4 = r2 * r2
        val r6 = r4 * r2
        return 1f + k1Val * r2 + k2Val * r4 + k3Val * r6 + extra * r2
    }

    /**
     * Maps a touch/tap point on screen (x, y) back into normalized WebView coordinates (u, v)
     * inside [0..1] x [0..1], accounting for barrel distortion, IPD shift, and SBS splitting.
     * Returns null if the user tapped on the black OLED frame or center divider.
     */
    fun mapScreenTapToWebUv(screenX: Float, screenY: Float, viewW: Int, viewH: Int): Pair<Float, Float>? {
        if (viewW <= 0 || viewH <= 0) return null
        val halfW = viewW * 0.5f
        val isLeft = screenX < halfW
        val localU = if (isLeft) screenX / halfW else (screenX - halfW) / (viewW - halfW)
        // Android touch Y is top-down (0 = top), OpenGL vUv.y is bottom-up (0 = bottom)
        val localV = 1f - (screenY / viewH.toFloat())

        // Reject taps inside the black center bridge
        if (isLeft && localU > 1f - bridgeRatio) return null
        if (!isLeft && localU < bridgeRatio) return null

        val shiftSign = if (isLeft) 1f else -1f
        val eyeShift = shiftSign * computeEyeShift(viewW)
        val scale = eyeScale.coerceIn(0.75f, 1.0f)

        val cx = (localU - (0.5f + eyeShift)) * 2f / scale
        val cy = (localV - 0.5f) * 2f / scale
        val radius = sqrt(cx * cx + cy * cy)
        if (radius > eyeWindow.coerceIn(0.80f, 1.0f) * 1.22f) return null

        val f = if (distortionEnabled) distortScale(cx, cy) else 1f
        val eyeU = cx * f * 0.5f + 0.5f
        val eyeV = cy * f * 0.5f + 0.5f
        if (eyeU < 0f || eyeU > 1f || eyeV < 0f || eyeV > 1f) return null

        val activeLeft = if (eyeSwap) !isLeft else isLeft
        val webU = if (sbsMode) {
            if (activeLeft) eyeU * 0.5f else 0.5f + eyeU * 0.5f
        } else {
            eyeU
        }
        val webV = 1f - eyeV
        return webU.coerceIn(0f, 1f) to webV.coerceIn(0f, 1f)
    }

    /**
     * Generates a closed Android Path matching the exact barrel-distorted contour
     * of a single eye lens (left or right) for SiteVrLensMaskView.
     */
    fun buildEyeLensPath(leftEye: Boolean, viewW: Int, viewH: Int, samples: Int = 96): Path {
        val path = Path()
        if (viewW <= 0 || viewH <= 0) return path

        val halfW = viewW * 0.5f
        val eyeOriginX = if (leftEye) 0f else halfW
        val eyeW = if (leftEye) halfW else (viewW - halfW)
        val shiftSign = if (leftEye) 1f else -1f
        val eyeShift = shiftSign * computeEyeShift(viewW)
        val scale = eyeScale.coerceIn(0.75f, 1.0f)
        val winRadius = eyeWindow.coerceIn(0.80f, 1.0f) * 1.22f

        // Guaranteed pure-black center bridge bounds
        val bridgeHalfPx = halfW * bridgeRatio
        val outerMarginPx = min(eyeW, viewH.toFloat()) * 0.015f
        val minAllowedX = if (leftEye) outerMarginPx else (halfW + bridgeHalfPx)
        val maxAllowedX = if (leftEye) (halfW - bridgeHalfPx) else (viewW - outerMarginPx)
        val minAllowedY = viewH * 0.02f
        val maxAllowedY = viewH * 0.98f

        val mk1 = maskK1
        val mk2 = maskK2
        val mk3 = maskK3

        // Binary-search exact boundary radius for each angle around eye center
        val maxR = min(winRadius, 1.45f)
        var first = true
        for (i in 0 until samples) {
            val theta = (i.toDouble() / samples) * (Math.PI * 2.0)
            val dx = cos(theta).toFloat()
            val dy = sin(theta).toFloat()

            var lo = 0f
            var hi = maxR
            for (iter in 0 until 14) {
                val mid = (lo + hi) * 0.5f
                val px = dx * mid
                val py = dy * mid
                val f = distortScale(px, py, mk1, mk2, mk3, 0f)
                val sx = px * f
                val sy = py * f
                if (abs(sx) <= 1f && abs(sy) <= 1f) {
                    lo = mid
                } else {
                    hi = mid
                }
            }
            val cx = dx * lo
            val cy = dy * lo
            val u = cx * scale * 0.5f + 0.5f + eyeShift
            val v = cy * scale * 0.5f + 0.5f

            val px = (eyeOriginX + u * eyeW).coerceIn(minAllowedX, maxAllowedX)
            val py = ((1f - v) * viewH).coerceIn(minAllowedY, maxAllowedY)

            if (first) {
                path.moveTo(px, py)
                first = false
            } else {
                path.lineTo(px, py)
            }
        }
        path.close()
        return path
    }

    /**
     * Returns optical center and approximate lens radius in pixels for drawing soft vignettes.
     */
    fun getEyeCenterAndRadius(leftEye: Boolean, viewW: Int, viewH: Int): Triple<Float, Float, Float> {
        val halfW = viewW * 0.5f
        val eyeOriginX = if (leftEye) 0f else halfW
        val eyeW = if (leftEye) halfW else (viewW - halfW)
        val shiftSign = if (leftEye) 1f else -1f
        val eyeShift = shiftSign * computeEyeShift(viewW)
        val cx = eyeOriginX + (0.5f + eyeShift) * eyeW
        val cy = viewH * 0.5f
        val r = min(eyeW * 0.52f, viewH * 0.52f) * eyeScale.coerceIn(0.75f, 1.0f) * eyeWindow.coerceIn(0.80f, 1.0f)
        return Triple(cx, cy, max(40f, r))
    }

    companion object {
        const val DEFAULT_BRIDGE_PERCENT = 0.6f
        private const val PREFS_NAME = "playervrz_site_vr_lens"
        private const val KEY_BRIDGE_PCT = "center_bridge_pct_v2"
        private const val KEY_SBS_MODE = "sbs_mode"

        fun loadBridgePercent(context: Context): Float =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getFloat(KEY_BRIDGE_PCT, DEFAULT_BRIDGE_PERCENT)
                .coerceIn(0f, 14f)

        fun saveBridgePercent(context: Context, percent: Float) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_BRIDGE_PCT, percent.coerceIn(0f, 14f))
                .apply()
        }

        fun loadSbsMode(context: Context): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_SBS_MODE, true)

        fun saveSbsMode(context: Context, sbs: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SBS_MODE, sbs)
                .apply()
        }

        fun fromSettings(
            settings: PlayerVrzSettings,
            physicalXdpi: Float,
            centerBridgePercent: Float = DEFAULT_BRIDGE_PERCENT,
            sbsMode: Boolean = true
        ): SiteVrLensConfig = SiteVrLensConfig(
            distortionEnabled = settings.lensDistortionEnabled,
            k1 = (settings.lensK1Milli / 1000f).coerceIn(0f, 0.55f),
            k2 = (settings.lensK2Milli / 1000f).coerceIn(0f, 0.65f),
            k3 = (settings.lensK3Milli / 1000f).coerceIn(0f, 0.25f),
            chroma = (settings.chromaticAberration / 1000f).coerceIn(-0.06f, 0.06f),
            eyeScale = (settings.eyeScalePercent / 100f).coerceIn(0.75f, 1.0f),
            eyeWindow = (settings.eyeWindowPercent / 100f).coerceIn(0.80f, 1.0f),
            eyeShiftPercent = settings.eyeShiftPercent.toFloat(),
            lensSpacingMm = settings.lensSpacingMm.toFloat(),
            centerBridgePercent = centerBridgePercent.coerceIn(0f, 14f),
            softEdge = settings.lensSoftEdge,
            sbsMode = sbsMode,
            eyeSwap = settings.eyeSwap,
            physicalXdpi = physicalXdpi
        )
    }
}
