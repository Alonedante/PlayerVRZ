package io.playervrz.app.vr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import io.playervrz.app.data.formatDurationMs

/**
 * Interactive 3D Curved Floating VR Control Deck drawn directly onto an OpenGL texture.
 * Because it renders INSIDE the same 3D scene and Cardboard lens distortion shader as the video,
 * both eyes fuse it perfectly with zero double vision or mismatched depth.
 */
object VrFloatingHud {

    const val TEX_W = 1024
    const val TEX_H = 340

    enum class Action(val tooltip: String) {
        SEEK_BACK_30("Voltar -30s"),
        SEEK_BACK_10("Voltar -10s"),
        PLAY_PAUSE("Play / Pause"),
        SEEK_FWD_10("Avançar +10s"),
        SEEK_FWD_30("Avançar +30s"),
        SPEED("Velocidade"),
        MUTE("Áudio / Mudo"),
        BG_COLOR("Cor / Efeito de fundo"),
        ROOM("Sala / OLED"),
        SCREEN_MODE("Formato da tela"),
        STEREO_MODE("Modo 2D / 3D"),
        INVERT_PITCH("Câmera vertical: Normal / Invertida"),
        RECENTER("Centralizar visão"),
        PIN_MENU("Fixar / Auto-ocultar"),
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
        val screenLabel: String = "Plana",
        val stereoLabel: String = "2D",
        val invertVerticalLook: Boolean = false,
        val menuPinned: Boolean = false,
        val hoveredKey: String = "",
        val hoveredTooltip: String = "",
        val buffering: Boolean = false,
        val errorMessage: String? = null
    )

    private data class ButtonRect(
        val action: Action,
        val rect: RectF,
        val isPrimary: Boolean = false
    )

    private val seekRect = RectF(112f, 88f, TEX_W - 112f, 128f)
    private val row1Buttons: List<ButtonRect>
    private val row2Buttons: List<ButtonRect>

    init {
        val r1 = ArrayList<ButtonRect>(6)
        val r1Y0 = 148f
        val r1Y1 = 224f
        val r1Widths = floatArrayOf(110f, 110f, 146f, 110f, 110f, 120f)
        val r1Actions = listOf(
            Action.SEEK_BACK_30,
            Action.SEEK_BACK_10,
            Action.PLAY_PAUSE,
            Action.SEEK_FWD_10,
            Action.SEEK_FWD_30,
            Action.SPEED
        )
        val r1Gap = 16f
        val r1Total = r1Widths.sum() + r1Gap * (r1Widths.size - 1)
        var x = (TEX_W - r1Total) * 0.5f
        for (i in r1Actions.indices) {
            r1.add(
                ButtonRect(
                    action = r1Actions[i],
                    rect = RectF(x, r1Y0, x + r1Widths[i], r1Y1),
                    isPrimary = r1Actions[i] == Action.PLAY_PAUSE
                )
            )
            x += r1Widths[i] + r1Gap
        }
        row1Buttons = r1

        val r2 = ArrayList<ButtonRect>(9)
        val r2Y0 = 244f
        val r2Y1 = 308f
        val r2Actions = listOf(
            Action.MUTE,
            Action.BG_COLOR,
            Action.ROOM,
            Action.SCREEN_MODE,
            Action.STEREO_MODE,
            Action.INVERT_PITCH,
            Action.RECENTER,
            Action.PIN_MENU,
            Action.EXIT
        )
        val r2Widths = floatArrayOf(84f, 108f, 94f, 88f, 72f, 94f, 94f, 94f, 76f)
        val r2Gap = 9f
        val r2Total = r2Widths.sum() + r2Gap * (r2Widths.size - 1)
        var x2 = (TEX_W - r2Total) * 0.5f
        for (i in r2Actions.indices) {
            r2.add(ButtonRect(action = r2Actions[i], rect = RectF(x2, r2Y0, x2 + r2Widths[i], r2Y1)))
            x2 += r2Widths[i] + r2Gap
        }
        row2Buttons = r2
    }

