package io.playervrz.app.vr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import io.playervrz.app.data.formatDurationMs

/**
 * Compact pure-black 3D curved floating VR icon pill rendered INSIDE the OpenGL stereo scene.
 * Designed for crisp zero-clutter ergonomics inside rounded VR lenses:
 *   Row 1: [✕]  [━━━━━━━ seekbar ━━━━━━━]  0:00
 *   Row 2: [🔊]  [↺10]  [❚❚/▶]  [↻10]  [1x]
 *   Row 3: [🔒]  [⌖]  [180°]  [SBS]  [◐]  [↕]
 */
object VrFloatingHud {

    const val TEX_W = 860
    const val TEX_H = 264

    enum class Action(val tooltip: String) {
        SEEK_BACK_30("Voltar -30s"),
        SEEK_BACK_10("Voltar -10s"),
        PLAY_PAUSE("Play / Pause"),
        SEEK_FWD_10("Avançar +10s"),
        SEEK_FWD_30("Avançar +30s"),
        SPEED("Velocidade"),
        MUTE("Áudio / Mudo"),
        BG_COLOR("Cor de fundo"),
        ROOM("Sala / OLED"),
        SCREEN_MODE("Formato da tela"),
        STEREO_MODE("Modo 2D / 3D"),
        INVERT_PITCH("Câmera vertical"),
        RECENTER("Centralizar visão"),
        PIN_MENU("Fixar / Auto-ocultar"),
        OPEN_WEB_VR("Abrir no Player Web VR"),
        EXIT("Sair do VR")
    }

    data class HitResult(
        val action: Action? = null,
        val seekFraction: Float? = null,
        val tooltip: String = "",
        val key: String = ""
    )

    data class State(
        val title: String = "",
        val positionMs: Long = 0L,
        val durationMs: Long = 1L,
        val isPlaying: Boolean = false,
        val isMuted: Boolean = false,
        val speed: Float = 1.0f,
        val bgLabel: String = "Preto OLED",
        val roomLabel: String = "OLED",
        val screenLabel: String = "180°",
        val stereoLabel: String = "SBS",
        val invertVerticalLook: Boolean = false,
        val menuPinned: Boolean = false,
        val hoveredKey: String = "",
        val hoveredTooltip: String = "",
        val buffering: Boolean = false,
        val errorMessage: String? = null
    )

    private data class ButtonRect(
        val action: Action,
        val rect: RectF
    )

    private val deckRect = RectF(18f, 44f, TEX_W - 18f, TEX_H - 12f)
    private val exitBtn = ButtonRect(Action.EXIT, RectF(40f, 60f, 102f, 114f))
    private val seekRect = RectF(122f, 64f, TEX_W - 138f, 110f)
    private val row2Buttons: List<ButtonRect>
    private val row3Buttons: List<ButtonRect>

    init {
        val r2 = ArrayList<ButtonRect>(5)
        val r2Actions = listOf(
            Action.MUTE,
            Action.SEEK_BACK_10,
            Action.PLAY_PAUSE,
            Action.SEEK_FWD_10,
            Action.SPEED
        )
        val r2Widths = floatArrayOf(110f, 118f, 134f, 118f, 110f)
        val r2Gap = 24f
        val r2Total = r2Widths.sum() + r2Gap * (r2Widths.size - 1)
        var x2 = (TEX_W - r2Total) * 0.5f
        for (i in r2Actions.indices) {
            r2.add(ButtonRect(r2Actions[i], RectF(x2, 120f, x2 + r2Widths[i], 180f)))
            x2 += r2Widths[i] + r2Gap
        }
        row2Buttons = r2

        val r3 = ArrayList<ButtonRect>(6)
        val r3Actions = listOf(
            Action.PIN_MENU,
            Action.RECENTER,
            Action.SCREEN_MODE,
            Action.STEREO_MODE,
            Action.BG_COLOR,
            Action.INVERT_PITCH
        )
        val r3W = 104f
        val r3Gap = 18f
        val r3Total = r3W * r3Actions.size + r3Gap * (r3Actions.size - 1)
        var x3 = (TEX_W - r3Total) * 0.5f
        for (a in r3Actions) {
            r3.add(ButtonRect(a, RectF(x3, 188f, x3 + r3W, 240f)))
            x3 += r3W + r3Gap
        }
        row3Buttons = r3
    }

