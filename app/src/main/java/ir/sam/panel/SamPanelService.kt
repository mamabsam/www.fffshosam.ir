package ir.sam.panel

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.max

class SamPanelService : Service(), Panel.Host {

    private lateinit var wm: WindowManager
    private lateinit var cfg: Cfg

    private var proj: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null

    private var th: HandlerThread? = null
    private var wk: Handler? = null
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var head: HeadLock
    private lateinit var esp: EspEngine
    private lateinit var espView: EspView
    private lateinit var dot: CrosshairView
    private lateinit var macro: MacroEngine
    private lateinit var gems: GemsOverlay
    private lateinit var bank: CodeBank
    private lateinit var root: RootBridge

    private var dock: View? = null
    private var panel: View? = null
    private var bannerV: TextView? = null
    private var dx = 0
    private var dy = 0
    private var busy = false
    private var frames = 0
    private var fs = 0L
    private var cs = 0
    private var strip: IntArray? = null
    private var srows = 0
    private var scol = 0

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        cfg = Cfg(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        head = HeadLock(this, cfg)
        esp = EspEngine()
        espView = EspView(this)
        dot = CrosshairView(this)
        dot.setRadius(cfg.dotSize.toFloat())
        macro = MacroEngine(this, cfg)
        gems = GemsOverlay(this)
        bank = CodeBank(this)
        root = RootBridge(cfg)
        dx = Ui.dp(this, 8f); dy = Ui.dp(this, 140f)
        th = HandlerThread("sam", Process.THREAD_PRIORITY_URGENT_DISPLAY).also { it.start() }
        wk = Handler(th!!.looper)
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        startForeground(NID, note())
        val code = i?.getIntExtra("code", 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33)
            i?.getParcelableExtra("data", Intent::class.java)
        else @Suppress("DEPRECATION") i?.getParcelableExtra("data")

        if (reader == null && code != 0 && data != null) capture(code, data)
        if (espView.parent == null) add(espView)
        if (cfg.dot && dot.parent == null) add(dot)
        if (dock == null) dock()
        if (panel == null) panel()
        macro.setFreeze(cfg.freeze)
        macro.setGhost(cfg.ghost)
        refreshGems()
        if (cfg.rootOn) ui.post { attach() }
        return START_STICKY
    }

