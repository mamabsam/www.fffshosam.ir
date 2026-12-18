package ir.sam.panel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class EspView(ctx: Context) : View(ctx) {

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.argb(90, 255, 45, 90)
    }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = Color.argb(185, 255, 40, 80)
    }
    private val head = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = Color.argb(220, 255, 70, 105)
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 255, 255, 255); textAlign = Paint.Align.CENTER; isFakeBoldText = true
    }
    @Volatile private var blips: List<Blip> = emptyList()
    private val rect = RectF()

    init { isClickable = false; isFocusable = false }

    fun submit(l: List<Blip>) { blips = l; postInvalidateOnAnimation() }

    fun clear() { if (blips.isEmpty()) return; blips = emptyList(); postInvalidateOnAnimation() }

    override fun onDraw(c: Canvas) {
        val l = blips
        if (l.isEmpty()) return
        for (b in l) {
            val h = b.h.coerceIn(26f, height * 0.55f)
            val w = b.w.coerceIn(11f, h * 0.62f)
            val top = b.y - h * 0.5f
            val left = b.x - w * 0.5f
            val hr = w * 0.42f
            head.setAlpha(200)
            c.drawCircle(b.x, top + hr, hr, head)
            rect.set(left, top + hr * 1.7f, left + w, top + h)
            body.setAlpha(165)
            c.drawRoundRect(rect, w * 0.34f, w * 0.34f, body)
            glow.setAlpha(70)
            c.drawRoundRect(rect, w * 0.34f, w * 0.34f, glow)
            txt.textSize = (w * 0.42f).coerceIn(16f, 34f)
            c.drawText("${(h / 12).toInt()}", b.x, rect.centerY() + txt.textSize * 0.35f, txt)
        }
    }
}

class CrosshairView(ctx: Context) : View(ctx) {

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3.5f; color = Color.argb(210, 255, 59, 107)
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = Color.argb(235, 255, 59, 107)
    }
    private var r = 22f

    init { isClickable = false; isFocusable = false }

    fun setRadius(v: Float) { r = v.coerceIn(12f, 46f); postInvalidateOnAnimation() }

    override fun onDraw(c: Canvas) {
        val x = width / 2f
        val y = height / 2f
        c.drawCircle(x, y, r, ring)
        c.drawCircle(x, y, 2.6f, core)
        c.drawLine(x - r - 7f, y, x - r + 3f, y, ring)
        c.drawLine(x + r - 3f, y, x + r + 7f, y, ring)
        c.drawLine(x, y - r - 7f, x, y - r + 3f, ring)
        c.drawLine(x, y + r - 3f, x, y + r + 7f, ring)
    }
}

class GemsOverlay(private val ctx: Context) {

    private var root: View? = null
    private var count: TextView? = null

    fun build(): View {
        val pill = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(ctx, 12f), Ui.dp(ctx, 6f), Ui.dp(ctx, 14f), Ui.dp(ctx, 6f))
            background = GradientDrawable().apply {
                cornerRadius = Ui.dp(ctx, 18f).toFloat()
                setColor(Color.parseColor("#E60B0F14"))
                setStroke(Ui.dp(ctx, 1f), Color.parseColor("#66FF3B6B"))
            }
        }
        pill.addView(Ui.label(ctx, "\u25C6", 15f, Ui.PINK))
        val c = Ui.label(ctx, "", 14f, "#FFFFFF", true).apply { setPadding(Ui.dp(ctx, 5f), 0, 0, 0) }
        pill.addView(c)
        count = c
        root = pill
        return pill
    }

    fun set(v: Int) {
        val s = v.toString()
        val sb = StringBuilder()
        for ((i, ch) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(ch)
        }
        count?.text = sb.toString()
    }

    fun view(): View? = root
}
