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

/**
 * 3D Curved Floating VR Browser Dock & In-VR Dialog Cards rendered onto the shared 1024x460
 * OpenGL HUD texture (identical dimensions to VrFloatingKeyboard so texSubImage2D never reallocates).
 * Zero flat 2D Compose overlays inside Lentes SBS mode!
 */
object VrBrowserHud {

    const val TEX_W = VrFloatingKeyboard.TEX_W // 1024
    const val TEX_H = VrFloatingKeyboard.TEX_H // 460
    const val ASPECT = TEX_W.toFloat() / TEX_H.toFloat()

    enum class DockAction(val tooltip: String) {
        TOP_BANNER("Ação de vídeo / VR"),
        BACK("Voltar página"),
        FORWARD("Avançar página"),
        RELOAD("Recarregar página"),
        SCROLL_UP("Subir página"),
        SCROLL_DOWN("Descer página"),
        KEYBOARD("Abrir teclado VR / Endereço"),
        INVERT_PITCH("Inverter câmera vertical"),
        DESKTOP("Modo PC / Mobile"),
        RECENTER("Centralizar tela"),
        VIDEO_CHOICE("Opções de vídeo / VR"),
        OPEN_2D("Continuar no modo 2D"),
        EXIT("Sair do Navegador VR")
    }

    enum class DialogAction {
        PRIMARY,
        SECONDARY,
        CANCEL
    }

    data class DockHit(
        val action: DockAction,
        val tooltip: String,
        val key: String
    )

    data class DialogHit(
        val action: DialogAction,
        val key: String
    )

    data class DockState(
        val blockedCount: Int = 0,
        val videoDetected: Boolean = false,
        val siteVrAvailable: Boolean = false,
        val sitePlayerExpanded: Boolean = false,
        val invertVerticalLook: Boolean = false,
        val desktopMode: Boolean = true,
        val noticeText: String = "",
        val hoveredKey: String = "",
        val hoveredTooltip: String = ""
    )

    data class DialogState(
        val title: String,
        val body: String,
        val primaryLabel: String,
        val secondaryLabel: String,
        val cancelLabel: String? = null,
        val primaryDanger: Boolean = false,
        val hoveredKey: String = ""
    )

    private data class RectBtn(
        val action: DockAction,
        val rect: RectF
    )

    private val topBannerRect = RectF(172f, 22f, TEX_W - 172f, 96f)
    private val row1Buttons: List<RectBtn>
    private val row2Buttons: List<RectBtn>

    init {
        val gap = 12f
        val xStart = 32f
        val totalW = TEX_W - 64f // 960f

        val r1Actions = listOf(
            DockAction.BACK,
            DockAction.FORWARD,
            DockAction.RELOAD,
            DockAction.SCROLL_UP,
            DockAction.SCROLL_DOWN,
            DockAction.KEYBOARD
        )
        val r1W = (totalW - gap * (r1Actions.size - 1)) / r1Actions.size.toFloat()
        val r1 = ArrayList<RectBtn>(r1Actions.size)
        var x = xStart
        for (a in r1Actions) {
            r1.add(RectBtn(a, RectF(x, 166f, x + r1W, 272f)))
            x += r1W + gap
        }
        row1Buttons = r1

        val r2Actions = listOf(
            DockAction.INVERT_PITCH,
            DockAction.DESKTOP,
            DockAction.RECENTER,
            DockAction.VIDEO_CHOICE,
            DockAction.OPEN_2D,
            DockAction.EXIT
        )
        val r2W = (totalW - gap * (r2Actions.size - 1)) / r2Actions.size.toFloat()
        val r2 = ArrayList<RectBtn>(r2Actions.size)
        x = xStart
        for (a in r2Actions) {
            r2.add(RectBtn(a, RectF(x, 290f, x + r2W, 396f)))
            x += r2W + gap
        }
        row2Buttons = r2
    }

    private fun dialogButtons(hasCancel: Boolean): List<Pair<DialogAction, RectF>> {
        val y0 = 304f
        val y1 = 398f
        return if (hasCancel) {
            listOf(
                DialogAction.CANCEL to RectF(72f, y0, 326f, y1),
                DialogAction.SECONDARY to RectF(346f, y0, 646f, y1),
                DialogAction.PRIMARY to RectF(666f, y0, 952f, y1)
            )
        } else {
            listOf(
                DialogAction.SECONDARY to RectF(132f, y0, 492f, y1),
                DialogAction.PRIMARY to RectF(532f, y0, 892f, y1)
            )
        }
    }

    fun hitTestDock(u: Float, v: Float, bannerInteractive: Boolean): DockHit? {
        if (u !in 0f..1f || v !in 0f..1f) return null
        val px = u * TEX_W
        val py = v * TEX_H
        if (bannerInteractive && topBannerRect.contains(px, py)) {
            return DockHit(DockAction.TOP_BANNER, DockAction.TOP_BANNER.tooltip, DockAction.TOP_BANNER.name)
        }
        for (b in row1Buttons) {
            if (b.rect.contains(px, py)) {
                return DockHit(b.action, b.action.tooltip, b.action.name)
            }
        }
        for (b in row2Buttons) {
            if (b.rect.contains(px, py)) {
                return DockHit(b.action, b.action.tooltip, b.action.name)
            }
        }
        return null
    }

