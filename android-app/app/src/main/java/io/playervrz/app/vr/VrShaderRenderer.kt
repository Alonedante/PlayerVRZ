package io.playervrz.app.vr

import android.graphics.Color
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import io.playervrz.app.data.AspectMode
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

class VrShaderRenderer(
    private val onSurfaceReady: (SurfaceTexture) -> Unit
) : GLSurfaceView.Renderer, SurfaceTexture.OnFrameAvailableListener {

    @Volatile var screenType: ScreenType = ScreenType.DOME_180
    @Volatile var stereoType: StereoType = StereoType.SBS
    @Volatile var aspectMode: AspectMode = AspectMode.SOURCE
    @Volatile var eyeSwap: Boolean = false
    @Volatile var vrSplitEnabled: Boolean = true
    @Volatile var anaglyphEnabled: Boolean = false
    @Volatile var anaglyphByColour: Boolean = true

    // Screen parameters
    @Volatile var screenZoomPercent: Int = 100
    @Volatile var screenDistanceCm: Int = 495
    @Volatile var screenCurvature: Int = 0
    @Volatile var customPanoDeg: Int = 190
    @Volatile var backgroundHex: String = "#000000"

    // Manual Lens & Optics (Brown-Conrady K1/K2/K3)
    @Volatile var lensDistortionEnabled: Boolean = true
    @Volatile var chromaticAberration: Int = 0
    @Volatile var lensSoftEdge: Boolean = false
    @Volatile var eyeWindowPercent: Int = 100
    @Volatile var eyeScalePercent: Int = 100
    @Volatile var eyeShiftPercent: Int = 0
    @Volatile var lensSpacingMm: Int = 64
    @Volatile var lensFovDeg: Int = 70
    @Volatile var fovPerSide: Boolean = false
    @Volatile var fovOuter: Int = 70
    @Volatile var fovInner: Int = 70
    @Volatile var fovBottom: Int = 70
    @Volatile var fovTop: Int = 70
    @Volatile var k1Milli: Int = 340
    @Volatile var k2Milli: Int = 550
    @Volatile var k3Milli: Int = 0

    // Tracking & stability
    @Volatile var trackingSmoothing: Int = 40
    @Volatile var posePredictionMs: Int = 30
    @Volatile var idleDriftCorrection: Boolean = true

    @Volatile private var touchYaw = 0f
    @Volatile private var touchPitch = 0f
    @Volatile private var targetSensorYaw = 0f
    @Volatile private var targetSensorPitch = 0f
    @Volatile private var targetSensorRoll = 0f
    private var smoothYaw = 0f
    private var smoothPitch = 0f
    private var smoothRoll = 0f
    private var prevYaw = 0f
    private var prevPitch = 0f
    private var recenterYawOffset = 0f

    private var surfaceTexture: SurfaceTexture? = null
    private var textureId = 0
    private var frameAvailable = false
    private val frameLock = Any()

    private var programId = 0
    private var aPosition = 0
    private var aTexCoord = 0
    private var uMvp = 0
    private var uTexMatrix = 0
    private var uUvLeft = 0
    private var uUvRight = 0
    private var uK1 = 0
    private var uK2 = 0
    private var uK3 = 0
    private var uDistortionOn = 0
    private var uChromatic = 0
    private var uSoftEdge = 0
    private var uAnaglyph = 0
    private var uAnaglyphColor = 0
    private var uEyeIndex = 0

    private val mvpMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val texMatrix = FloatArray(16)

    private var viewW = 1
    private var viewH = 1

    private lateinit var mesh180: Mesh
    private lateinit var mesh220: Mesh
    private lateinit var mesh270: Mesh
    private lateinit var mesh360: Mesh
    private lateinit var meshFlat: Mesh
    private lateinit var meshCurvedPos: Mesh
    private lateinit var meshCurvedNeg: Mesh
    private var meshCustom: Mesh? = null
    private var lastCustomDeg = -1

    private class Mesh(
        val vBuf: FloatBuffer,
        val tBuf: FloatBuffer,
        val iBuf: ShortBuffer,
        val count: Int
    )

    fun applySettings(s: PlayerVrzSettings) {
        aspectMode = s.defaultAspect
        eyeSwap = s.eyeSwap
        anaglyphEnabled = s.anaglyphEnabled
        anaglyphByColour = s.anaglyphByColour
        screenZoomPercent = s.screenZoomPercent
        screenDistanceCm = s.screenDistanceCm
        screenCurvature = s.screenCurvature
        customPanoDeg = s.customPanoDeg
        backgroundHex = s.backgroundPreset.hex
        lensDistortionEnabled = s.lensDistortionEnabled
        chromaticAberration = s.chromaticAberration
        lensSoftEdge = s.lensSoftEdge
        eyeWindowPercent = s.eyeWindowPercent
        eyeScalePercent = s.eyeScalePercent
        eyeShiftPercent = s.eyeShiftPercent
        lensSpacingMm = s.lensSpacingMm
        lensFovDeg = s.lensFovDeg
        fovPerSide = s.lensFovPerSide
        fovOuter = s.lensFovOuter
        fovInner = s.lensFovInner
        fovBottom = s.lensFovBottom
        fovTop = s.lensFovTop
        k1Milli = s.lensK1Milli
        k2Milli = s.lensK2Milli
        k3Milli = s.lensK3Milli
        trackingSmoothing = s.trackingSmoothing
        posePredictionMs = s.posePredictionMs
        idleDriftCorrection = s.idleDriftCorrection
    }

    fun updateSensorEuler(yaw: Float, pitch: Float, roll: Float) {
        targetSensorYaw = yaw
        targetSensorPitch = pitch.coerceIn(-85f, 85f)
        targetSensorRoll = roll
    }

    fun addTouchDelta(dxDeg: Float, dyDeg: Float) {
        touchYaw += dxDeg
        touchPitch = (touchPitch + dyDeg).coerceIn(-80f, 80f)
    }

    fun recenter() {
        recenterYawOffset = smoothYaw + touchYaw
        touchPitch = 0f
    }

    override fun onFrameAvailable(st: SurfaceTexture?) {
        synchronized(frameLock) { frameAvailable = true }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        programId = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uTexMatrix = GLES20.glGetUniformLocation(programId, "uTexMatrix")
        uUvLeft = GLES20.glGetUniformLocation(programId, "uUvLeft")
        uUvRight = GLES20.glGetUniformLocation(programId, "uUvRight")
        uK1 = GLES20.glGetUniformLocation(programId, "uK1")
        uK2 = GLES20.glGetUniformLocation(programId, "uK2")
        uK3 = GLES20.glGetUniformLocation(programId, "uK3")
        uDistortionOn = GLES20.glGetUniformLocation(programId, "uDistortionOn")
        uChromatic = GLES20.glGetUniformLocation(programId, "uChromatic")
        uSoftEdge = GLES20.glGetUniformLocation(programId, "uSoftEdge")
        uAnaglyph = GLES20.glGetUniformLocation(programId, "uAnaglyph")
        uAnaglyphColor = GLES20.glGetUniformLocation(programId, "uAnaglyphColor")
        uEyeIndex = GLES20.glGetUniformLocation(programId, "uEyeIndex")

        mesh180 = buildDomeMesh(24f, 32, 48, 180f)
        mesh220 = buildDomeMesh(24f, 32, 56, 220f)
        mesh270 = buildDomeMesh(24f, 32, 64, 270f)
        mesh360 = buildDomeMesh(24f, 36, 72, 360f)
        meshFlat = buildFlatMesh(9.6f, 5.4f)
        meshCurvedPos = buildCurvedMesh(8.5f, 74f, 5.4f, 36)
        meshCurvedNeg = buildCurvedMesh(-8.5f, 74f, 5.4f, 36)

        textureId = createExternalOesTexture()
        Matrix.setIdentityM(texMatrix, 0)
        surfaceTexture = SurfaceTexture(textureId).also { st ->
            st.setOnFrameAvailableListener(this)
            onSurfaceReady(st)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        synchronized(frameLock) {
            if (frameAvailable) {
                surfaceTexture?.updateTexImage()
                surfaceTexture?.getTransformMatrix(texMatrix)
                frameAvailable = false
            }
        }

        // Apply head-tracking smoothing & velocity pose prediction
        val alpha = (1.0f - (trackingSmoothing.coerceIn(0, 100) / 115f)).coerceIn(0.1f, 1.0f)
        val rawDy = angleDelta(targetSensorYaw, prevYaw)
        val rawDp = targetSensorPitch - prevPitch
        val driftGate = if (idleDriftCorrection && kotlin.math.abs(rawDy) < 0.04f && kotlin.math.abs(rawDp) < 0.04f) 0f else 1f
        val predScale = (posePredictionMs / 100f) * driftGate
        smoothYaw += angleDelta(targetSensorYaw + rawDy * predScale, smoothYaw) * alpha
        smoothPitch += ((targetSensorPitch + rawDp * predScale) - smoothPitch) * alpha
        smoothRoll += (targetSensorRoll - smoothRoll) * alpha
        prevYaw = targetSensorYaw
        prevPitch = targetSensorPitch

        val bgColor = runCatching { Color.parseColor(backgroundHex) }.getOrDefault(Color.BLACK)
        GLES20.glClearColor(
            Color.red(bgColor) / 255f,
            Color.green(bgColor) / 255f,
            Color.blue(bgColor) / 255f,
            1f
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(programId)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniformMatrix4fv(uTexMatrix, 1, false, texMatrix, 0)
        GLES20.glUniform1f(uK1, k1Milli / 1000f)
        GLES20.glUniform1f(uK2, k2Milli / 1000f)
        GLES20.glUniform1f(uK3, k3Milli / 1000f)
        GLES20.glUniform1f(uChromatic, chromaticAberration / 1000f)
        GLES20.glUniform1i(uSoftEdge, if (lensSoftEdge) 1 else 0)
        GLES20.glUniform1i(uAnaglyph, if (anaglyphEnabled) 1 else 0)
        GLES20.glUniform1i(uAnaglyphColor, if (anaglyphByColour) 1 else 0)

        // Stereo UV transform (left & right eyes) honoring eyeSwap & half_width/half_height aspect
        val leftUv = floatArrayOf(1f, 1f, 0f, 0f)
        val rightUv = floatArrayOf(1f, 1f, 0f, 0f)
        when {
            aspectMode == AspectMode.HALF_WIDTH -> {
                leftUv[0] = 0.5f; rightUv[0] = 0.5f
            }
            aspectMode == AspectMode.HALF_HEIGHT -> {
                leftUv[1] = 0.5f; rightUv[1] = 0.5f
            }
            stereoType == StereoType.SBS -> {
                if (!eyeSwap) {
                    leftUv[0] = 0.5f; leftUv[2] = 0.0f
                    rightUv[0] = 0.5f; rightUv[2] = 0.5f
                } else {
                    leftUv[0] = 0.5f; leftUv[2] = 0.5f
                    rightUv[0] = 0.5f; rightUv[2] = 0.0f
                }
            }
            stereoType == StereoType.TB -> {
                if (!eyeSwap) {
                    leftUv[1] = 0.5f; leftUv[3] = 0.0f
                    rightUv[1] = 0.5f; rightUv[3] = 0.5f
                } else {
                    leftUv[1] = 0.5f; leftUv[3] = 0.5f
                    rightUv[1] = 0.5f; rightUv[3] = 0.0f
                }
            }
        }
        GLES20.glUniform4fv(uUvLeft, 1, leftUv, 0)
        GLES20.glUniform4fv(uUvRight, 1, rightUv, 0)

        val mesh = resolveMesh()
        if (vrSplitEnabled && !anaglyphEnabled) {
            GLES20.glUniform1i(uDistortionOn, if (lensDistortionEnabled) 1 else 0)
            val halfW = viewW / 2
            val windowFrac = (eyeWindowPercent.coerceIn(80, 100)) / 100f
            val vpW = (halfW * windowFrac).toInt().coerceAtLeast(1)
            val vpH = (viewH * windowFrac).toInt().coerceAtLeast(1)
            val vpY = (viewH - vpH) / 2
            val shiftPx = (halfW * (eyeShiftPercent / 100f)).toInt()
            val ipdShift = ((lensSpacingMm - 60) / 1000f) * 2.2f

            // Left eye viewport
            GLES20.glViewport((halfW - vpW) / 2 + shiftPx, vpY, vpW, vpH)
            drawEye(mesh, vpW.toFloat() / vpH.toFloat(), 0, -0.03f - ipdShift)

            // Right eye viewport
            GLES20.glViewport(halfW + (halfW - vpW) / 2 - shiftPx, vpY, vpW, vpH)
            drawEye(mesh, vpW.toFloat() / vpH.toFloat(), 1, 0.03f + ipdShift)
        } else {
            GLES20.glUniform1i(uDistortionOn, 0)
            GLES20.glViewport(0, 0, viewW, viewH)
            drawEye(mesh, viewW.toFloat() / viewH.toFloat(), 0, 0f)
        }
    }

    private fun resolveMesh(): Mesh = when (screenType) {
        ScreenType.DOME_180 -> mesh180
        ScreenType.DOME_220 -> mesh220
        ScreenType.DOME_270 -> mesh270
        ScreenType.SPHERE_360, ScreenType.EAC_360 -> mesh360
        ScreenType.CUSTOM -> {
            val deg = customPanoDeg.coerceIn(60, 360)
            if (meshCustom == null || lastCustomDeg != deg) {
                meshCustom = buildDomeMesh(24f, 32, 60, deg.toFloat())
                lastCustomDeg = deg
            }
            meshCustom!!
        }
        ScreenType.FLAT -> when {
            screenCurvature > 15 -> meshCurvedPos
            screenCurvature < -15 -> meshCurvedNeg
            else -> meshFlat
        }
    }

    private fun drawEye(mesh: Mesh, aspect: Float, eye: Int, eyeShiftX: Float) {
        val near = 0.1f
        val far = 60f
        if (fovPerSide) {
            val outer = tan(Math.toRadians(fovOuter.coerceIn(30, 110) / 2.0)).toFloat() * near
            val inner = tan(Math.toRadians(fovInner.coerceIn(30, 110) / 2.0)).toFloat() * near
            val top = tan(Math.toRadians(fovTop.coerceIn(30, 110) / 2.0)).toFloat() * near
            val bottom = -tan(Math.toRadians(fovBottom.coerceIn(30, 110) / 2.0)).toFloat() * near
            val l = if (eye == 0) -outer else -inner
            val r = if (eye == 0) inner else outer
            Matrix.frustumM(projMatrix, 0, l, r, bottom, top, near, far)
        } else {
            val fov = (lensFovDeg + 15).coerceIn(40, 120).toDouble()
            val top = near * tan(Math.toRadians(fov / 2.0)).toFloat()
            val right = top * aspect
            Matrix.frustumM(projMatrix, 0, -right, right, -top, top, near, far)
        }

        val yaw = (smoothYaw + touchYaw) - recenterYawOffset
        val pitch = (smoothPitch + touchPitch).coerceIn(-85f, 85f)

        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.translateM(viewMatrix, 0, -eyeShiftX, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, -smoothRoll * 0.6f, 0f, 0f, 1f)
        Matrix.rotateM(viewMatrix, 0, -pitch, 1f, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, -yaw, 0f, 1f, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        val eyeScale = (eyeScalePercent.coerceIn(70, 100)) / 100f
        if (screenType == ScreenType.FLAT) {
            val distM = (screenDistanceCm.coerceIn(250, 800)) / 100f
            val zoomScale = (screenZoomPercent.coerceIn(50, 250)) / 100f * eyeScale
            Matrix.translateM(modelMatrix, 0, 0f, 0f, -distM)
            val aspectX = when (aspectMode) {
                AspectMode.RATIO_4_3 -> 0.75f
                AspectMode.RATIO_16_9 -> 1.0f
                else -> 1.0f
            }
            Matrix.scaleM(modelMatrix, 0, zoomScale * aspectX, zoomScale, 1f)
        } else {
            Matrix.scaleM(modelMatrix, 0, eyeScale, eyeScale, eyeScale)
        }

        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform1i(uEyeIndex, eye)

        mesh.vBuf.position(0)
        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 3, GLES20.GL_FLOAT, false, 0, mesh.vBuf)

        mesh.tBuf.position(0)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, mesh.tBuf)

        mesh.iBuf.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.count, GLES20.GL_UNSIGNED_SHORT, mesh.iBuf)
        GLES20.glDisableVertexAttribArray(aPosition)
        GLES20.glDisableVertexAttribArray(aTexCoord)
    }

    fun release() {
        surfaceTexture?.release()
        surfaceTexture = null
    }

    private fun angleDelta(a: Float, b: Float): Float {
        var d = (a - b) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    private fun buildDomeMesh(radius: Float, stacks: Int, slices: Int, arcDeg: Float): Mesh {
        val verts = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val maxPhi = Math.toRadians(arcDeg.toDouble())
        val startPhi = -maxPhi / 2.0

        for (i in 0..stacks) {
            val v = i.toFloat() / stacks.toFloat()
            val theta = v * PI
            val st = sin(theta)
            val ct = cos(theta)
            for (j in 0..slices) {
                val u = j.toFloat() / slices.toFloat()
                val phi = startPhi + u * maxPhi
                verts.add((radius * st * sin(phi)).toFloat())
                verts.add((radius * ct).toFloat())
                verts.add((-radius * st * cos(phi)).toFloat())
                uvs.add(u); uvs.add(1f - v)
            }
        }
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * (slices + 1) + j).toShort()
                val b = (a + slices + 1).toShort()
                idx.add(a); idx.add(b); idx.add((a + 1).toShort())
                idx.add(b); idx.add((b + 1).toShort()); idx.add((a + 1).toShort())
            }
        }
        return Mesh(toFloatBuf(verts), toFloatBuf(uvs), toShortBuf(idx), idx.size)
    }

    private fun buildCurvedMesh(radius: Float, arcDeg: Float, height: Float, segments: Int): Mesh {
        val verts = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val idx = ArrayList<Short>()
        val halfArc = Math.toRadians(arcDeg.toDouble() / 2.0)
        val hh = height / 2f
        val absR = kotlin.math.abs(radius)
        val sign = if (radius >= 0f) 1f else -1f

        for (i in 0..segments) {
            val u = i.toFloat() / segments.toFloat()
            val angle = -halfArc + u * (2.0 * halfArc)
            val x = (absR * sin(angle)).toFloat()
            val z = sign * (absR - absR * cos(angle)).toFloat()
            verts.add(x); verts.add(hh); verts.add(-z)
            uvs.add(u); uvs.add(1f)
            verts.add(x); verts.add(-hh); verts.add(-z)
            uvs.add(u); uvs.add(0f)
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            idx.add(b); idx.add((b + 1).toShort()); idx.add((b + 2).toShort())
            idx.add((b + 1).toShort()); idx.add((b + 3).toShort()); idx.add((b + 2).toShort())
        }
        return Mesh(toFloatBuf(verts), toFloatBuf(uvs), toShortBuf(idx), idx.size)
    }

    private fun buildFlatMesh(w: Float, h: Float): Mesh {
        val hw = w / 2f
        val hh = h / 2f
        return Mesh(
            toFloatBuf(listOf(-hw, hh, 0f, -hw, -hh, 0f, hw, hh, 0f, hw, -hh, 0f)),
            toFloatBuf(listOf(0f, 1f, 0f, 0f, 1f, 1f, 1f, 0f)),
            toShortBuf(listOf<Short>(0, 1, 2, 1, 3, 2)),
            6
        )
    }

    private fun toFloatBuf(list: List<Float>): FloatBuffer =
        ByteBuffer.allocateDirect(list.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            list.forEach { put(it) }; position(0)
        }

    private fun toShortBuf(list: List<Short>): ShortBuffer =
        ByteBuffer.allocateDirect(list.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            list.forEach { put(it) }; position(0)
        }

    private fun createExternalOesTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun buildProgram(vSrc: String, fSrc: String): Int {
        val vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER).also {
            GLES20.glShaderSource(it, vSrc); GLES20.glCompileShader(it)
        }
        val fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER).also {
            GLES20.glShaderSource(it, fSrc); GLES20.glCompileShader(it)
        }
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs); GLES20.glAttachShader(it, fs); GLES20.glLinkProgram(it)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uTexMatrix;
            uniform float uK1;
            uniform float uK2;
            uniform float uK3;
            uniform int uDistortionOn;
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vBaseUv;
            varying vec2 vNdc;

            void main() {
                vec4 clip = uMvpMatrix * aPosition;
                vec2 ndc = (clip.w > 0.001) ? (clip.xy / clip.w) : vec2(0.0);
                if (uDistortionOn == 1 && clip.w > 0.001) {
                    float r2 = dot(ndc, ndc);
                    float r4 = r2 * r2;
                    float r6 = r4 * r2;
                    float factor = 1.0 - (uK1 * 0.14 * r2 + uK2 * 0.045 * r4 + uK3 * 0.015 * r6);
                    factor = clamp(factor, 0.50, 1.15);
                    clip.xy = ndc * factor * clip.w;
                }
                gl_Position = clip;
                vBaseUv = aTexCoord;
                vNdc = ndc;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTexture;
            uniform mat4 uTexMatrix;
            uniform vec4 uUvLeft;
            uniform vec4 uUvRight;
            uniform float uChromatic;
            uniform int uSoftEdge;
            uniform int uAnaglyph;
            uniform int uAnaglyphColor;
            uniform int uEyeIndex;
            varying vec2 vBaseUv;
            varying vec2 vNdc;

            vec2 mapUv(vec2 uv, vec4 t) {
                return (uTexMatrix * vec4(uv * t.xy + t.zw, 0.0, 1.0)).xy;
            }

            vec4 sampleDispersion(vec2 uv, vec4 t) {
                if (abs(uChromatic) < 0.0005) {
                    return texture2D(uTexture, mapUv(uv, t));
                }
                vec2 dir = vNdc * uChromatic * 0.18;
                float r = texture2D(uTexture, mapUv(clamp(uv + dir, 0.0, 1.0), t)).r;
                float g = texture2D(uTexture, mapUv(clamp(uv, 0.0, 1.0), t)).g;
                float b = texture2D(uTexture, mapUv(clamp(uv - dir, 0.0, 1.0), t)).b;
                return vec4(r, g, b, 1.0);
            }

            void main() {
                vec4 col;
                if (uAnaglyph == 1) {
                    vec3 leftC = texture2D(uTexture, mapUv(vBaseUv, uUvLeft)).rgb;
                    vec3 rightC = texture2D(uTexture, mapUv(vBaseUv, uUvRight)).rgb;
                    if (uAnaglyphColor == 1) {
                        col = vec4(leftC.r, rightC.g, rightC.b, 1.0);
                    } else {
                        float gl = dot(leftC, vec3(0.299, 0.587, 0.114));
                        float gr = dot(rightC, vec3(0.299, 0.587, 0.114));
                        col = vec4(gl, gr, gr, 1.0);
                    }
                } else {
                    vec4 eyeTransform = (uEyeIndex == 0) ? uUvLeft : uUvRight;
                    col = sampleDispersion(vBaseUv, eyeTransform);
                }

                if (uSoftEdge == 1) {
                    float dist = length(vNdc);
                    float vig = smoothstep(1.18, 0.78, dist);
                    col.rgb *= vig;
                }
                gl_FragColor = col;
            }
        """
    }
}