    private val errorPillHitRect = RectF(110f, 0f, TEX_W - 110f, 40f)

    fun hitTest(u: Float, v: Float, errorPillActive: Boolean = false): HitResult? {
        if (u !in 0f..1f || v !in 0f..1f) return null
        val px = u * TEX_W
        val py = v * TEX_H

        if (errorPillActive && errorPillHitRect.contains(px, py)) {
            return HitResult(
                action = Action.OPEN_WEB_VR,
                tooltip = Action.OPEN_WEB_VR.tooltip,
                key = Action.OPEN_WEB_VR.name
            )
        }

        if (exitBtn.rect.contains(px, py)) {
            return HitResult(action = exitBtn.action, tooltip = exitBtn.action.tooltip, key = exitBtn.action.name)
        }
        if (px in (seekRect.left - 8f)..(seekRect.right + 8f) && py in (seekRect.top - 10f)..(seekRect.bottom + 10f)) {
            val frac = ((px - seekRect.left) / seekRect.width()).coerceIn(0f, 1f)
            return HitResult(seekFraction = frac, tooltip = "${(frac * 100).toInt()}%", key = "SEEK")
        }
        for (b in row2Buttons) {
            if (b.rect.contains(px, py)) {
                return HitResult(action = b.action, tooltip = b.action.tooltip, key = b.action.name)
            }
        }
        for (b in row3Buttons) {
            if (b.rect.contains(px, py)) {
                return HitResult(action = b.action, tooltip = b.action.tooltip, key = b.action.name)
            }
        }
        return null
    }

