package io.playervrz.app.vr

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max

/**
 * Dedicated OpenGL ES 2.0 optical lens renderer for Site-VR Passthrough mode.
 *
 * Takes the live hardware-accelerated WebView VirtualDisplay texture (OES) from
 * site-owned VR players (AstalaVR, DeoVR, WebXR, etc.) and applies:
 *  - Real Brown-Conrady K1/K2/K3 barrel distortion + RGB chromatic aberration
 *  - Exact rounded lens contour & curved lateral falloff on pure OLED black
 *  - Guaranteed pure OLED black center nose-bridge divider (removes flat center seam)
 *  - Automatic physical IPD centering from display xdpi + user lens calibration
 */
class SiteVrLensRenderer(
    private val onSurfaceTextureReady: (SurfaceTexture) -> Unit
) : GLSurfaceView.Renderer, SurfaceTexture.OnFrameAvailableListener {

    @Volatile var config: SiteVrLensConfig = SiteVrLensConfig()
    @Volatile private var frameAvailable = false

    private var oesTexId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private val texMatrix = FloatArray(16)
    private var program = 0
    private lateinit var quadBuffer: FloatBuffer

    private var viewW = 1920
    private var viewH = 1080

    override fun onSurfaceCreated(gl: GL10?, eglConfig: EGLConfig?) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        Matrix.setIdentityM(texMatrix, 0)

        quadBuffer = ByteBuffer.allocateDirect(4 * 4 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(
                    floatArrayOf(
                        -1f, -1f, 0f, 0f,
                         1f, -1f, 1f, 0f,
                        -1f,  1f, 0f, 1f,
                         1f,  1f, 1f, 1f
                    )
                )
                position(0)
            }

        oesTexId = createOesTexture()
        surfaceTexture = SurfaceTexture(oesTexId).apply {
            setOnFrameAvailableListener(this@SiteVrLensRenderer)
        }
        program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        onSurfaceTextureReady(surfaceTexture!!)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = max(1, width)
        viewH = max(1, height)
        GLES20.glViewport(0, 0, viewW, viewH)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (frameAvailable) {
            runCatching {
                surfaceTexture?.updateTexImage()
                surfaceTexture?.getTransformMatrix(texMatrix)
            }
            frameAvailable = false
        }

        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val cfg = config
        val halfW = viewW / 2
        val baseShift = cfg.computeEyeShift(viewW)

        drawEye(cfg, isLeft = true, vpX = 0, vpW = halfW, eyeShift = baseShift)
        drawEye(cfg, isLeft = false, vpX = halfW, vpW = viewW - halfW, eyeShift = -baseShift)
    }

    private fun drawEye(cfg: SiteVrLensConfig, isLeft: Boolean, vpX: Int, vpW: Int, eyeShift: Float) {
        GLES20.glViewport(vpX, 0, vpW, viewH)
        GLES20.glUseProgram(program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMat"), 1, false, texMatrix, 0)

        val activeEye = if (cfg.eyeSwap) (if (isLeft) 1 else 0) else (if (isLeft) 0 else 1)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uLeftViewport"), if (isLeft) 1 else 0)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uActiveEye"), activeEye)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uSbsMode"), if (cfg.sbsMode) 1 else 0)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uDistortOn"), if (cfg.distortionEnabled) 1 else 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uK1"), cfg.k1)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uK2"), cfg.k2)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uK3"), cfg.k3)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMaskK1"), cfg.maskK1)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMaskK2"), cfg.maskK2)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMaskK3"), cfg.maskK3)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uChroma"), cfg.chroma)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uEyeScale"), cfg.eyeScale.coerceIn(0.75f, 1.0f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uEyeWindow"), cfg.eyeWindow.coerceIn(0.80f, 1.0f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uEyeShift"), eyeShift)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBridgeRatio"), cfg.bridgeRatio)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uSoftEdge"), if (cfg.softEdge) 1 else 0)

        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aUv = GLES20.glGetAttribLocation(program, "aUv")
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

    fun getCurrentViewSize(): Pair<Int, Int> = viewW to viewH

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

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) Log.e("SiteVrLensRenderer", "Shader compile error: ${GLES20.glGetShaderInfoLog(s)}")
        return s
    }

    private fun linkProgram(vs: String, fs: String): Int {
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compileShader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(p, compileShader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(p)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) Log.e("SiteVrLensRenderer", "Program link error: ${GLES20.glGetProgramInfoLog(p)}")
        return p
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
                vUv = aUv;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTex;
            uniform mat4 uTexMat;
            uniform int uLeftViewport;
            uniform int uActiveEye;
            uniform int uSbsMode;
            uniform int uDistortOn;
            uniform float uK1;
            uniform float uK2;
            uniform float uK3;
            uniform float uMaskK1;
            uniform float uMaskK2;
            uniform float uMaskK3;
            uniform float uChroma;
            uniform float uEyeScale;
            uniform float uEyeWindow;
            uniform float uEyeShift;
            uniform float uBridgeRatio;
            uniform int uSoftEdge;
            varying vec2 vUv;

            vec2 distortK(vec2 p, float k1, float k2, float k3, float extra) {
                float r2 = dot(p, p);
                float r4 = r2 * r2;
                float r6 = r4 * r2;
                float f = 1.0 + k1 * r2 + k2 * r4 + k3 * r6 + extra * r2;
                return p * f;
            }

            vec2 mapEyeUv(vec2 eyeUv) {
                if (uSbsMode == 1) {
                    float eyeOffset = (uActiveEye == 0) ? 0.0 : 0.5;
                    return vec2(eyeUv.x * 0.5 + eyeOffset, eyeUv.y);
                }
                return eyeUv;
            }

            void main() {
                // Guaranteed pure OLED black center nose-bridge divider (no harsh pixel seam)
                float innerDist = (uLeftViewport == 1) ? (1.0 - vUv.x) : vUv.x;
                float outerDist = (uLeftViewport == 1) ? vUv.x : (1.0 - vUv.x);
                if (innerDist < uBridgeRatio || outerDist < 0.015) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }
                float bridgeFeather = smoothstep(uBridgeRatio, uBridgeRatio + 0.009, innerDist);
                float outerFeather = smoothstep(0.015, 0.025, outerDist);

                vec2 centered = (vUv - vec2(0.5 + uEyeShift, 0.5)) * 2.0 / max(0.7, uEyeScale);
                float radius = length(centered);
                float maxRadius = uEyeWindow * 1.22;
                if (radius > maxRadius) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }

                // Rounded barrel optical silhouette mask (matches reference VR lens contour even at mild K1/K2)
                vec2 maskUv = distortK(centered, uMaskK1, uMaskK2, uMaskK3, 0.0) * 0.5 + 0.5;
                if (maskUv.x < 0.0 || maskUv.x > 1.0 || maskUv.y < 0.0 || maskUv.y > 1.0) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }
                float mx = smoothstep(0.0, 0.018, min(maskUv.x, 1.0 - maskUv.x));
                float my = smoothstep(0.0, 0.018, min(maskUv.y, 1.0 - maskUv.y));
                float edgeAa = mx * my * bridgeFeather * outerFeather;

                vec2 uvR, uvG, uvB;
                if (uDistortOn == 1) {
                    uvR = distortK(centered, uK1, uK2, uK3, uChroma) * 0.5 + 0.5;
                    uvG = distortK(centered, uK1, uK2, uK3, 0.0) * 0.5 + 0.5;
                    uvB = distortK(centered, uK1, uK2, uK3, -uChroma) * 0.5 + 0.5;
                } else {
                    uvR = centered * 0.5 + 0.5;
                    uvG = uvR;
                    uvB = uvR;
                }

                if (uvG.x < 0.0 || uvG.x > 1.0 || uvG.y < 0.0 || uvG.y > 1.0) {
                    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                    return;
                }

                vec2 sampleR = (uTexMat * vec4(mapEyeUv(clamp(uvR, 0.0, 1.0)), 0.0, 1.0)).xy;
                vec2 sampleG = (uTexMat * vec4(mapEyeUv(uvG), 0.0, 1.0)).xy;
                vec2 sampleB = (uTexMat * vec4(mapEyeUv(clamp(uvB, 0.0, 1.0)), 0.0, 1.0)).xy;

                vec3 col;
                col.r = texture2D(uTex, sampleR).r;
                col.g = texture2D(uTex, sampleG).g;
                col.b = texture2D(uTex, sampleB).b;

                float alphaVig = edgeAa;
                if (uSoftEdge == 1) {
                    alphaVig *= smoothstep(uEyeWindow * 1.15, uEyeWindow * 0.78, radius);
                }
                gl_FragColor = vec4(col * alphaVig, 1.0);
            }
        """
    }
}
