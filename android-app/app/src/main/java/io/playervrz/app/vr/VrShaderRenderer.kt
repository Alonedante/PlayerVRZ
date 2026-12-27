package io.playervrz.app.vr

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import io.playervrz.app.data.AspectMode
import io.playervrz.app.data.PlayerVrzSettings
import io.playervrz.app.data.ProjectionKind
import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.StereoType
import io.playervrz.app.data.VrEnvironment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class VrRenderConfig(
    val settings: PlayerVrzSettings = PlayerVrzSettings(),
    val screenType: ScreenType = ScreenType.DOME_180,
    val stereoType: StereoType = StereoType.SBS,
    val projection: ProjectionKind = ProjectionKind.NORMAL,
    val aspectMode: AspectMode = AspectMode.SOURCE,
    val eyeSwap: Boolean = false,
    val splitStereo: Boolean = true,
    val anaglyph: Boolean = false,
    val videoAspect: Float = 16f / 9f,
    val browserMode: Boolean = false,
    val useOesForBrowser: Boolean = false,
    val browserCenterY: Float = 0f,
    val browserWidthM: Float = 6.2f,
    val browserDistanceM: Float = 4.6f,
    val browserCurveDeg: Float = 28f,
    val gazeProgress: Float = 0f, // 0..1 fuse ring progress
    val showGazeOnHit: Boolean = false,
    val forceShowReticle: Boolean = false,
    val physicalXdpi: Float = 0f, // real screen DPI for exact 63mm physical IPD centering
    val hudEnabled: Boolean = false,
    val hudDistanceM: Float = 4.2f,
    val hudWidthM: Float = 4.0f,
    val hudCenterY: Float = -1.78f,
    val hudCurveDeg: Float = 24f,
    val hudAspect: Float = VrFloatingHud.TEX_W.toFloat() / VrFloatingHud.TEX_H.toFloat(),
    val hudAlphaTarget: Float = 0f,
    val topRecenterEnabled: Boolean = false,
    val topRecenterAlphaTarget: Float = 0.78f
)

/**
 * True Two-Pass Stereoscopic OpenGL ES 2.0 VR Renderer:
 * Pass 1: Renders procedural 3D architectural room (with Film Light bounce) + 3D curved/dome/sphere/EAC video or live WebView panel into FBO(s).
 * Pass 2: Applies Cardboard Brown-Conrady K1/K2/K3 radial barrel distortion, RGB chromatic aberration,
 *         per-eye window/scale/shift, soft vignette, OR red/cyan Anaglyph compositing, OR crisp 3D Magic Window!
 */
