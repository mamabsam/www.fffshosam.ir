package ir.sam.panel

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import kotlin.math.abs

class Dock(
    private val ctx: Context,
    private val cfg: Cfg,
    private val keys: List<String>,
    private val onToggle: (String, Boolean) -> Unit,
    private val onPanel: () -> Unit
) {
    private val glyph = mapOf("hs" to "H", "esp" to "E", "freeze" to "F",
        "ghost" to "G", "fly" to "J", "gems" to "\u25C6", "boost" to "B")
    private val views = ArrayList<Pair<String, TextView>>()
    private var lp: WindowManager.LayoutParams? = null

    fun build(x: Int, y: Int): Pair<View, WindowManager.LayoutParams> {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(Ui.dp(ctx, 5f), Ui.dp(ctx, 5f), Ui.dp(ctx, 5f), Ui.dp(ctx, 5f))
            background = Ui.round(ctx, 22f, Ui.CARD, Ui.LINE)
        }
        val g = Ui.label(ctx, "\u2261", 16f, Ui.GREY, true).apply {
            gravity = Gravity.CENTER
            background = Ui.round(ctx, 14f, Ui.LINE)
            layoutParams = LinearLayout.LayoutParams(Ui.dp(ctx, 34f), Ui.dp(ctx, 22f))
                .apply { bottomMargin = Ui.dp(ctx, 5f) }
        }
        col.addView(g)
        for (k in keys) add(col, k)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }
        lp = p
        paint()
        drag(g, p)
        return col to p
    }

    private fun add(c: LinearLayout, id: String) {
        val v = Ui.label(ctx, glyph[id] ?: "?", 14f, "#FFFFFF", true).apply {
            gravity = Gravity.CENTER
            background = Ui.round(ctx, 16f, Ui.CARD, Ui.LINE)
            layoutParams = LinearLayout.LayoutParams(Ui.dp(ctx, 34f), Ui.dp(ctx, 34f))
                .apply { bottomMargin = Ui.dp(ctx, 4f) }
            setOnClickListener {
                val n = !state(id); apply(id, n); onToggle(id, n); paint()
            }
        }
        views.add(id to v)
        c.addView(v)
    }

    private fun state(id: String) = when (id) {
        "hs" -> cfg.hs; "esp" -> cfg.esp; "freeze" -> cfg.freeze
        "ghost" -> cfg.ghost; "gems" -> cfg.gemsOn; else -> false
    }

    private fun apply(id: String, v: Boolean) {
        when (id) {
            "hs" -> cfg.hs = v; "esp" -> cfg.esp = v; "freeze" -> cfg.freeze = v
            "ghost" -> cfg.ghost = v; "gems" -> cfg.gemsOn = v
        }
    }

    private fun paint() {
        for ((id, v) in views) {
            val on = state(id)
            v.background = when {
                !on -> Ui.round(ctx, 16f, Ui.CARD, Ui.LINE)
                id == "esp" || id == "fly" -> Ui.round(ctx, 16f, Ui.VIOLET)
                id == "freeze" -> Ui.round(ctx, 16f, Ui.BLUE)
                id == "gems" -> Ui.round(ctx, 16f, Ui.GREEN)
                else -> Ui.round(ctx, 16f, Ui.PINK)
            }
            v.alpha = if (on) 1f else 0.7f
        }
    }

    private fun drag(g: View, p: WindowManager.LayoutParams) {
        var bx = 0; var by = 0; var tx = 0f; var ty = 0f
        g.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { bx = p.x; by = p.y; tx = e.rawX; ty = e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    p.x = bx + (e.rawX - tx).toInt(); p.y = by + (e.rawY - ty).toInt()
                    (ctx as? SamPanelService)?.moveDock(); true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawX - tx) < Ui.dp(ctx, 8f) && abs(e.rawY - ty) < Ui.dp(ctx, 8f)) onPanel()
                    true
                }
                else -> false
            }
        }
    }
}

class Panel(private val ctx: Context, private val cfg: Cfg, private val host: Host) {

    interface Host {
        fun calibrate(); fun boost(); fun flyNow(); fun ghostNow(); fun redeem()
        fun refreshEsp(); fun refreshGems(); fun refreshDot()
        fun setLang(l: Lang); fun closePanel(); fun status(): String
        fun rootToggle(on: Boolean); fun resolve(); fun hover(on: Boolean); fun speed(on: Boolean)
        fun gemWrite(on: Boolean); fun codes(): List<Pair<String, Boolean>>
        fun addCode(c: String); fun removeCode(c: String); fun redeemCode(c: String)
        fun setDock(k: String, on: Boolean); fun dockOn(k: String): Boolean
    }

    private lateinit var body: LinearLayout

