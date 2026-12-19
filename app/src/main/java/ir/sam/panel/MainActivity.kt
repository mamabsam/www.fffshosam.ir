package ir.sam.panel

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var cfg: Cfg
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var sw: SwitchCompat
    private lateinit var st: TextView
    private var pend = false

    private val proj = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK && data != null) boot(r.resultCode, r.data)
        else { toast(T.s("denied", cfg.lang)); cfg.master = false; sw.isChecked = false }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        cfg = Cfg(this)
        .val data=r.data if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        ui()
    }

    override fun onResume() { super.onResume(); if (pend && cfg.master) go(); status() }

    private fun ui() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(Ui.BG))
            setPadding(Ui.dp(this@MainActivity, 22f), Ui.dp(this@MainActivity, 54f),
                Ui.dp(this@MainActivity, 22f), Ui.dp(this@MainActivity, 18f))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(Ui.label(this, "SAM", 44f, "#FFFFFF", true))
        root.addView(Ui.label(this, T.s("author", cfg.lang), 13f, Ui.PINK, true))
        root.addView(Ui.label(this, T.s("ver", cfg.lang), 10f, Ui.GREY))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(this@MainActivity, 16f), Ui.dp(this@MainActivity, 16f),
                Ui.dp(this@MainActivity, 16f), Ui.dp(this@MainActivity, 16f))
            background = Ui.round(this@MainActivity, 18f, Ui.CARD, Ui.LINE)
            setMargins(this@MainActivity)
        }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(Ui.label(this, T.s("master", cfg.lang), 15f, "#FFFFFF", true))
        c.addView(Ui.label(this, T.s("master_sub", cfg.lang), 9f, Ui.GREY))
        card.addView(c, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        sw = SwitchCompat(this).apply {
            isChecked = cfg.master
            setOnCheckedChangeListener { _, on -> master(on) }
        }
        card.addView(sw)
        root.addView(card)

        st = Ui.label(this, "", 10f, Ui.DIM)
        root.addView(st)
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(this@MainActivity, 12f), Ui.dp(this@MainActivity, 8f),
                Ui.dp(this@MainActivity, 12f), Ui.dp(this@MainActivity, 8f))
            background = Ui.round(this@MainActivity, 16f, Ui.CARD, Ui.LINE)
        }
        bar.addView(Ui.label(this, T.s("lang", cfg.lang), 10f, Ui.GREY))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(chip("فارسی", cfg.lang == Lang.FA) { cfg.lang = Lang.FA; ui() })
        bar.addView(chip("EN", cfg.lang == Lang.EN) { cfg.lang = Lang.EN; ui() })
        root.addView(bar)

        setContentView(ScrollView(this).apply { addView(root) })
        status()
    }

    private fun LinearLayout.setMargins(c: android.content.Context) {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = Ui.dp(c, 22f) }
    }

    private fun chip(t: String, on: Boolean, tap: () -> Unit): TextView =
        Ui.label(this, t, 11f, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(this@MainActivity, 14f), Ui.dp(this@MainActivity, 6f),
                Ui.dp(this@MainActivity, 14f), Ui.dp(this@MainActivity, 6f))
            background = Ui.round(this@MainActivity, 10f, if (on) Ui.PINK else Ui.CARD)
            setOnClickListener { tap() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = Ui.dp(this@MainActivity, 6f) }
        }

    private fun master(on: Boolean) {
        cfg.master = on
        if (!on) {
            pend = false
            stopService(Intent(this, SamPanelService::class.java))
            st.text = T.s("off", cfg.lang)
            return
        }
        pend = true
        go()
    }

    private fun go() {
        if (!Settings.canDrawOverlays(this)) {
            toast(T.s("need_ov", cfg.lang))
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (AimAssistService.instance == null) {
            toast(T.s("need_acc", cfg.lang))
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1); return }
        pend = false
        val m = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        proj.launch(m.createScreenCaptureIntent())
    }

    private fun boot(code: Int, data: Intent) {
        ContextCompat.startForegroundService(this, Intent(this, SamPanelService::class.java).apply {
            putExtra("code", code); putExtra("data", data)
        })
        toast(T.s("svc_on", cfg.lang))
        st.text = T.s("launching", cfg.lang)
        ui.postDelayed({ game() }, 800)
    }

    private fun game() {
        for (p in arrayOf("com.dts.freefireth", "com.dts.freefiremax")) {
            val i = packageManager.getLaunchIntentForPackage(p)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                ui.postDelayed({ finish() }, 600)
                return
            }
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.dts.freefireth")))
        } catch (_: Throwable) {}
    }

    private fun status() {
        st.text = when {
            !cfg.master -> T.s("ready", cfg.lang)
            !Settings.canDrawOverlays(this) -> T.s("need_ov", cfg.lang)
            AimAssistService.instance == null -> T.s("need_acc", cfg.lang)
            else -> T.s("on", cfg.lang)
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
}