class VrShaderRenderer(
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit
) : GLSurfaceView.Renderer, SurfaceTexture.OnFrameAvailableListener {

    @Volatile var config: VrRenderConfig = VrRenderConfig()
        set(value) {
            val needScreen = value.screenType != field.screenType ||
                value.settings.screenDistanceCm != field.settings.screenDistanceCm ||
                value.settings.screenZoomPercent != field.settings.screenZoomPercent ||
                value.settings.screenCurvature != field.settings.screenCurvature ||
                value.settings.customPanoDeg != field.settings.customPanoDeg ||
                abs(value.videoAspect - field.videoAspect) > 0.02f ||
                value.browserMode != field.browserMode ||
                value.browserWidthM != field.browserWidthM ||
                value.browserDistanceM != field.browserDistanceM ||
                value.browserCurveDeg != field.browserCurveDeg ||
                value.browserCenterY != field.browserCenterY
            val needHud = value.hudDistanceM != field.hudDistanceM ||
                value.hudWidthM != field.hudWidthM ||
                value.hudCenterY != field.hudCenterY ||
                value.hudCurveDeg != field.hudCurveDeg ||
                abs(value.hudAspect - field.hudAspect) > 0.01f
            val needRoom = value.settings.environment != field.settings.environment
            field = value
            if (needScreen) screenDirty = true
            if (needHud) hudDirty = true
            if (needRoom) roomDirty = true
        }

    @Volatile private var screenDirty = true
    @Volatile private var hudDirty = true
    @Volatile private var roomDirty = true

    @Volatile private var frameAvailable = false
    private val texMatrix = FloatArray(16)
    private var surfaceTexture: SurfaceTexture? = null
    private var oesTexId = 0

    // Dedicated flicker-free GL_TEXTURE_2D for VR Browser Bitmap frames (zero SurfaceTexture tile drops!)
    private var browserTexId = 0
    private var browserTexInitialized = false
    private val bitmapLock = Any()
    private var pendingBrowserBitmap: Bitmap? = null

    // Dedicated GL_TEXTURE_2D for 3D curved floating VR control dock
    private var hudTexId = 0
    private var hudTexInitialized = false
    private val hudLock = Any()
    private var pendingHudBitmap: Bitmap? = null
    private var hudAlpha = 0f

    // Dedicated GL_TEXTURE_2D for fixed upper-view 3D "Centralizar" button (follows yaw so it's always reachable)
    private var topBarTexId = 0
    private var topBarTexInitialized = false
    private val topBarLock = Any()
    private var pendingTopBarBitmap: Bitmap? = null
    private var topBarAlpha = 0.78f

    // Programs
    private var roomProgram = 0
    private var screenProgram = 0
    private var browserProgram = 0
    private var hudProgram = 0
    private var haloProgram = 0
    private var lensProgram = 0
    private var reticleProgram = 0

    // Meshes
    private var screenMesh: GlMesh? = null
    private var hudMesh: GlMesh? = null
    private var topBarMesh: GlMesh? = null
    private var haloMesh: GlMesh? = null
    private var roomMesh: GlMesh? = null
    private lateinit var quadBuffer: FloatBuffer
    private lateinit var reticleBuffer: FloatBuffer

    // FBO targets
    private var fboLeft = 0
    private var texLeft = 0
    private var depthLeft = 0
    private var fboRight = 0
    private var texRight = 0
    private var depthRight = 0
    private var fboW = 0
    private var fboH = 0

    private var viewW = 1920
    private var viewH = 1080

    // Head tracking & smooth orientation
    @Volatile private var targetYawDeg = 0f
    @Volatile private var targetPitchDeg = 0f
    @Volatile private var targetRollDeg = 0f
    @Volatile private var touchYawDeg = 0f
    @Volatile private var touchPitchDeg = 0f
    @Volatile private var yawOffsetDeg = 0f
    @Volatile private var pitchOffsetDeg = 0f
    @Volatile private var hasInitialPose = false
    @Volatile private var prevTargetYaw = 0f
    @Volatile private var prevTargetPitch = 0f

    @Volatile private var smoothYaw = 0f
    @Volatile private var smoothPitch = 0f
    private var smoothRoll = 0f

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val topBarViewMatrix = FloatArray(16)
    private val topBarMvpMatrix = FloatArray(16)

    // Current look direction vector for raycasting in VrBrowserActivity
    @Volatile private var lookX = 0f
    @Volatile private var lookY = 0f
    @Volatile private var lookZ = -1f

    override fun onSurfaceCreated(gl: GL10?, configEgl: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        Matrix.setIdentityM(texMatrix, 0)

        quadBuffer = makeFloatBuffer(floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        ))
        reticleBuffer = buildReticleVertices()

        oesTexId = createOesTexture()
        browserTexId = create2dTexture()
        browserTexInitialized = false
        hudTexId = create2dTexture()
        hudTexInitialized = false
        topBarTexId = create2dTexture()
        topBarTexInitialized = false
        surfaceTexture = SurfaceTexture(oesTexId).apply {
            setOnFrameAvailableListener(this@VrShaderRenderer)
        }
        onSurfaceTextureReady(surfaceTexture!!)

        roomProgram = linkProgram(ROOM_VS, ROOM_FS)
        screenProgram = linkProgram(SCREEN_VS, SCREEN_FS)
        browserProgram = linkProgram(SCREEN_VS, BROWSER_FS)
        hudProgram = linkProgram(SCREEN_VS, HUD_FS)
        haloProgram = linkProgram(SCREEN_VS, HALO_FS)
        lensProgram = linkProgram(LENS_VS, LENS_FS)
        reticleProgram = linkProgram(RETICLE_VS, RETICLE_FS)

        topBarMesh = VrRoomGeometry.buildCurvedPanel(
            distanceM = VrTopRecenterButton.DISTANCE_M,
            widthM = VrTopRecenterButton.WIDTH_M,
            aspect = VrTopRecenterButton.ASPECT,
            curvatureDeg = VrTopRecenterButton.CURVE_DEG,
            cols = 16,
            rows = 2,
            centerY = VrTopRecenterButton.CENTER_Y
        )

        haloMesh = VrRoomGeometry.buildCurvedPanel(
            distanceM = 7.4f,
            widthM = 18.0f,
            aspect = 1.45f,
            curvatureDeg = 28f,
            cols = 16,
            rows = 8,
            centerY = 0.0f
        )

        screenDirty = true
        hudDirty = true
        roomDirty = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = max(1, width)
        viewH = max(1, height)
        GLES20.glViewport(0, 0, viewW, viewH)
        recreateFbosIfNeeded()
    }

    private fun recreateFbosIfNeeded() {
        val scale = config.settings.pictureQuality.fboScale.coerceIn(0.6f, 1.3f)
        val wantW = ((viewW / 2) * scale).toInt().coerceIn(512, 1600)
        val wantH = (viewH * scale).toInt().coerceIn(512, 1600)
        if (wantW == fboW && wantH == fboH && fboLeft != 0 && fboRight != 0) return

        deleteFbos()
        val left = createFbo(wantW, wantH)
        val right = createFbo(wantW, wantH)
        fboLeft = left[0]; texLeft = left[1]; depthLeft = left[2]
        fboRight = right[0]; texRight = right[1]; depthRight = right[2]
        fboW = wantW; fboH = wantH
    }

    private fun createFbo(w: Int, h: Int): IntArray {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glGenTextures(1, texs, 0)
        GLES20.glGenRenderbuffers(1, rbos, 0)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texs[0])
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, rbos[0])
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, w, h)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbos[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texs[0], 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, rbos[0])

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        return intArrayOf(fbos[0], texs[0], rbos[0])
    }

    private fun deleteFbos() {
        if (fboLeft != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboLeft), 0)
        if (fboRight != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboRight), 0)
        if (texLeft != 0) GLES20.glDeleteTextures(1, intArrayOf(texLeft), 0)
        if (texRight != 0) GLES20.glDeleteTextures(1, intArrayOf(texRight), 0)
        if (depthLeft != 0) GLES20.glDeleteRenderbuffers(1, intArrayOf(depthLeft), 0)
        if (depthRight != 0) GLES20.glDeleteRenderbuffers(1, intArrayOf(depthRight), 0)
        fboLeft = 0; fboRight = 0; texLeft = 0; texRight = 0; depthLeft = 0; depthRight = 0
    }

    override fun onDrawFrame(gl: GL10?) {
        val cfg = config
        val s = cfg.settings

        if (frameAvailable) {
            runCatching {
                surfaceTexture?.updateTexImage()
                surfaceTexture?.getTransformMatrix(texMatrix)
            }
            frameAvailable = false
        }

        // Upload latest fallback VR Browser Bitmap if OES VirtualDisplay isn't active
        if (cfg.browserMode && !cfg.useOesForBrowser) {
            synchronized(bitmapLock) {
                pendingBrowserBitmap?.let { bmp ->
                    if (!bmp.isRecycled) {
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, browserTexId)
                        if (!browserTexInitialized) {
                            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                            browserTexInitialized = true
                        } else {
                            GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bmp)
                        }
                    }
                    pendingBrowserBitmap = null
                }
            }
        }

        // Upload latest 3D curved floating VR control dock texture
        synchronized(hudLock) {
            pendingHudBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTexId)
                    if (!hudTexInitialized) {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                        hudTexInitialized = true
                    } else {
                        GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bmp)
                    }
                }
                pendingHudBitmap = null
            }
        }

        // Upload latest fixed upper-view 3D "Centralizar" button texture
        synchronized(topBarLock) {
            pendingTopBarBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, topBarTexId)
                    if (!topBarTexInitialized) {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                        topBarTexInitialized = true
                    } else {
                        GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D, 0, 0, 0, bmp)
                    }
                }
                pendingTopBarBitmap = null
            }
        }

        if (screenDirty) {
            screenMesh = if (cfg.browserMode) {
                VrRoomGeometry.buildCurvedPanel(
                    distanceM = cfg.browserDistanceM,
                    widthM = cfg.browserWidthM,
                    aspect = cfg.videoAspect,
                    curvatureDeg = cfg.browserCurveDeg,
                    cols = 40,
                    rows = 12,
                    centerY = cfg.browserCenterY
                )
            } else {
                // Keep flat cinema screen safely inside room front wall (frontZ=-7.0m)
                val safeDist = if (cfg.screenType == ScreenType.FLAT && s.environment != VrEnvironment.NONE) {
                    (s.screenDistanceCm / 100f).coerceIn(2.2f, 5.6f)
                } else {
                    s.screenDistanceCm / 100f
                }
                VrRoomGeometry.buildScreenMesh(
                    type = cfg.screenType,
                    distanceM = safeDist,
                    zoomPercent = s.screenZoomPercent,
                    curvatureDeg = s.screenCurvature,
                    customPanoDeg = s.customPanoDeg,
                    videoAspect = cfg.videoAspect
                )
            }
            screenDirty = false
        }

        if (hudDirty) {
            hudMesh = VrRoomGeometry.buildCurvedPanel(
                distanceM = cfg.hudDistanceM,
                widthM = cfg.hudWidthM,
                aspect = cfg.hudAspect.coerceIn(0.8f, 5.0f),
                curvatureDeg = cfg.hudCurveDeg,
                cols = 28,
                rows = 6,
                centerY = cfg.hudCenterY
            )
            hudDirty = false
        }

        if (roomDirty) {
            roomMesh = VrRoomGeometry.buildRoomMesh(s.environment)
            roomDirty = false
        }

        hudAlpha += (cfg.hudAlphaTarget.coerceIn(0f, 1f) - hudAlpha) * 0.16f
        topBarAlpha += (cfg.topRecenterAlphaTarget.coerceIn(0f, 1f) - topBarAlpha) * 0.18f

        recreateFbosIfNeeded()
        updateSmoothPose(cfg)

        val bg = s.backgroundPreset.colorLong.toInt()
        val bgR = Color.red(bg) / 255f
        val bgG = Color.green(bg) / 255f
        val bgB = Color.blue(bg) / 255f

        val needTwoEyes = cfg.splitStereo || cfg.anaglyph
        // Only apply horizontal GL camera separation for explicit room depth;
        // 2D/MONO cinema and SBS/TB (which already contain baked stereo disparity) use 0f
        // so both eyes ALWAYS fuse cleanly into ONE sharp screen with zero double vision!
        val useCameraIpd = needTwoEyes && !cfg.browserMode && cfg.screenType == ScreenType.FLAT &&
            cfg.stereoType == StereoType.MONO && s.environment != VrEnvironment.NONE
        val ipdM = if (useCameraIpd) ((s.lensSpacingMm / 1000f) * 0.25f).coerceIn(0f, 0.018f) else 0f

        if (!needTwoEyes) {
            // Crisp Magic Window 3D mode (direct render to screen!)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewW, viewH)
            GLES20.glClearColor(bgR, bgG, bgB, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            val aspect = viewW.toFloat() / max(1, viewH).toFloat()
            val fov = (s.lensFovDeg.toFloat()).coerceIn(55f, 95f)
            renderEyeScene(cfg, eyeIndex = 0, eyeOffsetX = 0f, fovDeg = fov, viewportAspect = aspect, drawReticle = cfg.browserMode || cfg.showGazeOnHit)
            return
        }

        // Match exact half-screen display aspect so each lens renders with zero stretch or double shift
        val eyeAspect = (viewW * 0.5f) / max(1, viewH).toFloat()
        val fovEye = s.lensFovDeg.toFloat().coerceIn(60f, 105f)
        val drawGaze = cfg.browserMode || cfg.forceShowReticle || cfg.showGazeOnHit

        // Pass 1: Left eye -> fboLeft
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboLeft)
        GLES20.glViewport(0, 0, fboW, fboH)
        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        renderEyeScene(cfg, eyeIndex = 0, eyeOffsetX = -ipdM * 0.5f, fovDeg = fovEye, viewportAspect = eyeAspect, drawReticle = drawGaze)

        // Pass 1: Right eye -> fboRight
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboRight)
        GLES20.glViewport(0, 0, fboW, fboH)
        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        renderEyeScene(cfg, eyeIndex = 1, eyeOffsetX = ipdM * 0.5f, fovDeg = fovEye, viewportAspect = eyeAspect, drawReticle = drawGaze)

        // Pass 2: Composite to display with Cardboard K1/K2/K3 optical distortion OR Anaglyph
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewW, viewH)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)

        if (cfg.anaglyph && !cfg.splitStereo) {
            drawLensPass(cfg, leftEyePass = true, x = 0, y = 0, w = viewW, h = viewH, mode = 2)
        } else {
            val halfW = viewW / 2
            drawLensPass(cfg, leftEyePass = true, x = 0, y = 0, w = halfW, h = viewH, mode = 1)
            drawLensPass(cfg, leftEyePass = false, x = halfW, y = 0, w = viewW - halfW, h = viewH, mode = 1)
        }

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun updateSmoothPose(cfg: VrRenderConfig) {
        val s = cfg.settings
        val useGyro = s.gyroscopeEnabled && !s.holdFront
        val desiredYaw = (if (useGyro) (targetYawDeg - yawOffsetDeg) else 0f) + touchYawDeg
        val pitchSign = if (s.invertVerticalLook) -1f else 1f
        val relPitch = (targetPitchDeg - pitchOffsetDeg) * pitchSign
        val desiredPitch = ((if (useGyro) relPitch else 0f) + touchPitchDeg).coerceIn(-82f, 82f)
        val desiredRoll = if (useGyro) targetRollDeg.coerceIn(-45f, 45f) else 0f

        val predFactor = (s.posePredictionMs / 120f).coerceIn(0f, 0.5f)
        val dy = angleDelta(targetYawDeg, prevTargetYaw) * predFactor
        val dp = (targetPitchDeg - prevTargetPitch) * pitchSign * predFactor
        prevTargetYaw = targetYawDeg
        prevTargetPitch = targetPitchDeg

        val alpha = (1f - (s.trackingSmoothing / 115f)).coerceIn(0.14f, 0.92f)
        smoothYaw += angleDelta(desiredYaw + dy, smoothYaw) * alpha
        smoothPitch += ((desiredPitch + dp) - smoothPitch) * alpha
        smoothRoll += (desiredRoll - smoothRoll) * alpha

        // Compute world-space look direction vector (inverse of view rotation applied to (0,0,-1))
        val yawRad = Math.toRadians(smoothYaw.toDouble())
        val pitchRad = Math.toRadians(smoothPitch.toDouble())
        lookX = (sin(yawRad) * cos(pitchRad)).toFloat()
        lookY = sin(pitchRad).toFloat()
        lookZ = (-cos(yawRad) * cos(pitchRad)).toFloat()
    }

    private fun renderEyeScene(
        cfg: VrRenderConfig,
        eyeIndex: Int,
        eyeOffsetX: Float,
        fovDeg: Float,
        viewportAspect: Float,
        drawReticle: Boolean
    ) {
        val s = cfg.settings
        // Near=0.5 / Far=45 gives 5x sharper depth precision eliminating flickering/z-fighting!
        Matrix.perspectiveM(projMatrix, 0, fovDeg, viewportAspect, 0.5f, 45f)

        Matrix.setIdentityM(viewMatrix, 0)
        // Eye IPD offset in camera space
        Matrix.translateM(viewMatrix, 0, -eyeOffsetX, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, -smoothRoll, 0f, 0f, 1f)
        Matrix.rotateM(viewMatrix, 0, -smoothPitch, 1f, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, smoothYaw, 0f, 1f, 0f)

        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 1. Procedural 3D Room ONLY for Flat/Curved cinema or VR Browser (NEVER occlude 180°/220°/270°/360°/EAC domes!)
        val showRoom = cfg.browserMode || cfg.screenType == ScreenType.FLAT
        val room = roomMesh
        if (showRoom && room != null && s.environment != VrEnvironment.NONE) {
            val envGain = (s.envBrightness / 100f).coerceIn(0f, 2f) * if (s.roomDim) 0.85f else 1.15f
            val filmLight = s.filmLight.strength
            GLES20.glUseProgram(roomProgram)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(roomProgram, "uMvp"), 1, false, mvpMatrix, 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(roomProgram, "uBrightness"), envGain)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(roomProgram, "uFilmLight"), filmLight)
            val aPos = GLES20.glGetAttribLocation(roomProgram, "aPos")
            val aCol = GLES20.glGetAttribLocation(roomProgram, "aColor")
            room.positions.position(0)
            room.colors?.position(0)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glEnableVertexAttribArray(aCol)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, room.positions)
            GLES20.glVertexAttribPointer(aCol, 4, GLES20.GL_FLOAT, false, 0, room.colors)
            room.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, room.indexCount, GLES20.GL_UNSIGNED_SHORT, room.indices)
            GLES20.glDisableVertexAttribArray(aPos)
            GLES20.glDisableVertexAttribArray(aCol)
            // Always clear depth after the room so the video/browser screen renders cleanly in front with ZERO occlusion/z-fighting!
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        }

        // 1b. Soft ambient backlit halo effect when a glow background preset is active (e.g. Aurora, Âmbar, Brilho Branco)
        val glowCol = s.backgroundPreset.glowColorLong.toInt()
        val glowAlpha = Color.alpha(glowCol) / 255f
        val halo = haloMesh
        if (showRoom && s.environment == VrEnvironment.NONE && glowAlpha > 0.01f && halo != null) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(haloProgram)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(haloProgram, "uMvp"), 1, false, mvpMatrix, 0)
            GLES20.glUniform4f(
                GLES20.glGetUniformLocation(haloProgram, "uGlow"),
                Color.red(glowCol) / 255f,
                Color.green(glowCol) / 255f,
                Color.blue(glowCol) / 255f,
                glowAlpha
            )
            val hp = GLES20.glGetAttribLocation(haloProgram, "aPos")
            val huv = GLES20.glGetAttribLocation(haloProgram, "aUv")
            halo.positions.position(0)
            halo.uvs?.position(0)
            GLES20.glEnableVertexAttribArray(hp)
            GLES20.glEnableVertexAttribArray(huv)
            GLES20.glVertexAttribPointer(hp, 3, GLES20.GL_FLOAT, false, 0, halo.positions)
            GLES20.glVertexAttribPointer(huv, 2, GLES20.GL_FLOAT, false, 0, halo.uvs)
            halo.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, halo.indexCount, GLES20.GL_UNSIGNED_SHORT, halo.indices)
            GLES20.glDisableVertexAttribArray(hp)
            GLES20.glDisableVertexAttribArray(huv)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }

        // 2. 3D Video / Live Browser Screen
        val mesh = screenMesh ?: return
        val useBrowserBitmap = cfg.browserMode && !cfg.useOesForBrowser
        val prog = if (useBrowserBitmap) browserProgram else screenProgram
        GLES20.glUseProgram(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (useBrowserBitmap) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, browserTexId)
        } else {
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        }
        GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uTex"), 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMvp"), 1, false, mvpMatrix, 0)

        if (!useBrowserBitmap) {
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uTexMat"), 1, false, texMatrix, 0)
            val isBrowserOes = cfg.browserMode && cfg.useOesForBrowser
            val stereoCode = if (isBrowserOes) 0 else when (cfg.stereoType) {
                StereoType.MONO -> 0
                StereoType.SBS -> 1
                StereoType.TB -> 2
            }
            val activeEye = if (cfg.eyeSwap) 1 - eyeIndex else eyeIndex
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uStereoMode"), stereoCode)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uEye"), activeEye)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uHalfWidth"), if (!isBrowserOes && cfg.aspectMode == AspectMode.HALF_WIDTH) 1 else 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uHalfHeight"), if (!isBrowserOes && cfg.aspectMode == AspectMode.HALF_HEIGHT) 1 else 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uEac"), if (!isBrowserOes && cfg.screenType == ScreenType.EAC_360) 1 else 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uFisheye"), if (!isBrowserOes && cfg.projection == ProjectionKind.FISHEYE) 1 else 0)
        }

        val aPos = GLES20.glGetAttribLocation(prog, "aPos")
        val aUv = GLES20.glGetAttribLocation(prog, "aUv")
        mesh.positions.position(0)
        mesh.uvs?.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, mesh.positions)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, mesh.uvs)
        mesh.indices.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indices)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aUv)

        // 2b. 3D Curved Floating VR Control Deck (rendered INSIDE stereo scene so both eyes fuse perfectly!)
        val hMesh = hudMesh
        if (cfg.hudEnabled && hudTexInitialized && hudAlpha > 0.02f && hMesh != null) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(hudProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, hudTexId)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(hudProgram, "uTex"), 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(hudProgram, "uAlpha"), hudAlpha.coerceIn(0f, 1f))
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(hudProgram, "uMvp"), 1, false, mvpMatrix, 0)
            val hp = GLES20.glGetAttribLocation(hudProgram, "aPos")
            val huv = GLES20.glGetAttribLocation(hudProgram, "aUv")
            hMesh.positions.position(0)
            hMesh.uvs?.position(0)
            GLES20.glEnableVertexAttribArray(hp)
            GLES20.glEnableVertexAttribArray(huv)
            GLES20.glVertexAttribPointer(hp, 3, GLES20.GL_FLOAT, false, 0, hMesh.positions)
            GLES20.glVertexAttribPointer(huv, 2, GLES20.GL_FLOAT, false, 0, hMesh.uvs)
            hMesh.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, hMesh.indexCount, GLES20.GL_UNSIGNED_SHORT, hMesh.indices)
            GLES20.glDisableVertexAttribArray(hp)
            GLES20.glDisableVertexAttribArray(huv)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }

        // 2c. Fixed Upper-View 3D "Centralizar" pill (yaw-locked so it's ALWAYS reachable above you!)
        val tbMesh = topBarMesh
        if (cfg.topRecenterEnabled && topBarTexInitialized && topBarAlpha > 0.02f && tbMesh != null) {
            Matrix.setIdentityM(topBarViewMatrix, 0)
            Matrix.translateM(topBarViewMatrix, 0, -eyeOffsetX, 0f, 0f)
            Matrix.rotateM(topBarViewMatrix, 0, -smoothRoll, 0f, 0f, 1f)
            Matrix.rotateM(topBarViewMatrix, 0, -smoothPitch, 1f, 0f, 0f)
            Matrix.multiplyMM(topBarMvpMatrix, 0, projMatrix, 0, topBarViewMatrix, 0)

            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(hudProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, topBarTexId)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(hudProgram, "uTex"), 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(hudProgram, "uAlpha"), topBarAlpha.coerceIn(0f, 1f))
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(hudProgram, "uMvp"), 1, false, topBarMvpMatrix, 0)
            val tp = GLES20.glGetAttribLocation(hudProgram, "aPos")
            val tuv = GLES20.glGetAttribLocation(hudProgram, "aUv")
            tbMesh.positions.position(0)
            tbMesh.uvs?.position(0)
            GLES20.glEnableVertexAttribArray(tp)
            GLES20.glEnableVertexAttribArray(tuv)
            GLES20.glVertexAttribPointer(tp, 3, GLES20.GL_FLOAT, false, 0, tbMesh.positions)
            GLES20.glVertexAttribPointer(tuv, 2, GLES20.GL_FLOAT, false, 0, tbMesh.uvs)
            tbMesh.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, tbMesh.indexCount, GLES20.GL_UNSIGNED_SHORT, tbMesh.indices)
            GLES20.glDisableVertexAttribArray(tp)
            GLES20.glDisableVertexAttribArray(tuv)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }

        // 3. Gaze Reticle / Fuse Progress Ring (drawn centered in camera space)
        if (drawReticle) {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(reticleProgram)
            val aspectScale = 1f / max(0.5f, viewportAspect)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(reticleProgram, "uAspect"), aspectScale)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(reticleProgram, "uFuse"), cfg.gazeProgress.coerceIn(0f, 1f))
            GLES20.glUniform1f(GLES20.glGetUniformLocation(reticleProgram, "uActive"), if (cfg.showGazeOnHit) 1f else 0.55f)
            val rp = GLES20.glGetAttribLocation(reticleProgram, "aPos")
            reticleBuffer.position(0)
            GLES20.glEnableVertexAttribArray(rp)
            GLES20.glVertexAttribPointer(rp, 2, GLES20.GL_FLOAT, false, 0, reticleBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(rp)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        }
    }

    private fun drawLensPass(
        cfg: VrRenderConfig,
        leftEyePass: Boolean,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        mode: Int // 1 = VR distortion single eye, 2 = Anaglyph composite
    ) {
        val s = cfg.settings
        GLES20.glViewport(x, y, w, h)
        GLES20.glUseProgram(lensProgram)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (leftEyePass) texLeft else texRight)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uLeftTex"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texRight)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uRightTex"), 1)

        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uMode"), mode)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uAnaglyphColor"), if (s.anaglyphByColour) 1 else 0)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uDistortOn"), if (s.lensDistortionEnabled && mode == 1) 1 else 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uK1"), (s.lensK1Milli / 1000f).coerceIn(0f, 0.35f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uK2"), (s.lensK2Milli / 1000f).coerceIn(0f, 0.25f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uK3"), (s.lensK3Milli / 1000f).coerceIn(0f, 0.15f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uChroma"), s.chromaticAberration / 1000f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uEyeScale"), (s.eyeScalePercent / 100f).coerceIn(0.75f, 1.0f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uEyeWindow"), (s.eyeWindowPercent / 100f).coerceIn(0.85f, 1.0f))
        val halfWmm = if (cfg.physicalXdpi >= 120f) ((viewW * 0.5f) / cfg.physicalXdpi) * 25.4f else 0f
        val autoShift = if (halfWmm in 57.5f..95f) {
            val targetHalfIpdMm = (s.lensSpacingMm * 0.5f).coerceIn(26f, 36f)
            ((halfWmm * 0.5f - targetHalfIpdMm) / halfWmm).coerceIn(-0.04f, 0.14f)
        } else {
            0.065f
        }
        val manualShift = (s.eyeShiftPercent / 100f).coerceIn(-0.06f, 0.06f)
        // Positive uEyeShift moves centered=(vUv-(0.5+uEyeShift)) right -> pulls left eye inward to real 63mm IPD!
        val shiftSign = if (leftEyePass) 1f else -1f
        GLES20.glUniform1f(GLES20.glGetUniformLocation(lensProgram, "uEyeShift"), shiftSign * (autoShift + manualShift).coerceIn(-0.06f, 0.16f))
        GLES20.glUniform1i(GLES20.glGetUniformLocation(lensProgram, "uSoftEdge"), if (s.lensSoftEdge) 1 else 0)

        val aPos = GLES20.glGetAttribLocation(lensProgram, "aPos")
        val aUv = GLES20.glGetAttribLocation(lensProgram, "aUv")
        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)
        quadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aUv)
    }

    override fun onFrameAvailable(surfaceTexture: SurfaceTexture?) {
        frameAvailable = true
    }

    fun setHeadAngles(yawDeg: Float, pitchDeg: Float, rollDeg: Float) {
        if (!hasInitialPose) {
            targetYawDeg = yawDeg
            targetPitchDeg = pitchDeg
            targetRollDeg = rollDeg
            prevTargetYaw = yawDeg
            prevTargetPitch = pitchDeg
            yawOffsetDeg = yawDeg
            pitchOffsetDeg = pitchDeg.coerceIn(-75f, 75f)
            touchYawDeg = 0f
            touchPitchDeg = 0f
            smoothYaw = 0f
            smoothPitch = 0f
            hasInitialPose = true
            return
        }
        if (config.settings.idleDriftCorrection) {
            if (abs(angleDelta(yawDeg, targetYawDeg)) > 0.04f) targetYawDeg = yawDeg
            if (abs(pitchDeg - targetPitchDeg) > 0.04f) targetPitchDeg = pitchDeg
            if (abs(rollDeg - targetRollDeg) > 0.08f) targetRollDeg = rollDeg
        } else {
            targetYawDeg = yawDeg
            targetPitchDeg = pitchDeg
            targetRollDeg = rollDeg
        }
    }

    fun resetInitialPose() {
        hasInitialPose = false
    }

    fun addTouchDrag(dxDeg: Float, dyDeg: Float) {
        touchYawDeg = (touchYawDeg + dxDeg) % 360f
        touchPitchDeg = (touchPitchDeg + dyDeg).coerceIn(-80f, 80f)
    }

    fun recenter() {
        yawOffsetDeg = targetYawDeg
        pitchOffsetDeg = targetPitchDeg.coerceIn(-75f, 75f)
        touchYawDeg = 0f
        touchPitchDeg = 0f
        smoothYaw = 0f
        smoothPitch = 0f
    }

    fun getLookPitchDeg(): Float = smoothPitch

    fun getLookYawDeg(): Float = angleDelta(smoothYaw, 0f)

    fun getLookDirection(out: FloatArray) {
        out[0] = lookX
        out[1] = lookY
        out[2] = lookZ
    }

    private fun angleDelta(target: Float, current: Float): Float {
        var d = (target - current) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    fun submitBrowserFrame(bitmap: Bitmap) {
        synchronized(bitmapLock) {
            pendingBrowserBitmap = bitmap
        }
    }

    fun submitHudBitmap(bitmap: Bitmap) {
        synchronized(hudLock) {
            pendingHudBitmap = bitmap
        }
    }

    fun submitTopBarBitmap(bitmap: Bitmap) {
        synchronized(topBarLock) {
            pendingTopBarBitmap = bitmap
        }
    }

    private fun create2dTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun createOesTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun buildReticleVertices(): FloatBuffer = makeFloatBuffer(floatArrayOf(
        -0.06f, -0.06f,
         0.06f, -0.06f,
        -0.06f,  0.06f,
         0.06f,  0.06f
    ))

    private fun makeFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            position(0)
        }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("VrShaderRenderer", "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private fun linkProgram(vs: String, fs: String): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compileShader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(p, compileShader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("VrShaderRenderer", "Program link error: ${GLES20.glGetProgramInfoLog(p)}")
        }
        return p
    }

    companion object {
        private const val ROOM_VS = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute vec4 aColor;
            varying vec4 vColor;
            varying vec3 vPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vColor = aColor;
                vPos = aPos;
            }
        """

        private const val ROOM_FS = """
            precision mediump float;
            varying vec4 vColor;
            varying vec3 vPos;
            uniform float uBrightness;
            uniform float uFilmLight;
            void main() {
                float distToScreen = length(vPos - vec3(0.0, 0.2, -4.8));
                float bounce = clamp(1.0 - distToScreen / 13.0, 0.0, 1.0);
                float sens = vColor.a;
                vec3 filmTint = vec3(0.42, 0.56, 1.0) * (bounce * bounce * uFilmLight * 0.55 * sens);
                vec3 col = vColor.rgb * mix(1.0, uBrightness, sens) + filmTint;
                gl_FragColor = vec4(col, 1.0);
            }
        """

        private const val SCREEN_VS = """
            uniform mat4 uMvp;
            uniform mat4 uTexMat;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                vUv = aUv;
            }
        """

        private const val BROWSER_FS = """
            precision mediump float;
            uniform sampler2D uTex;
            varying vec2 vUv;
            void main() {
                // Flip V for Android Bitmap top-down coordinates
                gl_FragColor = texture2D(uTex, vec2(vUv.x, 1.0 - vUv.y));
            }
        """

        private const val HUD_FS = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uAlpha;
            varying vec2 vUv;
            void main() {
                vec4 col = texture2D(uTex, vec2(vUv.x, 1.0 - vUv.y));
                gl_FragColor = vec4(col.rgb, col.a * uAlpha);
            }
        """

        private const val HALO_FS = """
            precision mediump float;
            uniform vec4 uGlow;
            varying vec2 vUv;
            void main() {
                vec2 p = (vUv - 0.5) * 2.0;
                float d = length(vec2(p.x * 0.92, p.y * 1.15));
                float falloff = smoothstep(1.05, 0.08, d);
                float a = falloff * falloff * uGlow.a;
                gl_FragColor = vec4(uGlow.rgb, a);
            }
        """

        private const val SCREEN_FS = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTex;
            uniform mat4 uTexMat;
            uniform int uStereoMode;
            uniform int uEye;
            uniform int uHalfWidth;
            uniform int uHalfHeight;
            uniform int uEac;
            uniform int uFisheye;
            varying vec2 vUv;

            vec2 mapEac(vec2 eq) {
                float lon = (eq.x - 0.5) * 6.2831853;
                float lat = (eq.y - 0.5) * 3.1415926;
                vec3 d = vec3(sin(lon) * cos(lat), sin(lat), -cos(lon) * cos(lat));
                vec3 ad = abs(d);
                float faceX = 0.0;
                float faceY = 0.0;
                vec2 fuv = vec2(0.0);
                if (ad.z >= ad.x && ad.z >= ad.y) {
                    if (d.z < 0.0) { faceX = 1.0; faceY = 1.0; fuv = vec2(d.x / ad.z, d.y / ad.z); }
                    else { faceX = 1.0; faceY = 0.0; fuv = vec2(-d.x / ad.z, d.y / ad.z); }
                } else if (ad.x >= ad.y) {
                    if (d.x > 0.0) { faceX = 2.0; faceY = 1.0; fuv = vec2(d.z / ad.x, d.y / ad.x); }
                    else { faceX = 0.0; faceY = 1.0; fuv = vec2(-d.z / ad.x, d.y / ad.x); }
                } else {
                    if (d.y > 0.0) { faceX = 2.0; faceY = 0.0; fuv = vec2(d.x / ad.y, d.z / ad.y); }
                    else { faceX = 0.0; faceY = 0.0; fuv = vec2(d.x / ad.y, -d.z / ad.y); }
                }
                vec2 eacUv = atan(fuv) * 0.63661977 * 0.5 + 0.5;
                return vec2((faceX + clamp(eacUv.x, 0.002, 0.998)) / 3.0, (faceY + clamp(eacUv.y, 0.002, 0.998)) / 2.0);
            }

            void main() {
                vec2 uv = vUv;
                if (uEac == 1) {
                    uv = mapEac(uv);
                } else if (uFisheye == 1) {
                    vec2 p = (uv - 0.5) * 2.0;
                    float r = length(p);
                    if (r > 1.0) { gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0); return; }
                    uv = p * 0.49 + 0.5;
                }
                if (uStereoMode == 1 || uHalfWidth == 1) {
                    float eyeF = (uHalfWidth == 1) ? 0.0 : float(uEye);
                    uv.x = uv.x * 0.5 + eyeF * 0.5;
                } else if (uStereoMode == 2 || uHalfHeight == 1) {
                    float eyeF = (uHalfHeight == 1) ? 0.0 : float(uEye);
                    uv.y = uv.y * 0.5 + (1.0 - eyeF) * 0.5;
                }
                vec2 finalUv = (uTexMat * vec4(uv, 0.0, 1.0)).xy;
                gl_FragColor = texture2D(uTex, finalUv);
            }
        """

        private const val RETICLE_VS = """
            attribute vec2 aPos;
            uniform float uAspect;
            varying vec2 vLocal;
            void main() {
                gl_Position = vec4(aPos.x * uAspect, aPos.y, 0.0, 1.0);
                vLocal = aPos / 0.06;
            }
        """

        private const val RETICLE_FS = """
            precision mediump float;
            varying vec2 vLocal;
            uniform float uFuse;
            uniform float uActive;
            void main() {
                float r = length(vLocal);
                float dot = smoothstep(0.26, 0.14, r);
                float ring = smoothstep(0.11, 0.04, abs(r - 0.72));
                float angle = (atan(vLocal.y, vLocal.x) + 3.1415926) / 6.2831853;
                float fuseFill = (uFuse > 0.01 && angle <= uFuse) ? ring : 0.0;
                float alpha = max(dot * 0.9, max(ring * 0.35 * uActive, fuseFill));
                vec3 col = mix(vec3(0.92, 0.95, 1.0), vec3(0.42, 0.55, 1.0), clamp(fuseFill + (uActive > 0.8 ? 0.4 : 0.0), 0.0, 1.0));
                if (alpha < 0.03) discard;
                gl_FragColor = vec4(col, alpha);
            }
        """

        private const val LENS_VS = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vUv = aUv;
            }
        """

        private const val LENS_FS = """
            precision mediump float;
            uniform sampler2D uLeftTex;
            uniform sampler2D uRightTex;
            uniform int uMode;
            uniform int uAnaglyphColor;
            uniform int uDistortOn;
            uniform float uK1;
            uniform float uK2;
            uniform float uK3;
            uniform float uChroma;
            uniform float uEyeScale;
            uniform float uEyeWindow;
            uniform float uEyeShift;
            uniform int uSoftEdge;
            varying vec2 vUv;

            vec2 distort(vec2 p, float extra) {
                float r2 = dot(p, p);
                float r4 = r2 * r2;
                float r6 = r4 * r2;
                float f = 1.0 + uK1 * r2 + uK2 * r4 + uK3 * r6 + extra * r2;
                return p * f;
            }

            void main() {
                if (uMode == 2) {
                    vec3 L = texture2D(uLeftTex, vUv).rgb;
                    vec3 R = texture2D(uRightTex, vUv).rgb;
                    if (uAnaglyphColor == 1) {
                        gl_FragColor = vec4(L.r, R.g, R.b, 1.0);
                    } else {
                        float lg = dot(L, vec3(0.299, 0.587, 0.114));
                        float rg = dot(R, vec3(0.299, 0.587, 0.114));
                        gl_FragColor = vec4(lg, rg, rg, 1.0);
                    }
                    return;
                }

                vec2 centered = (vUv - vec2(0.5 + uEyeShift, 0.5)) * 2.0 / max(0.7, uEyeScale);
                float radius = length(centered);
                if (radius > uEyeWindow * 1.22) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }

                vec2 uvR, uvG, uvB;
                if (uDistortOn == 1) {
                    uvR = distort(centered, uChroma) * 0.5 + 0.5;
                    uvG = distort(centered, 0.0) * 0.5 + 0.5;
                    uvB = distort(centered, -uChroma) * 0.5 + 0.5;
                } else {
                    uvR = centered * 0.5 + 0.5;
                    uvG = uvR;
                    uvB = uvR;
                }

                if (uvG.x < 0.0 || uvG.x > 1.0 || uvG.y < 0.0 || uvG.y > 1.0) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }

                vec3 col;
                col.r = texture2D(uLeftTex, clamp(uvR, 0.0, 1.0)).r;
                col.g = texture2D(uLeftTex, uvG).g;
                col.b = texture2D(uLeftTex, clamp(uvB, 0.0, 1.0)).b;

                if (uSoftEdge == 1) {
                    float vig = smoothstep(uEyeWindow * 1.15, uEyeWindow * 0.78, radius);
                    col *= vig;
                }
                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