    fun hitTestDialog(u: Float, v: Float, hasCancel: Boolean): DialogHit? {
        if (u !in 0f..1f || v !in 0f..1f) return null
        val px = u * TEX_W
        val py = v * TEX_H
        for ((action, rect) in dialogButtons(hasCancel)) {
            if (rect.contains(px, py)) {
                return DialogHit(action, action.name)
            }
        }
        return null
    }

    fun drawDock(bitmap: Bitmap, state: DockState) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Top floating pill (video detected / site VR available / exit expanded player / short notice)
        val bannerText = when {
            state.sitePlayerExpanded -> "✕  Sair do player expandido"
            state.siteVrAvailable -> "★  VR do site disponível · Abrir"
            state.videoDetected -> "▶  Vídeo detectado · Assistir em VR"
            state.noticeText.isNotBlank() -> state.noticeText
            state.hoveredTooltip.isNotBlank() -> state.hoveredTooltip
            else -> ""
        }
        if (bannerText.isNotBlank()) {
            val hovered = state.hoveredKey == DockAction.TOP_BANNER.name
            val isVideo = state.videoDetected || state.siteVrAvailable
            val isExpanded = state.sitePlayerExpanded
            bgPaint.color = when {
                isExpanded && hovered -> Color.rgb(220, 38, 38)
                isExpanded -> Color.argb(232, 153, 27, 27)
                state.siteVrAvailable && hovered -> Color.rgb(124, 58, 237)
                state.siteVrAvailable -> Color.argb(235, 109, 40, 217)
                isVideo && hovered -> Color.rgb(96, 165, 250)
                isVideo -> Color.argb(238, 37, 99, 235)
                else -> Color.argb(228, 22, 28, 42)
            }
            bgPaint.shader = null
            canvas.drawRoundRect(topBannerRect, 37f, 37f, bgPaint)
            strokePaint.strokeWidth = if (hovered) 3.5f else 1.8f
            strokePaint.color = if (hovered) Color.rgb(191, 219, 254) else Color.argb(120, 148, 163, 184)
            canvas.drawRoundRect(topBannerRect, 37f, 37f, strokePaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 26f
            canvas.drawText(bannerText, topBannerRect.centerX(), topBannerRect.centerY() + 9f, textPaint)
        }

        // Main dark translucent rounded dock background
        val deckRect = RectF(16f, 128f, TEX_W - 16f, 444f)
        bgPaint.shader = LinearGradient(
            0f, deckRect.top, 0f, deckRect.bottom,
            Color.argb(238, 15, 20, 32),
            Color.argb(246, 8, 10, 18),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(deckRect, 30f, 30f, bgPaint)
        bgPaint.shader = null
        strokePaint.strokeWidth = 2.2f
        strokePaint.color = Color.argb(95, 148, 163, 184)
        canvas.drawRoundRect(deckRect, 30f, 30f, strokePaint)

        // Subtle status header inside top of dock (shield count)
        textPaint.textSize = 18f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.color = if (state.blockedCount > 0) Color.rgb(115, 235, 140) else Color.argb(175, 148, 163, 184)
        val statusMsg = if (state.blockedCount > 0) {
            "Escudo ativo · ${state.blockedCount} bloqueado(s)"
        } else {
            "Controles do Navegador VR"
        }
        canvas.drawText(statusMsg, TEX_W * 0.5f, 154f, textPaint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        // Draw Row 1
        for (b in row1Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val label = when (b.action) {
                DockAction.BACK -> "◀ Voltar"
                DockAction.FORWARD -> "Avançar ▶"
                DockAction.RELOAD -> "↻ Recarr."
                DockAction.SCROLL_UP -> "▲ Subir"
                DockAction.SCROLL_DOWN -> "▼ Descer"
                DockAction.KEYBOARD -> "⌨ Teclado"
                else -> ""
            }
            val isAccent = b.action == DockAction.KEYBOARD
            drawDockButton(canvas, b.rect, label, hovered, isAccent, isDanger = false, isActive = false, bgPaint, strokePaint, textPaint)
        }

        // Draw Row 2
        for (b in row2Buttons) {
            val hovered = state.hoveredKey == b.action.name
            val label = when (b.action) {
                DockAction.INVERT_PITCH -> if (state.invertVerticalLook) "Inv↕ ON" else "Câm↕"
                DockAction.DESKTOP -> if (state.desktopMode) "PC ON" else "Mobile"
                DockAction.RECENTER -> "◎ Centro"
                DockAction.VIDEO_CHOICE -> if (state.siteVrAvailable) "★ VR Site" else "▶ Vídeo"
                DockAction.OPEN_2D -> "Modo 2D"
                DockAction.EXIT -> "✕ Sair"
                else -> ""
            }
            val isActive = (b.action == DockAction.INVERT_PITCH && state.invertVerticalLook) ||
                (b.action == DockAction.DESKTOP && state.desktopMode) ||
                (b.action == DockAction.VIDEO_CHOICE && (state.videoDetected || state.siteVrAvailable))
            drawDockButton(
                canvas,
                b.rect,
                label,
                hovered,
                isAccent = b.action == DockAction.VIDEO_CHOICE && (state.videoDetected || state.siteVrAvailable),
                isDanger = b.action == DockAction.EXIT,
                isActive = isActive,
                bgPaint,
                strokePaint,
                textPaint
            )
        }
    }

    private fun drawDockButton(
        canvas: Canvas,
        rect: RectF,
        label: String,
        hovered: Boolean,
        isAccent: Boolean,
        isDanger: Boolean,
        isActive: Boolean,
        bgPaint: Paint,
        strokePaint: Paint,
        textPaint: Paint
    ) {
        bgPaint.color = when {
            isDanger && hovered -> Color.rgb(220, 38, 38)
            isDanger -> Color.argb(190, 127, 29, 29)
            hovered -> Color.rgb(59, 130, 246)
            isAccent -> Color.argb(228, 37, 99, 235)
            isActive -> Color.argb(210, 30, 64, 140)
            else -> Color.argb(215, 30, 36, 52)
        }
        canvas.drawRoundRect(rect, 20f, 20f, bgPaint)

        strokePaint.color = if (hovered) Color.rgb(191, 219, 254) else Color.argb(72, 148, 163, 184)
        strokePaint.strokeWidth = if (hovered) 3.4f else 1.6f
        canvas.drawRoundRect(rect, 20f, 20f, strokePaint)

        textPaint.color = Color.WHITE
        textPaint.textSize = if (label.length >= 9) 21f else 23f
        canvas.drawText(label, rect.centerX(), rect.centerY() + 8f, textPaint)
    }

    fun drawDialog(bitmap: Bitmap, state: DialogState) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val card = RectF(32f, 36f, TEX_W - 32f, TEX_H - 36f)
        bgPaint.shader = LinearGradient(
            0f, card.top, 0f, card.bottom,
            Color.argb(248, 19, 25, 40),
            Color.argb(252, 10, 14, 24),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(card, 36f, 36f, bgPaint)
        bgPaint.shader = null
        strokePaint.strokeWidth = 3f
        strokePaint.color = Color.argb(145, 96, 165, 250)
        canvas.drawRoundRect(card, 36f, 36f, strokePaint)

        // Title
        textPaint.color = Color.WHITE
        textPaint.textSize = 36f
        canvas.drawText(state.title.take(36), TEX_W * 0.5f, 118f, textPaint)

        // Wrapped body lines (max 3 lines cleanly)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = Color.argb(220, 203, 213, 225)
            textSize = 24f
        }
        val lines = wrapText(state.body, bodyPaint, card.width() - 96f, maxLines = 3)
        var ly = 182f
        for (line in lines) {
            canvas.drawText(line, TEX_W * 0.5f, ly, bodyPaint)
            ly += 34f
        }

        val btns = dialogButtons(state.cancelLabel != null)
        for ((action, rect) in btns) {
            val hovered = state.hoveredKey == action.name
            val label = when (action) {
                DialogAction.PRIMARY -> state.primaryLabel
                DialogAction.SECONDARY -> state.secondaryLabel
                DialogAction.CANCEL -> state.cancelLabel.orEmpty()
            }
            bgPaint.color = when {
                action == DialogAction.PRIMARY && state.primaryDanger && hovered -> Color.rgb(239, 68, 68)
                action == DialogAction.PRIMARY && state.primaryDanger -> Color.rgb(185, 28, 28)
                action == DialogAction.PRIMARY && hovered -> Color.rgb(96, 165, 250)
                action == DialogAction.PRIMARY -> Color.rgb(37, 99, 235)
                hovered -> Color.argb(235, 59, 118, 214)
                else -> Color.argb(220, 35, 42, 60)
            }
            canvas.drawRoundRect(rect, 24f, 24f, bgPaint)
            strokePaint.strokeWidth = if (hovered) 4f else 2f
            strokePaint.color = if (hovered) Color.rgb(191, 219, 254) else Color.argb(95, 148, 163, 184)
            canvas.drawRoundRect(rect, 24f, 24f, strokePaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = if (label.length >= 16) 22f else 26f
            canvas.drawText(label, rect.centerX(), rect.centerY() + 9f, textPaint)
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val rawLines = text.split('\n')
        val out = ArrayList<String>(maxLines)
        for (raw in rawLines) {
            var remaining = raw.trim()
            while (remaining.isNotEmpty() && out.size < maxLines) {
                if (paint.measureText(remaining) <= maxWidth) {
                    out.add(remaining)
                    break
                }
                var cut = remaining.length
                while (cut > 8 && paint.measureText(remaining.substring(0, cut)) > maxWidth) {
                    cut--
                }
                val lastSpace = remaining.lastIndexOf(' ', cut)
                val splitAt = if (lastSpace > cut / 2) lastSpace else cut
                out.add(remaining.substring(0, splitAt).trim())
                remaining = remaining.substring(splitAt).trim()
            }
            if (out.size >= maxLines) break
        }
        return out
    }
}