    fun draw(bitmap: Bitmap, state: State) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
        }

        // Subtle floating status pill above deck ONLY when hovering a control, buffering, or showing an error
        if (state.hoveredTooltip.isNotBlank() || state.buffering || state.errorMessage != null) {
            val pillText = when {
                state.errorMessage != null -> state.errorMessage.take(54)
                state.buffering -> "Carregando..."
                else -> state.hoveredTooltip
            }
            text.textSize = 18f
            val tw = text.measureText(pillText)
            val pw = (tw + 38f).coerceIn(130f, TEX_W - 60f)
            val pill = RectF((TEX_W - pw) * 0.5f, 4f, (TEX_W + pw) * 0.5f, 36f)
            val isErr = state.errorMessage != null
            val errHovered = isErr && state.hoveredKey == Action.OPEN_WEB_VR.name
            fill.color = when {
                errHovered -> Color.argb(248, 37, 99, 235)
                isErr -> Color.argb(238, 153, 27, 27)
                state.buffering -> Color.argb(230, 12, 14, 20)
                else -> Color.argb(236, 18, 22, 32)
            }
            canvas.drawRoundRect(pill, 16f, 16f, fill)
            stroke.color = if (errHovered) Color.argb(220, 191, 219, 254) else Color.argb(95, 148, 163, 184)
            stroke.strokeWidth = if (errHovered) 2.4f else 1.6f
            canvas.drawRoundRect(pill, 16f, 16f, stroke)
            text.color = Color.WHITE
            canvas.drawText(pillText, TEX_W * 0.5f, pill.centerY() + 6f, text)
        }

        // Sleek pure-black rounded OLED deck (matches reference compact black menu)
        fill.color = Color.argb(244, 6, 7, 10)
        canvas.drawRoundRect(deckRect, 36f, 36f, fill)
        stroke.color = Color.argb(100, 148, 163, 184)
        stroke.strokeWidth = 2f
        canvas.drawRoundRect(deckRect, 36f, 36f, stroke)

        // Row 1 Left: [✕] exit button
        val exitHovered = state.hoveredKey == Action.EXIT.name
        if (exitHovered) {
            fill.color = Color.argb(220, 220, 38, 38)
            canvas.drawRoundRect(exitBtn.rect, 22f, 22f, fill)
        }
        drawCloseIcon(canvas, exitBtn.rect.centerX(), exitBtn.rect.centerY(), 11f, stroke, Color.WHITE)

        // Row 1 Center: slim OLED seekbar
        val dur = state.durationMs.coerceAtLeast(1L)
        val frac = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        val trackY = seekRect.centerY()
        val trackHalf = 3.5f
        fill.color = Color.argb(120, 148, 163, 184)
        canvas.drawRoundRect(RectF(seekRect.left, trackY - trackHalf, seekRect.right, trackY + trackHalf), trackHalf, trackHalf, fill)
        val fillX = seekRect.left + seekRect.width() * frac
        fill.color = if (state.hoveredKey == "SEEK") Color.rgb(96, 165, 250) else Color.WHITE
        canvas.drawRoundRect(RectF(seekRect.left, trackY - trackHalf, fillX, trackY + trackHalf), trackHalf, trackHalf, fill)
        fill.color = Color.WHITE
        canvas.drawCircle(fillX, trackY, if (state.hoveredKey == "SEEK") 10f else 7.5f, fill)

        // Row 1 Right: compact white timestamp
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        text.textSize = 20f
        text.color = Color.argb(235, 241, 245, 249)
        canvas.drawText(formatDurationMs(state.positionMs), TEX_W - 78f, trackY + 7f, text)

        // Subtle hairline divider between Row 1 and Row 2
        fill.color = Color.argb(38, 255, 255, 255)
        canvas.drawRect(54f, 114f, TEX_W - 54f, 115.5f, fill)

        // Row 2: [🔊/🔇]  [↺10]  [❚❚ / ▶]  [↻10]  [1x]
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        for (b in row2Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val cx = b.rect.centerX()
            val cy = b.rect.centerY()
            val isPlay = b.action == Action.PLAY_PAUSE
            if (hovered) {
                fill.color = Color.argb(56, 255, 255, 255)
                canvas.drawRoundRect(b.rect, 26f, 26f, fill)
                stroke.color = Color.argb(180, 147, 197, 253)
                stroke.strokeWidth = 2.2f
                canvas.drawRoundRect(b.rect, 26f, 26f, stroke)
            } else if (isPlay) {
                fill.color = Color.argb(38, 255, 255, 255)
                canvas.drawRoundRect(b.rect, 28f, 28f, fill)
            }
            when (b.action) {
                Action.MUTE -> drawSpeakerIcon(canvas, cx, cy, state.isMuted, fill, stroke)
                Action.SEEK_BACK_10 -> drawSeekArcIcon(canvas, cx, cy, forward = false, stroke, text)
                Action.PLAY_PAUSE -> drawPlayPauseIcon(canvas, cx, cy, state.isPlaying, fill)
                Action.SEEK_FWD_10 -> drawSeekArcIcon(canvas, cx, cy, forward = true, stroke, text)
                Action.SPEED -> {
                    text.textSize = 23f
                    text.color = Color.WHITE
                    canvas.drawText("${trimSpeed(state.speed)}x", cx, cy + 8f, text)
                }
                else -> Unit
            }
        }

        // Row 3: [🔒/🔓]  [⌖]  [180°]  [SBS]  [◐]  [↕]
        for (b in row3Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val active = (b.action == Action.PIN_MENU && state.menuPinned) ||
                (b.action == Action.INVERT_PITCH && state.invertVerticalLook)
            val cx = b.rect.centerX()
            val cy = b.rect.centerY()
            if (hovered || active) {
                fill.color = if (active) Color.argb(190, 37, 99, 235) else Color.argb(52, 255, 255, 255)
                canvas.drawRoundRect(b.rect, 20f, 20f, fill)
                stroke.color = if (hovered) Color.argb(180, 147, 197, 253) else Color.argb(110, 96, 165, 250)
                stroke.strokeWidth = 2f
                canvas.drawRoundRect(b.rect, 20f, 20f, stroke)
            }
            val iconColor = if (hovered || active) Color.WHITE else Color.argb(220, 226, 232, 240)
            when (b.action) {
                Action.PIN_MENU -> drawLockIcon(canvas, cx, cy, state.menuPinned, fill, stroke, iconColor)
                Action.RECENTER -> drawRecenterIcon(canvas, cx, cy, fill, stroke, iconColor)
                Action.SCREEN_MODE -> {
                    text.textSize = 20f
                    text.color = iconColor
                    canvas.drawText(shortScreenLabel(state.screenLabel), cx, cy + 7f, text)
                }
                Action.STEREO_MODE -> {
                    text.textSize = 20f
                    text.color = iconColor
                    canvas.drawText(state.stereoLabel.take(4), cx, cy + 7f, text)
                }
                Action.BG_COLOR -> drawContrastIcon(canvas, cx, cy, fill, stroke, iconColor)
                Action.INVERT_PITCH -> drawVerticalArrowsIcon(canvas, cx, cy, stroke, iconColor)
                else -> Unit
            }
        }
    }

    private fun drawCloseIcon(c: Canvas, cx: Float, cy: Float, r: Float, stroke: Paint, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 3.4f
        c.drawLine(cx - r, cy - r, cx + r, cy + r, stroke)
        c.drawLine(cx + r, cy - r, cx - r, cy + r, stroke)
    }

    private fun drawPlayPauseIcon(c: Canvas, cx: Float, cy: Float, isPlaying: Boolean, fill: Paint) {
        fill.color = Color.WHITE
        if (isPlaying) {
            c.drawRoundRect(RectF(cx - 14f, cy - 17f, cx - 4f, cy + 17f), 3f, 3f, fill)
            c.drawRoundRect(RectF(cx + 4f, cy - 17f, cx + 14f, cy + 17f), 3f, 3f, fill)
        } else {
            val p = Path().apply {
                moveTo(cx - 11f, cy - 18f)
                lineTo(cx + 17f, cy)
                lineTo(cx - 11f, cy + 18f)
                close()
            }
            c.drawPath(p, fill)
        }
    }

    private fun drawSpeakerIcon(c: Canvas, cx: Float, cy: Float, muted: Boolean, fill: Paint, stroke: Paint) {
        fill.color = if (muted) Color.argb(175, 248, 113, 113) else Color.WHITE
        val cone = Path().apply {
            moveTo(cx - 16f, cy - 6f)
            lineTo(cx - 8f, cy - 6f)
            lineTo(cx + 2f, cy - 15f)
            lineTo(cx + 2f, cy + 15f)
            lineTo(cx - 8f, cy + 6f)
            lineTo(cx - 16f, cy + 6f)
            close()
        }
        c.drawPath(cone, fill)
        stroke.strokeWidth = 3f
        if (muted) {
            stroke.color = Color.rgb(248, 113, 113)
            c.drawLine(cx + 8f, cy - 8f, cx + 20f, cy + 8f, stroke)
            c.drawLine(cx + 20f, cy - 8f, cx + 8f, cy + 8f, stroke)
        } else {
            stroke.color = Color.WHITE
            c.drawArc(RectF(cx - 2f, cy - 10f, cx + 12f, cy + 10f), -55f, 110f, false, stroke)
            c.drawArc(RectF(cx - 4f, cy - 16f, cx + 19f, cy + 16f), -55f, 110f, false, stroke)
        }
    }

    private fun drawSeekArcIcon(c: Canvas, cx: Float, cy: Float, forward: Boolean, stroke: Paint, text: Paint) {
        stroke.color = Color.WHITE
        stroke.strokeWidth = 3f
        val r = 19f
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        if (forward) {
            c.drawArc(oval, -60f, 300f, false, stroke)
            // Arrow head near top-right
            c.drawLine(cx + 9f, cy - 18f, cx + 18f, cy - 14f, stroke)
            c.drawLine(cx + 9f, cy - 18f, cx + 10f, cy - 8f, stroke)
        } else {
            c.drawArc(oval, -120f, -300f, false, stroke)
            // Arrow head near top-left
            c.drawLine(cx - 9f, cy - 18f, cx - 18f, cy - 14f, stroke)
            c.drawLine(cx - 9f, cy - 18f, cx - 10f, cy - 8f, stroke)
        }
        text.textSize = 15f
        text.color = Color.WHITE
        c.drawText("10", cx, cy + 5.5f, text)
    }

    private fun drawLockIcon(c: Canvas, cx: Float, cy: Float, locked: Boolean, fill: Paint, stroke: Paint, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 2.8f
        val shackleY = if (locked) cy - 14f else cy - 18f
        c.drawArc(RectF(cx - 8f, shackleY, cx + 8f, shackleY + 18f), 180f, if (locked) 180f else 135f, false, stroke)
        fill.color = color
        c.drawRoundRect(RectF(cx - 11f, cy - 3f, cx + 11f, cy + 14f), 4f, 4f, fill)
    }

    private fun drawRecenterIcon(c: Canvas, cx: Float, cy: Float, fill: Paint, stroke: Paint, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 2.8f
        c.drawCircle(cx, cy, 12f, stroke)
        fill.color = color
        c.drawCircle(cx, cy, 3.6f, fill)
        c.drawLine(cx - 17f, cy, cx - 9f, cy, stroke)
        c.drawLine(cx + 9f, cy, cx + 17f, cy, stroke)
        c.drawLine(cx, cy - 17f, cx, cy - 9f, stroke)
        c.drawLine(cx, cy + 9f, cx, cy + 17f, stroke)
    }

    private fun drawContrastIcon(c: Canvas, cx: Float, cy: Float, fill: Paint, stroke: Paint, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 2.8f
        c.drawCircle(cx, cy, 12.5f, stroke)
        fill.color = color
        c.drawArc(RectF(cx - 12f, cy - 12f, cx + 12f, cy + 12f), 90f, 180f, true, fill)
    }

    private fun drawVerticalArrowsIcon(c: Canvas, cx: Float, cy: Float, stroke: Paint, color: Int) {
        stroke.color = color
        stroke.strokeWidth = 2.8f
        c.drawLine(cx - 6f, cy - 12f, cx - 6f, cy + 12f, stroke)
        c.drawLine(cx - 11f, cy - 6f, cx - 6f, cy - 12f, stroke)
        c.drawLine(cx - 1f, cy - 6f, cx - 6f, cy - 12f, stroke)
        c.drawLine(cx + 6f, cy - 12f, cx + 6f, cy + 12f, stroke)
        c.drawLine(cx + 1f, cy + 6f, cx + 6f, cy + 12f, stroke)
        c.drawLine(cx + 11f, cy + 6f, cx + 6f, cy + 12f, stroke)
    }

    private fun shortScreenLabel(raw: String): String = when {
        raw.contains("180") -> "180°"
        raw.contains("220") -> "220°"
        raw.contains("270") -> "270°"
        raw.contains("360") -> "360°"
        raw.contains("EAC", ignoreCase = true) -> "EAC"
        else -> "2D"
    }

    private fun trimSpeed(s: Float): String =
        if (s == s.toInt().toFloat()) "${s.toInt()}" else "%.2f".format(s).trimEnd('0').trimEnd('.')
}
