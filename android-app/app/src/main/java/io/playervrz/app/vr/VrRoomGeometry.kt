package io.playervrz.app.vr

import io.playervrz.app.data.ScreenType
import io.playervrz.app.data.VrEnvironment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GlMesh(
    val positions: FloatBuffer,
    val uvs: FloatBuffer?,
    val colors: FloatBuffer?,
    val indices: ShortBuffer,
    val indexCount: Int
)

/**
 * Original procedural 3D geometry generator for VR video screens, curved virtual browser monitors,
 * and 8 architectural VR rooms (Cinema, Theater, Home Theater, Ember Cave, Lounge Dusk, Ambient, etc.).
 */
object VrRoomGeometry {

    private fun floatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data)
            position(0)
        }

    private fun shortBuffer(data: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(data.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(data)
            position(0)
        }

    fun buildScreenMesh(
        type: ScreenType,
        distanceM: Float,
        zoomPercent: Int,
        curvatureDeg: Int,
        customPanoDeg: Int,
        videoAspect: Float
    ): GlMesh {
        val aspect = videoAspect.coerceIn(0.6f, 2.8f)
        val zoom = (zoomPercent / 100f).coerceIn(0.5f, 2.5f)
        return when (type) {
            ScreenType.FLAT -> buildCurvedPanel(
                distanceM = distanceM.coerceIn(2.0f, 9.0f),
                widthM = distanceM.coerceIn(2.0f, 9.0f) * 1.18f * zoom,
                aspect = aspect,
                curvatureDeg = curvatureDeg.toFloat(),
                cols = 48,
                rows = 16
            )
            ScreenType.DOME_180 -> buildDome(radius = 12f, hSpanDeg = 180f, vSpanDeg = 180f, cols = 64, rows = 32)
            ScreenType.DOME_220 -> buildDome(radius = 12f, hSpanDeg = 220f, vSpanDeg = 180f, cols = 64, rows = 32)
            ScreenType.DOME_270 -> buildDome(radius = 12f, hSpanDeg = 270f, vSpanDeg = 180f, cols = 72, rows = 32)
            ScreenType.CUSTOM -> buildDome(
                radius = 12f,
                hSpanDeg = customPanoDeg.coerceIn(60, 360).toFloat(),
                vSpanDeg = if (customPanoDeg >= 300) 180f else 150f,
                cols = 72,
                rows = 32
            )
            ScreenType.SPHERE_360, ScreenType.EAC_360 -> buildDome(
                radius = 12f,
                hSpanDeg = 360f,
                vSpanDeg = 180f,
                cols = 72,
                rows = 36
            )
        }
    }

    /**
     * Curved virtual screen facing viewer along -Z. Used for both Flat/Curved cinema mode
     * and the live VR Web Browser screen.
     */
    fun buildCurvedPanel(
        distanceM: Float,
        widthM: Float,
        aspect: Float,
        curvatureDeg: Float,
        cols: Int = 40,
        rows: Int = 12,
        centerY: Float = 0.0f
    ): GlMesh {
        val heightM = widthM / aspect.coerceIn(0.6f, 2.8f)
        val vertCount = (cols + 1) * (rows + 1)
        val pos = FloatArray(vertCount * 3)
        val uv = FloatArray(vertCount * 2)
        val curveRad = Math.toRadians(curvatureDeg.coerceIn(-120f, 120f).toDouble()).toFloat()

        var vp = 0
        var vt = 0
        for (r in 0..rows) {
            val v = r.toFloat() / rows.toFloat()
            val y = centerY + (0.5f - v) * heightM
            for (c in 0..cols) {
                val u = c.toFloat() / cols.toFloat()
                val s = u - 0.5f // -0.5 .. 0.5
                val x: Float
                val z: Float
                if (abs(curveRad) < 0.02f) {
                    x = s * widthM
                    z = -distanceM
                } else {
                    val radius = widthM / abs(curveRad)
                    val angle = s * abs(curveRad)
                    x = sin(angle) * radius
                    val sag = radius * (1f - cos(angle))
                    // Positive curvature bends edges toward viewer (+Z)
                    z = if (curveRad > 0f) -distanceM + sag else -distanceM - sag
                }
                pos[vp++] = x
                pos[vp++] = y
                pos[vp++] = z

                uv[vt++] = u
                uv[vt++] = 1f - v
            }
        }

        val indices = ShortArray(cols * rows * 6)
        var ii = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val a = (r * (cols + 1) + c).toShort()
                val b = (a + 1).toShort()
                val d = ((r + 1) * (cols + 1) + c).toShort()
                val e = (d + 1).toShort()
                indices[ii++] = a
                indices[ii++] = d
                indices[ii++] = b
                indices[ii++] = b
                indices[ii++] = d
                indices[ii++] = e
            }
        }
        return GlMesh(floatBuffer(pos), floatBuffer(uv), null, shortBuffer(indices), indices.size)
    }

    /**
     * Exact ray-panel intersection for VR Browser gaze cursor & click projection.
     * Ray starts at origin (0,0,0) with direction (dx, dy, dz). Returns normalized web (u, v) in [0..1]
     * where u=0 is left, v=0 is top.
     */
    fun raycastCurvedPanel(
        dx: Float,
        dy: Float,
        dz: Float,
        distanceM: Float,
        widthM: Float,
        aspect: Float,
        curvatureDeg: Float,
        centerY: Float = 0.0f
    ): Pair<Float, Float>? {
        val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-5f) return null
        val rx = dx / len
        val ry = dy / len
        val rz = dz / len
        if (rz >= -0.05f) return null

        val heightM = widthM / aspect.coerceIn(0.6f, 2.8f)
        val curveRad = Math.toRadians(curvatureDeg.coerceIn(-120f, 120f).toDouble()).toFloat()

        val hitX: Float
        val hitY: Float
        if (abs(curveRad) < 0.02f) {
            val t = -distanceM / rz
            if (t <= 0f) return null
            hitX = rx * t
            hitY = ry * t
            val u = hitX / widthM + 0.5f
            val v = 0.5f - (hitY - centerY) / heightM
            return if (u in 0f..1f && v in 0f..1f) u to v else null
        }

        // Approximate ray hit on curved cylinder using 2-step fixed-point refinement
        var estZ = -distanceM
        var t = estZ / rz
        repeat(4) {
            t = estZ / rz
            val x = rx * t
            val radius = widthM / abs(curveRad)
            val ratio = (x / radius).coerceIn(-0.99f, 0.99f)
            val sag = radius * (1f - kotlin.math.sqrt(max(0f, 1f - ratio * ratio)))
            estZ = if (curveRad > 0f) -distanceM + sag else -distanceM - sag
        }
        if (t <= 0f) return null
        hitX = rx * t
        hitY = ry * t
        val radius = widthM / abs(curveRad)
        val ratio = (hitX / radius).coerceIn(-1f, 1f)
        val angle = kotlin.math.asin(ratio)
        val u = (angle / abs(curveRad)) + 0.5f
        val v = 0.5f - (hitY - centerY) / heightM
        return if (u in 0f..1f && v in 0f..1f) u to v else null
    }

    /**
     * Inward-facing dome or full sphere centered at origin looking down -Z at u=0.5, v=0.5.
     */
    private fun buildDome(
        radius: Float,
        hSpanDeg: Float,
        vSpanDeg: Float,
        cols: Int,
        rows: Int
    ): GlMesh {
        val hSpan = Math.toRadians(hSpanDeg.toDouble()).toFloat()
        val vSpan = Math.toRadians(vSpanDeg.toDouble()).toFloat()
        val vertCount = (cols + 1) * (rows + 1)
        val pos = FloatArray(vertCount * 3)
        val uv = FloatArray(vertCount * 2)

        var vp = 0
        var vt = 0
        for (r in 0..rows) {
            val v = r.toFloat() / rows.toFloat() // 0 bottom .. 1 top
            val lat = (v - 0.5f) * vSpan
            val cosLat = cos(lat)
            val sinLat = sin(lat)
            for (c in 0..cols) {
                val u = c.toFloat() / cols.toFloat() // 0 left .. 1 right
                val lon = (u - 0.5f) * hSpan
                val x = sin(lon) * cosLat * radius
                val y = sinLat * radius
                val z = -cos(lon) * cosLat * radius

                pos[vp++] = x
                pos[vp++] = y
                pos[vp++] = z

                uv[vt++] = u
                uv[vt++] = v
            }
        }

        val indices = ShortArray(cols * rows * 6)
        var ii = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val a = (r * (cols + 1) + c).toShort()
                val b = (a + 1).toShort()
                val d = ((r + 1) * (cols + 1) + c).toShort()
                val e = (d + 1).toShort()
                indices[ii++] = a
                indices[ii++] = b
                indices[ii++] = d
                indices[ii++] = b
                indices[ii++] = e
                indices[ii++] = d
            }
        }
        return GlMesh(floatBuffer(pos), floatBuffer(uv), null, shortBuffer(indices), indices.size)
    }

    /**
     * Generates a rich, original 3D architectural room for each VrEnvironment preset.
     * Vertex color alpha stores film-light sensitivity (0 = fixed glow accent, 1 = lit by screen).
     */
    fun buildRoomMesh(env: VrEnvironment): GlMesh? {
        if (env == VrEnvironment.NONE) return null

        val builder = RoomBuilder()
        when (env) {
            VrEnvironment.CINEMA -> buildHall(
                builder,
                wallA = rgb(0.08f, 0.09f, 0.12f, 0.9f),
                wallB = rgb(0.05f, 0.06f, 0.09f, 0.7f),
                floorCol = rgb(0.06f, 0.07f, 0.10f, 1.0f),
                ceilCol = rgb(0.04f, 0.05f, 0.07f, 0.55f),
                stripCol = rgb(0.28f, 0.44f, 0.95f, 0.0f),
                seatCol = rgb(0.11f, 0.12f, 0.18f, 0.65f),
                curtainCol = null,
                width = 11.5f, height = 6.2f, backZ = 6.5f, frontZ = -7.0f
            )
            VrEnvironment.CINEMA_EMBER -> buildHall(
                builder,
                wallA = rgb(0.12f, 0.08f, 0.07f, 0.9f),
                wallB = rgb(0.08f, 0.05f, 0.04f, 0.7f),
                floorCol = rgb(0.09f, 0.06f, 0.05f, 1.0f),
                ceilCol = rgb(0.05f, 0.03f, 0.03f, 0.5f),
                stripCol = rgb(0.95f, 0.46f, 0.18f, 0.0f),
                seatCol = rgb(0.16f, 0.08f, 0.07f, 0.6f),
                curtainCol = rgb(0.22f, 0.06f, 0.05f, 0.55f),
                width = 11.5f, height = 6.2f, backZ = 6.5f, frontZ = -7.0f
            )
            VrEnvironment.THEATER -> buildHall(
                builder,
                wallA = rgb(0.11f, 0.07f, 0.09f, 0.85f),
                wallB = rgb(0.07f, 0.05f, 0.07f, 0.7f),
                floorCol = rgb(0.08f, 0.05f, 0.06f, 1.0f),
                ceilCol = rgb(0.05f, 0.04f, 0.06f, 0.5f),
                stripCol = rgb(0.92f, 0.72f, 0.34f, 0.0f),
                seatCol = rgb(0.24f, 0.06f, 0.08f, 0.6f),
                curtainCol = rgb(0.32f, 0.06f, 0.09f, 0.7f),
                width = 13.0f, height = 7.4f, backZ = 7.5f, frontZ = -7.5f
            )
            VrEnvironment.THEATER_MIDNIGHT -> buildHall(
                builder,
                wallA = rgb(0.05f, 0.07f, 0.14f, 0.85f),
                wallB = rgb(0.03f, 0.05f, 0.10f, 0.65f),
                floorCol = rgb(0.04f, 0.06f, 0.12f, 1.0f),
                ceilCol = rgb(0.02f, 0.04f, 0.09f, 0.45f),
                stripCol = rgb(0.45f, 0.62f, 1.0f, 0.0f),
                seatCol = rgb(0.08f, 0.10f, 0.20f, 0.6f),
                curtainCol = rgb(0.07f, 0.10f, 0.22f, 0.65f),
                width = 12.8f, height = 7.2f, backZ = 7.2f, frontZ = -7.4f
            )
            VrEnvironment.HOME_THEATER -> buildHall(
                builder,
                wallA = rgb(0.16f, 0.12f, 0.09f, 0.9f),
                wallB = rgb(0.11f, 0.08f, 0.06f, 0.75f),
                floorCol = rgb(0.13f, 0.09f, 0.07f, 1.0f),
                ceilCol = rgb(0.08f, 0.07f, 0.06f, 0.5f),
                stripCol = rgb(0.95f, 0.78f, 0.52f, 0.0f),
                seatCol = rgb(0.18f, 0.15f, 0.14f, 0.7f),
                curtainCol = null,
                width = 9.0f, height = 4.6f, backZ = 5.0f, frontZ = -6.2f
            )
            VrEnvironment.LOUNGE_DUSK -> buildGradientDome(
                builder,
                zenith = rgb(0.05f, 0.06f, 0.16f, 0.2f),
                horizon = rgb(0.32f, 0.18f, 0.26f, 0.35f),
                ground = rgb(0.06f, 0.05f, 0.09f, 0.9f),
                floorAccent = rgb(0.55f, 0.32f, 0.68f, 0.0f)
            )
            VrEnvironment.CAVE_EMBER -> buildGradientDome(
                builder,
                zenith = rgb(0.04f, 0.03f, 0.03f, 0.35f),
                horizon = rgb(0.24f, 0.10f, 0.05f, 0.55f),
                ground = rgb(0.07f, 0.04f, 0.03f, 1.0f),
                floorAccent = rgb(0.92f, 0.38f, 0.14f, 0.0f)
            )
            VrEnvironment.AMBIENT -> buildGradientDome(
                builder,
                zenith = rgb(0.03f, 0.05f, 0.10f, 0.3f),
                horizon = rgb(0.09f, 0.13f, 0.22f, 0.6f),
                ground = rgb(0.03f, 0.04f, 0.07f, 1.0f),
                floorAccent = rgb(0.32f, 0.45f, 0.95f, 0.0f)
            )
            VrEnvironment.NONE -> return null
        }

        return builder.build()
    }

    private fun rgb(r: Float, g: Float, b: Float, a: Float) = floatArrayOf(r, g, b, a)

    private fun buildHall(
        b: RoomBuilder,
        wallA: FloatArray,
        wallB: FloatArray,
        floorCol: FloatArray,
        ceilCol: FloatArray,
        stripCol: FloatArray,
        seatCol: FloatArray,
        curtainCol: FloatArray?,
        width: Float,
        height: Float,
        backZ: Float,
        frontZ: Float
    ) {
        val hw = width * 0.5f
        val floorY = -2.35f
        val ceilY = floorY + height

        // Main floor
        b.quad(-hw, floorY, frontZ, hw, floorY, frontZ, hw, floorY, backZ, -hw, floorY, backZ, floorCol)
        // Aisle guide strips elevated cleanly (+0.08m) so zero z-fighting even on 16-bit depth GPUs
        for (ax in listOf(-hw * 0.48f, hw * 0.48f)) {
            b.quad(
                ax - 0.055f, floorY + 0.08f, frontZ + 1.5f,
                ax + 0.055f, floorY + 0.08f, frontZ + 1.5f,
                ax + 0.055f, floorY + 0.08f, backZ - 0.6f,
                ax - 0.055f, floorY + 0.08f, backZ - 0.6f,
                stripCol
            )
        }
        // Ceiling
        b.quad(-hw, ceilY, backZ, hw, ceilY, backZ, hw, ceilY, frontZ, -hw, ceilY, frontZ, ceilCol)
        // Front wall (safely behind the cinema screen)
        b.quad(-hw, floorY, frontZ, -hw, ceilY, frontZ, hw, ceilY, frontZ, hw, floorY, frontZ, wallB)
        // Back wall
        b.quad(hw, floorY, backZ, hw, ceilY, backZ, -hw, ceilY, backZ, -hw, floorY, backZ, wallB)

        // Side walls with acoustic panels + cleanly offset sconce bands (+0.18m)
        val panels = 6
        val zStep = (backZ - frontZ) / panels
        for (i in 0 until panels) {
            val z0 = frontZ + i * zStep
            val z1 = z0 + zStep
            val col = if (i % 2 == 0) wallA else wallB
            b.quad(-hw, floorY, z1, -hw, ceilY, z1, -hw, ceilY, z0, -hw, floorY, z0, col)
            b.quad(hw, floorY, z0, hw, ceilY, z0, hw, ceilY, z1, hw, floorY, z1, col)
            val zm = (z0 + z1) * 0.5f
            b.quad(-hw + 0.18f, floorY + 2.0f, zm + 0.06f, -hw + 0.18f, floorY + 3.2f, zm + 0.06f, -hw + 0.18f, floorY + 3.2f, zm - 0.06f, -hw + 0.18f, floorY + 2.0f, zm - 0.06f, stripCol)
            b.quad(hw - 0.18f, floorY + 2.0f, zm - 0.06f, hw - 0.18f, floorY + 3.2f, zm - 0.06f, hw - 0.18f, floorY + 3.2f, zm + 0.06f, hw - 0.18f, floorY + 2.0f, zm + 0.06f, stripCol)
            b.quad(-hw + 0.35f, ceilY - 0.22f, zm + 0.08f, hw - 0.35f, ceilY - 0.22f, zm + 0.08f, hw - 0.35f, ceilY - 0.22f, zm - 0.08f, -hw + 0.35f, ceilY - 0.22f, zm - 0.08f, wallA)
        }

        // Optional theater velvet side curtains well in front of back wall (+0.40m)
        if (curtainCol != null) {
            b.quad(-hw + 0.12f, floorY + 0.36f, frontZ + 0.40f, -hw + 1.55f, floorY + 0.36f, frontZ + 0.40f, -hw + 1.55f, ceilY - 0.25f, frontZ + 0.40f, -hw + 0.12f, ceilY - 0.25f, frontZ + 0.40f, curtainCol)
            b.quad(hw - 1.55f, floorY + 0.36f, frontZ + 0.40f, hw - 0.12f, floorY + 0.36f, frontZ + 0.40f, hw - 0.12f, ceilY - 0.25f, frontZ + 0.40f, hw - 1.55f, ceilY - 0.25f, frontZ + 0.40f, curtainCol)
            b.quad(-hw + 0.12f, ceilY - 0.90f, frontZ + 0.44f, hw - 0.12f, ceilY - 0.90f, frontZ + 0.44f, hw - 0.12f, ceilY - 0.25f, frontZ + 0.44f, -hw + 0.12f, ceilY - 0.25f, frontZ + 0.44f, curtainCol)
        }

        // Stage ledge & seat rows strictly separated from floor and aisles (zero coplanar intersections)
        b.quad(-hw + 0.12f, floorY + 0.32f, frontZ + 1.25f, hw - 0.12f, floorY + 0.32f, frontZ + 1.25f, hw - 0.12f, floorY + 0.32f, frontZ + 0.15f, -hw + 0.12f, floorY + 0.32f, frontZ + 0.15f, seatCol)
        for (row in 0..2) {
            val zSeat = -2.4f - row * 1.15f
            val hSeat = floorY + 0.56f + (2 - row) * 0.05f
            b.quad(-hw + 0.75f, floorY + 0.05f, zSeat, -hw * 0.60f, floorY + 0.05f, zSeat, -hw * 0.60f, hSeat, zSeat, -hw + 0.75f, hSeat, zSeat, seatCol)
            b.quad(hw * 0.60f, floorY + 0.05f, zSeat, hw - 0.75f, floorY + 0.05f, zSeat, hw - 0.75f, hSeat, zSeat, hw * 0.60f, hSeat, zSeat, seatCol)
            b.quad(-hw * 0.36f, floorY + 0.05f, zSeat, hw * 0.36f, floorY + 0.05f, zSeat, hw * 0.36f, hSeat, zSeat, -hw * 0.36f, hSeat, zSeat, seatCol)
        }
    }

    private fun buildGradientDome(
        b: RoomBuilder,
        zenith: FloatArray,
        horizon: FloatArray,
        ground: FloatArray,
        floorAccent: FloatArray
    ) {
        val segs = 32
        val rings = 12
        val radius = 16f
        for (r in 0 until rings) {
            val t0 = r.toFloat() / rings
            val t1 = (r + 1).toFloat() / rings
            val lat0 = (t0 - 0.5f) * Math.PI.toFloat()
            val lat1 = (t1 - 0.5f) * Math.PI.toFloat()
            val c0 = blendSky(ground, horizon, zenith, t0)
            val c1 = blendSky(ground, horizon, zenith, t1)
            for (s in 0 until segs) {
                val lon0 = (s.toFloat() / segs) * (2f * Math.PI.toFloat())
                val lon1 = ((s + 1).toFloat() / segs) * (2f * Math.PI.toFloat())
                val x00 = sin(lon0) * cos(lat0) * radius; val y00 = sin(lat0) * radius; val z00 = -cos(lon0) * cos(lat0) * radius
                val x10 = sin(lon1) * cos(lat0) * radius; val y10 = sin(lat0) * radius; val z10 = -cos(lon1) * cos(lat0) * radius
                val x11 = sin(lon1) * cos(lat1) * radius; val y11 = sin(lat1) * radius; val z11 = -cos(lon1) * cos(lat1) * radius
                val x01 = sin(lon0) * cos(lat1) * radius; val y01 = sin(lat1) * radius; val z01 = -cos(lon0) * cos(lat1) * radius
                b.quadColors(x00, y00, z00, c0, x10, y10, z10, c0, x11, y11, z11, c1, x01, y01, z01, c1)
            }
        }
        // Floating radial floor platform ring for grounded VR orientation
        val y = -2.2f
        for (s in 0 until 24) {
            val a0 = (s.toFloat() / 24) * (2f * Math.PI.toFloat())
            val a1 = ((s + 1).toFloat() / 24) * (2f * Math.PI.toFloat())
            val rIn = 4.6f
            val rOut = 4.78f
            b.quad(
                sin(a0) * rIn, y, -cos(a0) * rIn,
                sin(a1) * rIn, y, -cos(a1) * rIn,
                sin(a1) * rOut, y, -cos(a1) * rOut,
                sin(a0) * rOut, y, -cos(a0) * rOut,
                floorAccent
            )
        }
    }

    private fun blendSky(ground: FloatArray, horizon: FloatArray, zenith: FloatArray, t: Float): FloatArray {
        val out = FloatArray(4)
        if (t < 0.5f) {
            val k = (t * 2f).coerceIn(0f, 1f)
            for (i in 0..3) out[i] = ground[i] * (1f - k) + horizon[i] * k
        } else {
            val k = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
            for (i in 0..3) out[i] = horizon[i] * (1f - k) + zenith[i] * k
        }
        return out
    }

    private class RoomBuilder {
        private val posList = ArrayList<Float>(1024)
        private val colList = ArrayList<Float>(1360)
        private val idxList = ArrayList<Short>(1536)

        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            c: FloatArray
        ) = quadColors(x0, y0, z0, c, x1, y1, z1, c, x2, y2, z2, c, x3, y3, z3, c)

        fun quadColors(
            x0: Float, y0: Float, z0: Float, c0: FloatArray,
            x1: Float, y1: Float, z1: Float, c1: FloatArray,
            x2: Float, y2: Float, z2: Float, c2: FloatArray,
            x3: Float, y3: Float, z3: Float, c3: FloatArray
        ) {
            val base = posList.size / 3
            if (base + 4 > 65000) return
            posList.addAll(listOf(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3))
            colList.addAll(c0.toList())
            colList.addAll(c1.toList())
            colList.addAll(c2.toList())
            colList.addAll(c3.toList())
            idxList.add(base.toShort()); idxList.add((base + 1).toShort()); idxList.add((base + 2).toShort())
            idxList.add(base.toShort()); idxList.add((base + 2).toShort()); idxList.add((base + 3).toShort())
        }

        fun build(): GlMesh = GlMesh(
            positions = floatBuffer(posList.toFloatArray()),
            uvs = null,
            colors = floatBuffer(colList.toFloatArray()),
            indices = shortBuffer(idxList.toShortArray()),
            indexCount = idxList.size
        )
    }
}