    private fun add(v: View) {
        try {
            wm.addView(v, WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ))
        } catch (_: Throwable) {}
    }

    private fun capture(code: Int, data: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val p = try { mgr.getMediaProjection(code, data) } catch (_: Throwable) { null } ?: return
        proj = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { release() }
        }, wk)
        val dm = resources.displayMetrics
        val w = max(128, dm.widthPixels / SCALE)
        val h = max(128, dm.heightPixels / SCALE)
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        reader = r
        vd = try {
            p.createVirtualDisplay("sam", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, wk)
        } catch (_: Throwable) { null }

        r.setOnImageAvailableListener({ ir ->
            val img = try { ir.acquireLatestImage() } catch (_: Throwable) { null }
                ?: return@setOnImageAvailableListener
            try { if (!busy) frame(img) } catch (_: Throwable) {} finally { img.close() }
        }, wk)
    }

    private fun frame(img: Image) {
        val now = System.currentTimeMillis()
        if (now - img.timestamp / 1_000_000L > 240) return
        val pl = img.planes[0]
        val f = Frame(pl.buffer, img.width, img.height, pl.rowStride)

        if (cs == 1) { grab(f); return }
        if (cs == 2) { finish(f); return }

        busy = true
        try {
            head.onFrame(f, now)
            frames++
            if (now - fs >= 1000L) { frames = 0; fs = now }
            if (cfg.esp) {
                esp.configure(cfg.espRange, f.w)
                val sc = resources.displayMetrics.widthPixels.toFloat() / f.w
                val b = esp.scan(f, sc)
                ui.post { if (cfg.esp) espView.submit(b) else espView.clear() }
            } else ui.post { espView.clear() }
        } finally { busy = false }
    }

    private fun release() {
        try { vd?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        vd = null; reader = null
        val p = proj; proj = null
        try { p?.stop() } catch (_: Throwable) {}
    }

    private fun overlay(touch: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        (if (touch) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    )

    private fun dock() {
        val old = dock
        if (old != null) {
            val l = old.layoutParams as? WindowManager.LayoutParams
            if (l != null) { dx = l.x; dy = l.y }
            try { wm.removeView(old) } catch (_: Throwable) {}
            dock = null
        }
        val keys = cfg.dockMask.split(',').filter { it.isNotBlank() }
        val d = Dock(this, cfg, keys, { id, on -> onDock(id, on) }, { panel() })
        val (v, l) = d.build(dx, dy)
        dock = v
        try { wm.addView(v, l) } catch (_: Throwable) {}
    }

    fun moveDock() {
        val d = dock ?: return
        val l = d.layoutParams as? WindowManager.LayoutParams ?: return
        try { wm.updateViewLayout(d, l) } catch (_: Throwable) {}
    }

    private fun onDock(id: String, on: Boolean) {
        when (id) {
            "freeze" -> macro.setFreeze(on)
            "ghost" -> macro.setGhost(on)
            "esp" -> if (!on) { esp.reset(); espView.clear() }
            "fly" -> if (on) macro.fly { banner("FLY") }
            "boost" -> boost()
            "gems" -> refreshGems()
        }
    }

    private fun panel() {
        if (panel != null) { closePanel(); return }
        val p = Panel(this, cfg, this).build()
        val l = overlay(true).apply {
            width = Ui.dp(this@SamPanelService, 258f)
            height = WindowManager.LayoutParams.WRAP_CONTENT
            gravity = Gravity.TOP or Gravity.START
            x = Ui.dp(this@SamPanelService, 58f)
            y = Ui.dp(this@SamPanelService, 120f)
        }
        panel = p
        try { wm.addView(p, l) } catch (_: Throwable) {}
    }

    override fun closePanel() {
        val p = panel ?: return
        panel = null
        try { wm.removeView(p) } catch (_: Throwable) {}
    }

    private fun banner(t: String) {
        ui.post {
            val b = bannerV
            if (b != null) { b.text = t; return@post }
            val v = TextView(this).apply {
                text = t; setTextColor(Color.WHITE); textSize = 11f
                setPadding(Ui.dp(this@SamPanelService, 14f), Ui.dp(this@SamPanelService, 6f),
                    Ui.dp(this@SamPanelService, 14f), Ui.dp(this@SamPanelService, 6f))
                background = Ui.round(this@SamPanelService, 18f, "#D9111111")
            }
            val l = overlay(false).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = Ui.dp(this@SamPanelService, 26f)
            }
            bannerV = v
            try { wm.addView(v, l) } catch (_: Throwable) {}
            ui.postDelayed({
                val b2 = bannerV ?: return@postDelayed
                bannerV = null
                try { wm.removeView(b2) } catch (_: Throwable) {}
            }, 1600)
        }
    }

    private fun attach() {
        val pkg = listOf("com.dts.freefireth", "com.dts.freefiremax")
            .firstOrNull { packageManager.getLaunchIntentForPackage(it) != null } ?: return
        Thread {
            val ok = root.attach(pkg)
            if (ok) root.resolve()
            banner(if (ok) "ROOT OK" else "ROOT X")
        }.start()
    }

    override fun rootToggle(on: Boolean) { cfg.rootOn = on; if (on) attach() else root.detach() }
    override fun resolve() { Thread { banner("SIG ${root.resolve()}") }.start() }
    override fun hover(on: Boolean) { cfg.hoverOn = on }
    override fun speed(on: Boolean) { cfg.speedOn = on }

    override fun gemWrite(on: Boolean) { cfg.gemWrite = on }

    override fun calibrate() {
        if (reader == null) { banner("NO CAP"); return }
        cs = 1
        ui.postDelayed({
            if (cs != 1) return@postDelayed
            val dm = resources.displayMetrics
            AimAssistService.swipe(dm.widthPixels * 0.8f, dm.heightPixels * 0.56f, 0f,
                -Ui.dp(this, 24f).toFloat(), 130)
            cs = 2
            ui.postDelayed({ if (cs == 2) { cs = 0; banner("CAL X") } }, 1300)
        }, 110)
    }

    private fun grab(f: Frame) {
        val col = (f.w * 0.86f).toInt().coerceIn(0, f.w - 1)
        val y0 = (f.h * 0.32f).toInt()
        val y1 = (f.h * 0.68f).toInt()
        val rows = y1 - y0
        if (rows < 12) return
        val a = IntArray(rows)
        for (i in 0 until rows) a[i] = f.lum(col, y0 + i)
        strip = a; srows = rows; scol = col; cs = 0
        ui.postDelayed({ if (strip != null && cs == 0) cs = 2 }, 200)
    }

    private fun finish(f: Frame) {
        val a = strip ?: return
        val col = scol.coerceIn(0, f.w - 1)
        val y0 = (f.h * 0.32f).toInt()
        var bd = 0
        var bs = Int.MAX_VALUE
        for (dyy in -16..16) {
            var sad = 0; var n = 0; var i = 4
            while (i < srows - 4) {
                val yb = y0 + i + dyy
                if (yb in 0 until f.h) { sad += abs(a[i] - f.lum(col, yb)); n++ }
                i += 2
            }
            if (n > srows / 3 && sad / n < bs) { bs = sad / n; bd = dyy }
        }
        cs = 0; strip = null
        if (abs(bd) < 2 || bs > 42) { banner("CAL X"); return }
        val px = (abs(bd).toFloat() * SCALE) / 24f
        if (px < 0.4f || px > 14f) { banner("CAL X"); return }
        cfg.pxPerDp = px
        banner("CAL OK")
    }

    override fun boost() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (p in packageManager.getInstalledPackages(0)) am.killBackgroundProcesses(p.packageName)
        } catch (_: Throwable) {}
        try { cacheDir.deleteRecursively() } catch (_: Throwable) {}
        banner("BOOST OK")
    }

    override fun flyNow() = macro.fly { banner("FLY") }
    override fun ghostNow() = macro.ghostOnce()

    override fun redeem() = bank.redeem("")
    override fun codes() = bank.all()
    override fun addCode(c: String) = bank.add(c)
    override fun removeCode(c: String) = bank.remove(c)

    override fun redeemCode(c: String) {
        bank.redeem(c); banner("CODE")
    }

    override fun setDock(k: String, on: Boolean) {
        cfg.setDock(k, on)
        if (!on) when (k) {
            "freeze" -> { cfg.freeze = false; macro.setFreeze(false) }
            "ghost" -> { cfg.ghost = false; macro.setGhost(false) }
            "esp" -> { cfg.esp = false; esp.reset(); espView.clear() }
            "gems" -> { cfg.gemsOn = false; refreshGems() }
        }
        dock()
    }

    override fun dockOn(k: String) = cfg.dockOn(k)

    override fun refreshEsp() { if (!cfg.esp) { esp.reset(); espView.clear() } }

    override fun refreshDot() {
        dot.setRadius(cfg.dotSize.toFloat())
        val ex = dot.parent != null
        if (cfg.dot && !ex) add(dot)
        if (!cfg.dot && ex) try { wm.removeView(dot) } catch (_: Throwable) {}
    }

    override fun refreshGems() {
        val ex = gems.view()
        if (!cfg.gemsOn) {
            if (ex != null) try { wm.removeView(ex) } catch (_: Throwable) {}
            return
        }
        gems.set(cfg.gems)
        if (ex == null) {
            val v = gems.build()
            gems.set(cfg.gems)
            val l = overlay(false).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = Ui.dp(this@SamPanelService, 58f)
            }
            try { wm.addView(v, l) } catch (_: Throwable) {}
        }
    }

    override fun setLang(l: Lang) {
        cfg.lang = l
        closePanel()
        ui.postDelayed({ panel() }, 60)
    }

    override fun status() = when {
        !AimAssistService.ready -> T.s("st_noacc", cfg.lang)
        reader == null -> T.s("st_nocap", cfg.lang)
        else -> T.s("st_ready", cfg.lang)
    }

    private fun note(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CH, "SAM", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false); ch.enableVibration(false); ch.setSound(null, null)
            nm.createNotificationChannel(ch)
        }
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("SAM").setContentText(T.s("on", cfg.lang))
            .setPriority(NotificationCompat.PRIORITY_LOW).setOngoing(true).build()
    }

    override fun onDestroy() {
        macro.stopAll(); closePanel(); root.detach()
        for (v in listOfNotNull(dock, bannerV, gems.view(), espView, dot)) {
            try { wm.removeView(v) } catch (_: Throwable) {}
        }
        dock = null; bannerV = null
        release(); th?.quitSafely()
        super.onDestroy()
    }

    companion object {
        const val SCALE = 4
        private const val NID = 1404
        private const val CH = "sam"
    }
}
