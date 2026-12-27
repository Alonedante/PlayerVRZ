package io.playervrz.app.vr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs

/**
 * Fixed upper-view 3D VR "Centralizar" button rendered INSIDE the stereo OpenGL pass.
 * Because its horizontal yaw follows the user smoothly while its vertical pitch stays fixed above
 * the screen, the user can ALWAYS find it (even when looking backwards/sideways), tilt up to aim
 * the central gaze reticle at it, and automatically recenter both yaw and pitch hands-free.
 */
object VrTopRecenterButton {

    const val TEX_W = 512
    const val TEX_H = 128
    const val ASPECT = TEX_W.toFloat() / TEX_H.toFloat()

    const val DISTANCE_M = 4.2f
    const val WIDTH_M = 2.05f
    const val CURVE_DEG = 14f
    const val CENTER_Y = 2.05f // ~26.0 deg above eye level (cleanly above webpage, inside lens FOV)

    // Generous vertical gaze hit zone around +26.0 deg so aiming is effortless without removing goggles
    private const val HIT_PITCH_MIN_DEG = 21.0f
    private const val HIT_PITCH_MAX_DEG = 31.0f

    const val FUSE_MS = 850f
    const val COOLDOWN_MS = 1200L

    fun isPitchHit(lookPitchDeg: Float): Boolean =
        lookPitchDeg in HIT_PITCH_MIN_DEG..HIT_PITCH_MAX_DEG

    fun draw(
        bitmap: Bitmap,
        hovered: Boolean,
        progress: Float,
        lookYawDeg: Float,
        justCentered: Boolean
    ) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
            textSize = 36f
        }

        val pill = RectF(18f, 18f, TEX_W - 18f, TEX_H - 18f)
        val corner = pill.height() * 0.5f

        // Pill background
        bgPaint.shader = LinearGradient(
            0f, pill.top, 0f, pill.bottom,
            when {
                justCentered -> Color.argb(245, 22, 163, 74)
                hovered -> Color.argb(242, 37, 99, 235)
                else -> Color.argb(205, 16, 22, 34)
            },
            when {
                justCentered -> Color.argb(245, 21, 128, 61)
                hovered -> Color.argb(242, 29, 78, 216)
                else -> Color.argb(215, 10, 14, 22)
            },
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(pill, corner, corner, bgPaint)
        bgPaint.shader = null

        // Live gaze fuse progress fill bar inside the pill
        val clamped = progress.coerceIn(0f, 1f)
        if (hovered && clamped > 0.02f && !justCentered) {
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(pill, corner, corner, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            bgPaint.color = Color.argb(120, 147, 197, 253)
            canvas.drawRect(pill.left, pill.top, pill.left + pill.width() * clamped, pill.bottom, bgPaint)
            canvas.restore()
        }

        // Crisp border
        strokePaint.strokeWidth = if (hovered || justCentered) 4f else 2.5f
        strokePaint.color = when {
            justCentered -> Color.rgb(134, 239, 172)
            hovered -> Color.rgb(191, 219, 254)
            else -> Color.argb(145, 148, 163, 184)
        }
        canvas.drawRoundRect(pill, corner, corner, strokePaint)

        // Draw crisp target crosshair icon on the left side of the label
        val iconCx = 104f
        val iconCy = pill.centerY()
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3.6f
        canvas.drawCircle(iconCx, iconCy, 19f, strokePaint)
        bgPaint.color = Color.WHITE
        canvas.drawCircle(iconCx, iconCy, 6f, bgPaint)
        canvas.drawLine(iconCx - 27f, iconCy, iconCx - 16f, iconCy, strokePaint)
        canvas.drawLine(iconCx + 16f, iconCy, iconCx + 27f, iconCy, strokePaint)
        canvas.drawLine(iconCx, iconCy - 27f, iconCx, iconCy - 16f, strokePaint)
        canvas.drawLine(iconCx, iconCy + 16f, iconCx, iconCy + 27f, strokePaint)

        // Subtle direction hint chevron if the user is looking far sideways/backwards from the screen
        val label = when {
            justCentered -> "Centralizado!"
            abs(lookYawDeg) > 42f && lookYawDeg > 0f -> "◄ Centralizar"
            abs(lookYawDeg) > 42f && lookYawDeg < 0f -> "Centralizar ►"
            else -> "Centralizar"
        }
        canvas.drawText(label, pill.centerX() + 26f, pill.centerY() + 12f, textPaint)
    }
}
