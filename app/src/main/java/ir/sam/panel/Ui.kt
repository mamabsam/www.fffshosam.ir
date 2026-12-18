package ir.sam.panel

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object Ui {
    const val BG = "#0B0F14"
    const val CARD = "#141A22"
    const val LINE = "#22303D"
    const val PINK = "#FF3B6B"
    const val VIOLET = "#8B00FF"
    const val BLUE = "#3A6BFF"
    const val GREEN = "#0E7C66"
    const val GREY = "#8A94A6"
    const val DIM = "#6C7686"

    fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()

    fun round(c: Context, r: Float, fill: String, stroke: String? = null): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(c, r).toFloat()
            setColor(Color.parseColor(fill))
            if (stroke != null) setStroke(dp(c, 1f), Color.parseColor(stroke))
        }

    fun label(c: Context, t: String, s: Float, col: String, bold: Boolean = false): TextView =
        TextView(c).apply {
            text = t; textSize = s; setTextColor(Color.parseColor(col))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
        }

    fun divider(c: Context): View = View(c).apply {
        setBackgroundColor(Color.parseColor(LINE))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1f))
            .apply { topMargin = dp(c, 8f); bottomMargin = dp(c, 4f) }
    }

    fun row(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }
}
