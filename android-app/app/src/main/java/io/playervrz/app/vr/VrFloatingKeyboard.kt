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
 * Interactive 3D Curved Floating VR Keyboard rendered directly onto the OpenGL HUD texture.
 * Renders INSIDE the same stereo scene and Cardboard lens pass as the browser panel so both eyes
 * fuse cleanly with zero double vision and works via gaze dwell or tap without removing goggles.
 */
object VrFloatingKeyboard {

    const val TEX_W = 1024
    const val TEX_H = 460

    sealed class KeyAction(val id: String) {
        data class Text(val value: String) : KeyAction("TXT:$value")
        data object Backspace : KeyAction("BKSP")
        data object Clear : KeyAction("CLR")
        data object Space : KeyAction("SPACE")
        data object Enter : KeyAction("ENTER")
        data object Shift : KeyAction("SHIFT")
        data object ToggleSymbols : KeyAction("SYM")
        data object ToggleMode : KeyAction("MODE")
        data object Close : KeyAction("CLOSE")
    }

    data class HitResult(
        val action: KeyAction,
        val label: String,
        val id: String
    )

    data class State(
        val text: String = "",
        val urlMode: Boolean = false,
        val shift: Boolean = false,
        val symbols: Boolean = false,
        val hoveredId: String = ""
    )

    private data class KeyRect(
        val rect: RectF,
        val action: KeyAction,
        val label: String,
        val isAccent: Boolean = false,
        val isDanger: Boolean = false,
        val isToggle: Boolean = false
    )

    private val padL = 32f
    private val padR = 992f
    private val usableW = padR - padL // 960f

    private val topModeRect = RectF(32f, 30f, 126f, 80f)
    private val inputDisplayRect = RectF(136f, 30f, 774f, 80f)
    private val topClearRect = RectF(784f, 30f, 902f, 80f)
    private val topCloseRect = RectF(912f, 30f, 992f, 80f)

    private val alphaKeys: List<KeyRect> = buildLayout(symbols = false, shift = false)
    private val alphaShiftKeys: List<KeyRect> = buildLayout(symbols = false, shift = true)
    private val symbolKeys: List<KeyRect> = buildLayout(symbols = true, shift = false)

    private fun keysFor(symbols: Boolean, shift: Boolean): List<KeyRect> = when {
        symbols -> symbolKeys
        shift -> alphaShiftKeys
        else -> alphaKeys
    }

    private fun buildLayout(symbols: Boolean, shift: Boolean): List<KeyRect> {
        val list = ArrayList<KeyRect>(52)
        val gap = 9f

        // Top bar interactive controls
        list.add(KeyRect(topModeRect, KeyAction.ToggleMode, "MODO", isToggle = true))
        list.add(KeyRect(topClearRect, KeyAction.Clear, "LIMPAR"))
        list.add(KeyRect(topCloseRect, KeyAction.Close, "✕", isDanger = true))

        // Row 0 (10 keys)
        val r0 = if (symbols) {
            listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")")
        } else {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        }
        addEvenRow(list, r0, y0 = 98f, y1 = 156f, x0 = padL, totalW = usableW, gap = gap)

        // Row 1 (10 keys)
        val r1 = if (symbols) {
            listOf("-", "_", "=", "+", "[", "]", "{", "}", "/", "\\")
        } else {
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map { if (shift) it.uppercase() else it }
        }
        addEvenRow(list, r1, y0 = 166f, y1 = 224f, x0 = padL, totalW = usableW, gap = gap)

        // Row 2 (9 keys centered)
        val r2 = if (symbols) {
            listOf(":", ";", "\"", "'", ",", ".", "?", "~", "|")
        } else {
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { if (shift) it.uppercase() else it }
        }
        addEvenRow(list, r2, y0 = 234f, y1 = 292f, x0 = padL + 26f, totalW = usableW - 52f, gap = gap)

        // Row 3: Shift + 7 keys + Backspace
        val r3 = if (symbols) {
            listOf("<", ">", "@", ".", "-", "_", "?")
        } else {
            listOf("z", "x", "c", "v", "b", "n", "m").map { if (shift) it.uppercase() else it }
        }
        val sideW = 122f
        list.add(KeyRect(RectF(padL, 302f, padL + sideW, 360f), KeyAction.Shift, if (shift) "⇧ ON" else "⇧", isToggle = true))
        addEvenRow(
            list,
            r3,
            y0 = 302f,
            y1 = 360f,
            x0 = padL + sideW + gap,
            totalW = usableW - (sideW + gap) * 2f,
            gap = gap
        )
        list.add(KeyRect(RectF(padR - sideW, 302f, padR, 360f), KeyAction.Backspace, "⌫"))

        // Row 4: 123/ABC | .com | ESPAÇO | / | ENTER
        val y40 = 370f
        val y41 = 430f
        var x = padL
        val wSym = 140f
        val wCom = 116f
        val wSpace = 416f
        val wSlash = 72f
        val wEnter = usableW - (wSym + wCom + wSpace + wSlash + gap * 4f) // 180f