    fun hitTest(u: Float, v: Float): HitResult? {
        if (u !in 0f..1f || v !in 0f..1f) return null
        val px = u * TEX_W
        val py = v * TEX_H

        // Seek bar (slightly generous vertical padding for effortless gaze scrubbing)
        if (px in (seekRect.left - 8f)..(seekRect.right + 8f) && py in (seekRect.top - 10f)..(seekRect.bottom + 10f)) {
            val frac = ((px - seekRect.left) / seekRect.width()).coerceIn(0f, 1f)
            return HitResult(seekFraction = frac, tooltip = "Ir para ${(frac * 100).toInt()}%", key = "SEEK")
        }
        for (b in row1Buttons) {
            if (b.rect.contains(px, py)) {
                return HitResult(action = b.action, tooltip = b.action.tooltip, key = b.action.name)
            }
        }
        for (b in row2Buttons) {
            if (b.rect.contains(px, py)) {
                return HitResult(action = b.action, tooltip = b.action.tooltip, key = b.action.name)
            }
        }
        return null
    }

    fun draw(bitmap: Bitmap, state: State) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Top floating tooltip pill when gaze hovers a button (mirrors reference blue tooltip)
        if (state.hoveredTooltip.isNotBlank() || state.buffering || state.errorMessage != null) {
            val pillText = when {
                state.errorMessage != null -> state.errorMessage.take(64)
                state.buffering -> "Carregando vídeo..."
                else -> state.hoveredTooltip
            }
            textPaint.textSize = 22f
            val tw = textPaint.measureText(pillText)
            val pw = (tw + 44f).coerceIn(180f, TEX_W - 80f)
            val pillRect = RectF((TEX_W - pw) * 0.5f, 8f, (TEX_W + pw) * 0.5f, 52f)
            bgPaint.color = when {
                state.errorMessage != null -> Color.argb(235, 130, 32, 38)
                state.buffering -> Color.argb(225, 22, 28, 42)
                else -> Color.argb(235, 37, 99, 235)
            }
            bgPaint.shader = null
            canvas.drawRoundRect(pillRect, 22f, 22f, bgPaint)
            textPaint.color = Color.WHITE
            canvas.drawText(pillText, TEX_W * 0.5f, pillRect.centerY() + 8f, textPaint)
        }