    fun build(): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 13f), Ui.dp(ctx, 10f), Ui.dp(ctx, 13f), Ui.dp(ctx, 12f))
            background = Ui.round(ctx, 18f, "#F20B0F14", "#33FFFFFF")
        }
        val head = Ui.row(ctx)
        head.addView(Ui.label(ctx, "SAM", 18f, "#FFFFFF", true))
        head.addView(Ui.label(ctx, "  " + T.s("author", cfg.lang), 9f, Ui.GREY),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(TextView(ctx).apply {
            text = T.s("close", cfg.lang); setTextColor(Color.parseColor(Ui.PINK)); textSize = 15f
            gravity = Gravity.CENTER; setOnClickListener { host.closePanel() }
        }, LinearLayout.LayoutParams(Ui.dp(ctx, 26f), Ui.dp(ctx, 26f)))
        card.addView(head)
        card.addView(Ui.divider(ctx))

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 390f))
        }
        body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        card.addView(scroll)
        rebuild()
        return card
    }

    fun rebuild() {
        body.removeAllViews()
        body.layoutDirection =
            if (cfg.lang == Lang.FA) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val langRow = Ui.row(ctx)
        langRow.addView(Ui.label(ctx, T.s("lang", cfg.lang), 10f, Ui.GREY))
        langRow.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        langRow.addView(chip("فارسی", cfg.lang == Lang.FA) { host.setLang(Lang.FA) })
        langRow.addView(chip("EN", cfg.lang == Lang.EN) { host.setLang(Lang.EN) })
        body.addView(langRow)

        body.addView(section("aim"))
        body.addView(toggle("hs", cfg.hs) { cfg.hs = it })
        body.addView(slider("wasted", cfg.wasted, 0, 100) { cfg.wasted = it })
        body.addView(toggle("tapfire", cfg.tapFire) { cfg.tapFire = it })
        body.addView(toggle("smooth", cfg.smooth) { cfg.smooth = it })
        body.addView(toggle("crouch", cfg.crouch) { cfg.crouch = it })
        body.addView(chips(arrayOf("w_ar", "w_smg", "w_snip", "w_sg", "w_pist"), cfg.weapon) {
            cfg.weapon = it
        })

        body.addView(Ui.divider(ctx))
        body.addView(section("vision"))
        body.addView(toggle("esp", cfg.esp) { cfg.esp = it; host.refreshEsp() })
        body.addView(chips(arrayOf("r_near", "r_mid", "r_far"), cfg.espRange) {
            cfg.espRange = it; host.refreshEsp()
        })
        body.addView(toggle("dot", cfg.dot) { cfg.dot = it; host.refreshDot() })

        body.addView(Ui.divider(ctx))
        body.addView(section("move"))
        body.addView(toggle("freeze", cfg.freeze) { cfg.freeze = it })
        body.addView(toggle("ghost", cfg.ghost) { cfg.ghost = it })
        body.addView(slider("jdist", cfg.jumpDist, 50, 250) { cfg.jumpDist = it })
        body.addView(action("fly_now", Ui.VIOLET) { host.flyNow() })
        body.addView(action("ghost_now", Ui.BLUE) { host.ghostNow() })

        body.addView(Ui.divider(ctx))
        body.addView(section("wallet"))
        body.addView(toggle("gems", cfg.gemsOn) { cfg.gemsOn = it; host.refreshGems() })
        val amt = intArrayOf(9_999, 25_000, 99_999, 500_000)
        body.addView(chips(arrayOf("9,999", "25K", "99,999", "500K"),
            amt.indexOfFirst { it == cfg.gems }.coerceAtLeast(0)) { i ->
            cfg.gems = amt[i]; host.refreshGems(); host.gemWrite(cfg.gemWrite)
        })
        body.addView(Ui.label(ctx, T.s("gem_note", cfg.lang), 8.5f, "#FFB020"))
        body.addView(toggle("gem_write", cfg.gemWrite) { cfg.gemWrite = it; host.gemWrite(it) })

        body.addView(section("codes"))
        val row = Ui.row(ctx)
        val f = EditText(ctx).apply {
            hint = T.s("code_hint", cfg.lang); textSize = 10f; setSingleLine()
            setTextColor(Color.WHITE); setHintTextColor(Color.parseColor(Ui.DIM))
            background = Ui.round(ctx, 9f, Ui.CARD, Ui.LINE)
            setPadding(Ui.dp(ctx, 8f), Ui.dp(ctx, 5f), Ui.dp(ctx, 8f), Ui.dp(ctx, 5f))
        }
        row.addView(f, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(chip(T.s("code_add", cfg.lang), true) {
            host.addCode(f.text.toString()); f.setText(""); rebuild()
        })
        body.addView(row)
        val bank = host.codes()
        if (bank.isEmpty()) body.addView(Ui.label(ctx, T.s("code_empty", cfg.lang), 9f, Ui.DIM))
        else for ((c, used) in bank) {
            val r = Ui.row(ctx)
            r.addView(Ui.label(ctx, c, 10f, if (used) Ui.DIM else "#FFFFFF"))
            r.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            r.addView(chip(T.s("code_go", cfg.lang), false) { host.redeemCode(c) })
            r.addView(chip("✕", false) { host.removeCode(c); rebuild() })
            body.addView(r)
        }
        body.addView(action("redeem", Ui.GREEN) { host.redeem() })

        body.addView(Ui.divider(ctx))
        body.addView(section("root"))
        body.addView(toggle("root_on", cfg.rootOn) { cfg.rootOn = it; host.rootToggle(it) })
        body.addView(action("resolve", Ui.VIOLET) { host.resolve() })
        body.addView(toggle("speed", cfg.speedOn) { cfg.speedOn = it; host.speed(it) })
        body.addView(toggle("hover", cfg.hoverOn) { cfg.hoverOn = it; host.hover(it) })

        body.addView(Ui.divider(ctx))
        body.addView(section("dock"))
        for (k in Cfg.ALL.split(',')) {
            val r = Ui.row(ctx)
            r.addView(Ui.label(ctx, T.s(k, cfg.lang), 10f, "#FFFFFF"))
            r.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            r.addView(SwitchCompat(ctx).apply {
                isChecked = host.dockOn(k)
                setOnCheckedChangeListener { _, b -> host.setDock(k, b) }
            })
            body.addView(r)
        }

        body.addView(Ui.divider(ctx))
        body.addView(section("tool"))
        body.addView(action("calib", Ui.BLUE) { host.calibrate() })
        body.addView(action("boost", Ui.GREEN) { host.boost() })
        body.addView(action("reset", Ui.CARD) { cfg.learned = 0f; cfg.pxPerDp = 0f })

        body.addView(Ui.label(ctx, host.status(), 9f, Ui.DIM))
    }

    private fun section(k: String): View {
        val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        c.setPadding(0, Ui.dp(ctx, 9f), 0, Ui.dp(ctx, 2f))
        c.addView(Ui.label(ctx, T.s(k, cfg.lang), 11f, Ui.PINK, true))
        val sub = T.s("${k}_sub", cfg.lang)
        if (sub != "${k}_sub") c.addView(Ui.label(ctx, sub, 8.5f, Ui.DIM))
        return c
    }

    private fun toggle(k: String, v: Boolean, cb: (Boolean) -> Unit): View {
        val r = Ui.row(ctx)
        r.setPadding(0, Ui.dp(ctx, 5f), 0, Ui.dp(ctx, 5f))
        val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        c.addView(Ui.label(ctx, T.s(k, cfg.lang), 12f, "#FFFFFF", true))
        val sub = T.s("${k}_sub", cfg.lang)
        if (sub != "${k}_sub") c.addView(Ui.label(ctx, sub, 8.5f, "#7A8496"))
        r.addView(c, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(SwitchCompat(ctx).apply { isChecked = v; setOnCheckedChangeListener { _, b -> cb(b) } })
        return r
    }

    private fun chips(l: Array<String>, sel: Int, pick: (Int) -> Unit): View {
        val r = Ui.row(ctx)
        for (i in l.indices) r.addView(chip(l[i], i == sel) { pick(i); rebuild() })
        return r
    }

    private fun chip(t: String, active: Boolean, tap: () -> Unit): TextView =
        Ui.label(ctx, t, 10f, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(ctx, 9f), Ui.dp(ctx, 5f), Ui.dp(ctx, 9f), Ui.dp(ctx, 5f))
            background = Ui.round(ctx, 9f, if (active) Ui.BLUE else Ui.CARD)
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = Ui.dp(ctx, 5f) }
        }

    private fun slider(k: String, v: Int, min: Int, max: Int, cb: (Int) -> Unit): View {
        val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val t = Ui.label(ctx, "${T.s(k, cfg.lang)}  $v", 10f, Ui.GREY)
        c.addView(t)
        c.addView(SeekBar(ctx).apply {
            this.max = max - min; progress = v - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    t.text = "${T.s(k, cfg.lang)}  ${p + min}"; if (u) cb(p + min)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        return c
    }

    private fun action(k: String, hex: String, tap: () -> Unit): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 10f), Ui.dp(ctx, 7f), Ui.dp(ctx, 10f), Ui.dp(ctx, 7f))
            background = Ui.round(ctx, 11f, hex, if (hex == Ui.CARD) Ui.LINE else null)
            addView(Ui.label(ctx, T.s(k, cfg.lang), 12f, "#FFFFFF", true))
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(ctx, 6f) }
        }
}