        list.add(KeyRect(RectF(x, y40, x + wSym, y41), KeyAction.ToggleSymbols, if (symbols) "ABC" else "123", isToggle = true))
        x += wSym + gap
        list.add(KeyRect(RectF(x, y40, x + wCom, y41), KeyAction.Text(".com"), ".com"))
        x += wCom + gap
        list.add(KeyRect(RectF(x, y40, x + wSpace, y41), KeyAction.Space, "ESPAÇO"))
        x += wSpace + gap
        list.add(KeyRect(RectF(x, y40, x + wSlash, y41), KeyAction.Text("/"), "/"))
        x += wSlash + gap
        list.add(KeyRect(RectF(x, y40, x + wEnter, y41), KeyAction.Enter, "IR ↵", isAccent = true))

        return list
    }

    private fun addEvenRow(
        out: MutableList<KeyRect>,
        labels: List<String>,
        y0: Float,
        y1: Float,
        x0: Float,
        totalW: Float,
        gap: Float
    ) {
        val kw = (totalW - gap * (labels.size - 1)) / labels.size.toFloat()
        var x = x0
        for (lbl in labels) {
            out.add(KeyRect(RectF(x, y0, x + kw, y1), KeyAction.Text(lbl), lbl))
            x += kw + gap
        }
    }

    fun hitTest(u: Float, v: Float, symbols: Boolean, shift: Boolean): HitResult? {
        if (u !in 0f..1f || v !in 0f..1f) return null
        val px = u * TEX_W
        val py = v * TEX_H
        for (k in keysFor(symbols, shift)) {
            if (k.rect.contains(px, py)) {
                return HitResult(action = k.action, label = k.label, id = k.action.id)
            }
        }
        return null
    }

    fun draw(bitmap: Bitmap, state: State) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Main dark translucent rounded keyboard frame
        val deckRect = RectF(16f, 14f, TEX_W - 16f, TEX_H - 14f)
        bgPaint.shader = LinearGradient(
            0f, deckRect.top, 0f, deckRect.bottom,
            Color.argb(238, 16, 20, 30),
            Color.argb(246, 8, 10, 16),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(deckRect, 30f, 30f, bgPaint)
        bgPaint.shader = null
        strokePaint.color = Color.argb(95, 148, 163, 184)
        strokePaint.strokeWidth = 2.2f
        canvas.drawRoundRect(deckRect, 30f, 30f, strokePaint)

        // Input preview bar
        bgPaint.color = Color.argb(235, 6, 9, 15)
        canvas.drawRoundRect(inputDisplayRect, 14f, 14f, bgPaint)
        strokePaint.color = Color.argb(120, 96, 165, 250)
        strokePaint.strokeWidth = 1.8f
        canvas.drawRoundRect(inputDisplayRect, 14f, 14f, strokePaint)

        val inputPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = if (state.text.isEmpty()) Color.argb(150, 148, 163, 184) else Color.WHITE
        }
        val displayStr = if (state.text.isEmpty()) {
            if (state.urlMode) "Digite site ou busca..." else "Digite sua pesquisa..."
        } else {
            trimForDisplay(state.text + "_", inputPaint, inputDisplayRect.width() - 32f)
        }
        canvas.drawText(displayStr, inputDisplayRect.left + 16f, inputDisplayRect.centerY() + 8f, inputPaint)

        // Draw all keys
        for (k in keysFor(state.symbols, state.shift)) {
            val hovered = state.hoveredId == k.action.id
            val isMode = k.action == KeyAction.ToggleMode
            val activeToggle = (k.action == KeyAction.Shift && state.shift && !state.symbols) ||
                (k.action == KeyAction.ToggleSymbols && state.symbols) ||
                (isMode && state.urlMode)

            bgPaint.color = when {
                k.isDanger && hovered -> Color.rgb(220, 38, 38)
                k.isDanger -> Color.argb(190, 127, 29, 29)
                k.isAccent && hovered -> Color.rgb(96, 165, 250)
                k.isAccent -> Color.rgb(37, 99, 235)
                hovered -> Color.argb(235, 59, 118, 214)
                activeToggle -> Color.argb(220, 37, 99, 235)
                else -> Color.argb(215, 30, 36, 52)
            }
            canvas.drawRoundRect(k.rect, 14f, 14f, bgPaint)

            strokePaint.color = if (hovered) Color.rgb(191, 219, 254) else Color.argb(72, 148, 163, 184)
            strokePaint.strokeWidth = if (hovered) 3.2f else 1.4f
            canvas.drawRoundRect(k.rect, 14f, 14f, strokePaint)

            val labelText = when (k.action) {
                KeyAction.ToggleMode -> if (state.urlMode) "URL" else "SITE"
                KeyAction.Enter -> if (state.urlMode) "IR ↵" else "BUSCAR ↵"
                else -> k.label
            }
            textPaint.color = Color.WHITE
            textPaint.textSize = when {
                labelText.length >= 6 -> 18f
                labelText.length >= 3 -> 20f
                else -> 25f
            }
            canvas.drawText(labelText, k.rect.centerX(), k.rect.centerY() + (textPaint.textSize * 0.34f), textPaint)
        }
    }

    private fun trimForDisplay(raw: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(raw) <= maxWidth) return raw
        var s = raw
        while (s.length > 4 && paint.measureText("…$s") > maxWidth) {
            s = s.substring(1)
        }
        return "…$s"
    }
}