        // Main dark translucent rounded deck container
        val deckRect = RectF(28f, 64f, TEX_W - 28f, TEX_H - 12f)
        bgPaint.shader = LinearGradient(
            0f, deckRect.top, 0f, deckRect.bottom,
            Color.argb(232, 16, 20, 30),
            Color.argb(242, 8, 10, 16),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(deckRect, 34f, 34f, bgPaint)
        bgPaint.shader = null
        strokePaint.color = Color.argb(90, 148, 163, 184)
        canvas.drawRoundRect(deckRect, 34f, 34f, strokePaint)

        // Timestamps & Seek bar
        val dur = state.durationMs.coerceAtLeast(1L)
        val frac = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        textPaint.textSize = 19f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = Color.argb(230, 226, 232, 240)
        canvas.drawText(formatDurationMs(state.positionMs), 70f, seekRect.centerY() + 7f, textPaint)
        textPaint.color = Color.argb(180, 148, 163, 184)
        canvas.drawText(formatDurationMs(dur), TEX_W - 70f, seekRect.centerY() + 7f, textPaint)

        val trackY = seekRect.centerY()
        val trackRect = RectF(seekRect.left, trackY - 5f, seekRect.right, trackY + 5f)
        bgPaint.color = Color.argb(140, 71, 85, 105)
        canvas.drawRoundRect(trackRect, 5f, 5f, bgPaint)

        val fillX = seekRect.left + seekRect.width() * frac
        val fillRect = RectF(seekRect.left, trackY - 5f, fillX, trackY + 5f)
        bgPaint.color = if (state.hoveredKey == "SEEK") Color.rgb(96, 165, 250) else Color.rgb(59, 130, 246)
        canvas.drawRoundRect(fillRect, 5f, 5f, bgPaint)

        // Thumb dot
        bgPaint.color = Color.WHITE
        canvas.drawCircle(fillX, trackY, if (state.hoveredKey == "SEEK") 12f else 9f, bgPaint)

        // Draw Row 1 playback buttons
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        for (b in row1Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val label = when (b.action) {
                Action.SEEK_BACK_30 -> "-30s"
                Action.SEEK_BACK_10 -> "-10s"
                Action.PLAY_PAUSE -> if (state.isPlaying) "II" else "▶"
                Action.SEEK_FWD_10 -> "+10s"
                Action.SEEK_FWD_30 -> "+30s"
                Action.SPEED -> "${trimSpeed(state.speed)}x"
                else -> ""
            }
            bgPaint.color = when {
                b.isPrimary && hovered -> Color.rgb(96, 165, 250)
                b.isPrimary -> Color.rgb(37, 99, 235)
                hovered -> Color.argb(230, 51, 95, 175)
                else -> Color.argb(200, 30, 36, 50)
            }
            canvas.drawRoundRect(b.rect, if (b.isPrimary) 36f else 20f, if (b.isPrimary) 36f else 20f, bgPaint)
            strokePaint.color = if (hovered) Color.rgb(147, 197, 253) else Color.argb(75, 148, 163, 184)
            strokePaint.strokeWidth = if (hovered) 3f else 1.5f
            canvas.drawRoundRect(b.rect, if (b.isPrimary) 36f else 20f, if (b.isPrimary) 36f else 20f, strokePaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = if (b.isPrimary) 30f else 22f
            canvas.drawText(label, b.rect.centerX(), b.rect.centerY() + (if (b.isPrimary) 11f else 8f), textPaint)
        }

        // Draw Row 2 controls & color/room selectors
        for (b in row2Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val label = when (b.action) {
                Action.MUTE -> if (state.isMuted) "Mudo" else "Som"
                Action.BG_COLOR -> shortBgLabel(state.bgLabel)
                Action.ROOM -> state.roomLabel.take(8)
                Action.SCREEN_MODE -> state.screenLabel
                Action.STEREO_MODE -> state.stereoLabel
                Action.INVERT_PITCH -> if (state.invertVerticalLook) "Inv↕" else "Câm↕"
                Action.RECENTER -> "Centro"
                Action.PIN_MENU -> if (state.menuPinned) "Fixado" else "Auto"
                Action.EXIT -> "Sair"
                else -> ""
            }
            bgPaint.color = when {
                b.action == Action.EXIT && hovered -> Color.rgb(220, 38, 38)
                b.action == Action.EXIT -> Color.argb(175, 127, 29, 29)
                b.action == Action.PIN_MENU && state.menuPinned -> Color.argb(215, 37, 99, 235)
                b.action == Action.INVERT_PITCH && state.invertVerticalLook -> Color.argb(215, 37, 99, 235)
                hovered -> Color.argb(225, 51, 95, 175)
                else -> Color.argb(185, 24, 30, 42)
            }
            canvas.drawRoundRect(b.rect, 18f, 18f, bgPaint)
            strokePaint.color = if (hovered) Color.rgb(147, 197, 253) else Color.argb(60, 148, 163, 184)
            strokePaint.strokeWidth = if (hovered) 3f else 1.4f
            canvas.drawRoundRect(b.rect, 18f, 18f, strokePaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = 18f
            canvas.drawText(label, b.rect.centerX(), b.rect.centerY() + 6f, textPaint)
        }
    }

    private fun trimSpeed(s: Float): String =
        if (s == s.toInt().toFloat()) "${s.toInt()}" else "%.2f".format(s).trimEnd('0').trimEnd('.')

    private fun shortBgLabel(label: String): String = when {
        label.contains("OLED") -> "OLED"
        label.contains("Cinza Escuro") -> "Cinza+"
        label.contains("Cinza Claro") -> "Cinza"
        label.contains("Branco Suave") -> "Branco"
        label.contains("Azul") -> "Azul"
        label.contains("Vinho") -> "Vinho"
        label.contains("Aurora") -> "Aurora"
        label.contains("Âmbar") -> "Âmbar"
        label.contains("Brilho") -> "Halo"
        else -> label.take(7)
    }
}
