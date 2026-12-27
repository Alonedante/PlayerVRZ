package io.playervrz.app.vr

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View

/**
 * Pure OLED black optical lens mask overlay for site-native VR players (e.g. AstalaVR, DeoVR, WebXR).
 * Cuts out exact rounded barrel-distorted left/right eye windows with a wide curved black center
 * nose-bridge divider so the harsh flat pixel seam between the two eyes is completely removed.
 *
 * Non-interactive (passes all touch events straight through to the underlying WebView/video player).
 */
class SiteVrLensMaskView(context: Context) : View(context) {

    private var config: SiteVrLensConfig = SiteVrLensConfig()
    private val maskPath = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val leftEyePath = Path()
    private val rightEyePath = Path()

    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 0, 0, 0)
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private var lastW = 0
    private var lastH = 0
    private var pathDirty = true

    init {
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    fun updateConfig(next: SiteVrLensConfig) {
        if (next == config && !pathDirty) return
        config = next
        pathDirty = true
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        lastW = w
        lastH = h
        pathDirty = true
    }

    private fun rebuildPaths() {
        val w = lastW
        val h = lastH
        maskPath.reset()
        leftEyePath.reset()
        rightEyePath.reset()
        if (w <= 0 || h <= 0) return

        maskPath.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        leftEyePath.set(config.buildEyeLensPath(leftEye = true, viewW = w, viewH = h, samples = 96))
        rightEyePath.set(config.buildEyeLensPath(leftEye = false, viewW = w, viewH = h, samples = 96))
        maskPath.addPath(leftEyePath)
        maskPath.addPath(rightEyePath)
        pathDirty = false
    }

    override fun onDraw(canvas: Canvas) {
        if (lastW <= 0 || lastH <= 0) return
        if (pathDirty) rebuildPaths()

        // Optional subtle feathered optical falloff inside each lens edge
        if (config.softEdge) {
            drawEyeVignette(canvas, leftEye = true, eyePath = leftEyePath)
            drawEyeVignette(canvas, leftEye = false, eyePath = rightEyePath)
        }

        // Pure OLED black outer frame, curved lateral contours, and wide center divider
        canvas.drawPath(maskPath, maskPaint)

        // Subtle anti-aliased inner feather ring for smooth optical comfort
        canvas.drawPath(leftEyePath, rimPaint)
        canvas.drawPath(rightEyePath, rimPaint)
    }

    private fun drawEyeVignette(canvas: Canvas, leftEye: Boolean, eyePath: Path) {
        val (cx, cy, radius) = config.getEyeCenterAndRadius(leftEye, lastW, lastH)
        val shader = RadialGradient(
            cx,
            cy,
            radius * 1.18f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(185, 0, 0, 0), Color.BLACK),
            floatArrayOf(0f, 0.68f, 0.90f, 1.0f),
            Shader.TileMode.CLAMP
        )
        vignettePaint.shader = shader
        canvas.save()
        canvas.clipPath(eyePath)
        canvas.drawPaint(vignettePaint)
        canvas.restore()
    }
}
