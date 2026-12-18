package ir.sam.panel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class Frame(val buf: ByteBuffer, val w: Int, val h: Int, val stride: Int) {
    fun red(x: Int, y: Int): Boolean {
        if (x < 0 || y < 0 || x >= w || y >= h) return false
        val i = y * stride + x * 4
        if (i < 0 || i + 2 >= buf.limit()) return false
        val r = buf.get(i).toInt() and 0xFF
        if (r < 128) return false
        val g = buf.get(i + 1).toInt() and 0xFF
        if (r < (g * 1.45f).toInt()) return false
        val b = buf.get(i + 2).toInt() and 0xFF
        return r >= (b * 1.45f).toInt()
    }
    fun lum(x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= w || y >= h) return 0
        val i = y * stride + x * 4
        if (i < 0 || i + 2 >= buf.limit()) return 0
        val r = buf.get(i).toInt() and 0xFF
        val g = buf.get(i + 1).toInt() and 0xFF
        val b = buf.get(i + 2).toInt() and 0xFF
        return (r * 77 + g * 151 + b * 28) shr 8
    }
}

class HeadLock(private val ctx: Context, private val cfg: Cfg) {

    private enum class S { IDLE, SEEK, LOCK }
    private var st = S.IDLE
    private var streak = 0
    private var vote = 0
    private var duty = 0
    private var climbed = 0f
    private var lastFire = 0L
    private var lockAt = 0L
    private var lastPulse = 0L
    private var lastRed = false
    private var misses = 0

    var onStatus: ((String) -> Unit)? = null
    private val density get() = ctx.resources.displayMetrics.density

    private fun pxPerDp() = cfg.pxPerDp.takeIf { it in 0.4f..14f } ?: density

    private fun baseDp() = when (cfg.weapon) {
        1 -> 9f; 2 -> 16f; 3 -> 7f; 4 -> 10f; else -> 12f
    }

    private fun off() = (baseDp() * pxPerDp() * if (cfg.smooth) 0.88f else 1f).coerceIn(5f, 140f)
    private fun dur(ms: Long) = if (cfg.smooth) (ms * 1.55f).toLong() else ms

    private fun aim(): Pair<Float, Float> {
        val dm = ctx.resources.displayMetrics
        return Pair(dm.widthPixels * 0.80f, dm.heightPixels * 0.56f)
    }

    private fun baseline(): Int {
        val r = cfg.dotSize.toFloat() / SamPanelService.SCALE
        return max(4, (3.1416f * r * r).toInt())
    }

    fun reset() { st = S.IDLE; streak = 0; vote = 0; climbed = 0f; misses = 0 }

    fun onFrame(f: Frame, now: Long) {
        if (!cfg.hs) { st = S.IDLE; return }
        if (!AimAssistService.ready) return

        val cx = f.w / 2
        val cy = (f.h * 0.50f).toInt()
        val rx = max(4, (f.w * 0.075f).toInt())
        val ry = max(4, (f.h * 0.065f).toInt())

        val hits = area(f, cx, cy, rx, ry)
        val b = baseline()
        val red = hits >= (b * 1.7f).toInt() && hits < b * 22 && column(f, cx, cy, ry)

        val wasRed = lastRed
        lastRed = red
        if (red) { streak++; vote = min(3, vote + 1) } else { streak = 0; vote = max(0, vote - 1) }

        if (now - lastFire < COOLDOWN) return

        if (st == S.IDLE && !wasRed && red && streak >= 2 && vote >= 2) {
            if (wantsHead()) seek(now) else chest(now)
            return
        }

        when (st) {
            S.SEEK -> if (red) step(now) else settle(now)
            S.LOCK -> {
                if (now - lockAt > HOLD) { st = S.IDLE; return }
                if (red) { lastPulse = now; misses = 0 } else misses++
                if (misses >= 2 && now - lastPulse > RELEASE) { st = S.IDLE; return }
                if (red && now - lastPulse > gap()) pulse(now)
            }
            S.IDLE -> Unit
        }
    }

    private fun column(f: Frame, cx: Int, cy: Int, ry: Int): Boolean {
        var up = 0; var down = 0
        val span = (ry * 1.7f).toInt()
        var d = 2
        while (d <= span) {
            if (f.red(cx, cy - d)) up++
            if (f.red(cx, cy + d)) down++
            d++
        }
        return up >= 2 && down >= 2
    }

    private fun area(f: Frame, cx: Int, cy: Int, rx: Int, ry: Int): Int {
        var h = 0
        var y = cy - ry
        while (y <= cy + ry) {
            var x = cx - rx
            while (x <= cx + rx) { if (f.red(x, y)) h++; x++ }
            y++
        }
        return h
    }

    /** Deterministic duty: exactly `wasted` out of every 100 engagements. */
    private fun wantsHead(): Boolean {
        val r = cfg.wasted
        if (r <= 0) return false
        if (r >= 100) return true
        duty = (duty + 1) % 100
        return duty < r
    }

    private fun gap() = if (cfg.tapFire) TAP else PULSE

    private fun chest(now: Long) {
        val (ax, ay) = aim()
        AimAssistService.swipe(ax, ay, 0f, -off() * 0.5f, dur(50))
        lastFire = now; st = S.LOCK; lockAt = now; lastPulse = now
        onStatus?.invoke("C2H")
    }

    private fun seek(now: Long) {
        st = S.SEEK; climbed = 0f; misses = 0; lastFire = now
        onStatus?.invoke("SEEK")
        if (cfg.learned > 3f) {
            val j = (cfg.learned * 0.72f).coerceAtMost(off() * 1.5f)
            val (ax, ay) = aim()
            AimAssistService.swipe(ax, ay, 0f, -j, dur(44))
            climbed = j
        }
    }

    private fun step(now: Long) {
        val o = off()
        val inc = (o * 0.22f).coerceAtLeast(2.4f)
        if (climbed >= o * 1.8f) { lock(now); return }
        val (ax, ay) = aim()
        AimAssistService.swipe(ax, ay, 0f, -inc, dur(28))
        climbed += inc; lastFire = now
    }

    private fun settle(now: Long) {
        val back = climbed * 0.24f
        val (ax, ay) = aim()
        if (back > 1.2f) AimAssistService.swipe(ax, ay, 0f, back, dur(32))
        climbed -= back
        lock(now)
    }

    private fun lock(now: Long) {
        st = S.LOCK; lockAt = now; lastPulse = now; lastFire = now; misses = 0
        if (climbed in 3f..240f) {
            val old = cfg.learned
            cfg.learned = if (old <= 0f) climbed else old * 0.62f + climbed * 0.38f
        }
        if (cfg.crouch) {
            val dm = ctx.resources.displayMetrics
            AimAssistService.tap(dm.widthPixels * 0.72f, dm.heightPixels * 0.86f, 36)
        }
        onStatus?.invoke("LOCK")
    }

    private fun pulse(now: Long) {
        val (ax, ay) = aim()
        AimAssistService.swipe(ax, ay, 0f, -off() * 0.08f, dur(24))
        lastPulse = now; lastFire = now
    }

    companion object {
        private const val COOLDOWN = 96L
        private const val PULSE = 128L
        private const val TAP = 250L
        private const val RELEASE = 360L
        private const val HOLD = 1700L
    }
}

data class Blip(val x: Float, val y: Float, val w: Float, val h: Float, val weight: Int)

class EspEngine {

    private var stamp = IntArray(0)
    private var gen = 0
    private val stack = IntArray(4096)
    private var minH = 6
    private var step = 2
    private var pa: List<Blip> = emptyList()
    private var pb: List<Blip> = emptyList()

    fun configure(range: Int, w: Int) {
        step = if (w > 900) 3 else 2
        minH = when (range) {
            0 -> (w * 0.055f).toInt().coerceAtLeast(7)
            2 -> (w * 0.011f).toInt().coerceAtLeast(4)
            else -> (w * 0.024f).toInt().coerceAtLeast(5)
        }
    }

    fun reset() { pa = emptyList(); pb = emptyList() }

    fun scan(f: Frame, scale: Float): List<Blip> {
        val raw = detect(f, scale)
        val ok = ArrayList<Blip>(4)
        for (b in raw) if (near(b, pa) && near(b, pb)) ok.add(b)
        pb = pa; pa = raw
        return ok
    }

    private fun near(b: Blip, l: List<Blip>): Boolean {
        for (o in l) if (abs(o.x - b.x) < b.w.coerceAtLeast(18f) && abs(o.y - b.y) < b.h.coerceAtLeast(22f)) return true
        return false
    }

    private fun detect(f: Frame, scale: Float): List<Blip> {
        val n = f.w * f.h
        if (stamp.size != n) { stamp = IntArray(n); gen = 0 }
        gen++
        val out = ArrayList<Blip>(8)
        val cx = f.w / 2
        val cy = (f.h * 0.5f).toInt()
        val gx = (f.w * 0.075f).toInt()
        val gy = (f.h * 0.065f).toInt()

        var y = 0
        while (y < f.h) {
            var x = 0
            while (x < f.w) {
                val i = y * f.w + x
                if (stamp[i] != gen && f.red(x, y)) {
                    val r = grow(f, x, y, i)
                    if (r != null) {
                        val bw = r[2] - r[0] + 1
                        val bh = r[3] - r[1] + 1
                        val a = r[4]
                        val tall = bh.toFloat() / bw.toFloat()
                        val onCross = abs((r[0] + r[2]) / 2 - cx) < gx && abs((r[1] + r[3]) / 2 - cy) < gy
                        val solid = a.toFloat() / (bw * bh).toFloat()
                        val tag = bh <= 9 && bw <= 26 && solid > 0.34f
                        val body = bh >= minH && bw >= 3 && tall in 1.05f..6.5f && solid > 0.18f
                        if (a >= 7 && !onCross && (tag || body) && bw <= f.w * 0.35f &&
                            (tag || run(f, r[0], r[1], r[2], r[3]))
                        ) out.add(Blip((r[0] + r[2]) * 0.5f * scale, (r[1] + r[3]) * 0.5f * scale,
                            bw * scale, bh * scale, a))
                    }
                }
                x += step
            }
            y += step
        }
        if (out.size <= 8) return out
        out.sortByDescending { it.weight }
        return out.subList(0, 8)
    }

    private fun run(f: Frame, minX: Int, minY: Int, maxX: Int, maxY: Int): Boolean {
        val col = (minX + maxX) / 2
        val h = maxY - minY + 1
        if (h < 4) return true
        var red = 0
        var y = minY
        while (y <= maxY) { if (f.red(col, y)) red++; y++ }
        return red >= (h * 0.4f).toInt()
    }

    private fun grow(f: Frame, sx: Int, sy: Int, si: Int): IntArray? {
        var sp = 0
        stack[sp++] = si
        stamp[si] = gen
        var minX = sx; var maxX = sx; var minY = sy; var maxY = sy
        var a = 0
        while (sp > 0) {
            val cur = stack[--sp]
            val px = cur % f.w
            val py = cur / f.w
            a++
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            if (a > 2600 || sp > stack.size - 8) break
            var d = 0
            while (d < 4) {
                val nx = px + if (d == 0) -step else if (d == 1) step else 0
                val ny = py + if (d == 2) -step else if (d == 3) step else 0
                if (nx >= 0 && ny >= 0 && nx < f.w && ny < f.h) {
                    val ni = ny * f.w + nx
                    if (stamp[ni] != gen && f.red(nx, ny)) {
                        stamp[ni] = gen
                        if (sp < stack.size) stack[sp++] = ni
                    }
                }
                d++
            }
        }
        if (a < 5) return null
        return intArrayOf(minX, minY, maxX, maxY, a)
    }
}

class MacroEngine(private val ctx: Context, private val cfg: Cfg) {

    private val ui = Handler(Looper.getMainLooper())
    private var fz: Runnable? = null
    private var gh: Runnable? = null
    private val dm: DisplayMetrics get() = ctx.resources.displayMetrics
    private fun dp(v: Float) = (v * dm.density).toInt().toFloat()

    private fun sx() = dm.widthPixels * 0.14f
    private fun sy() = dm.heightPixels * 0.80f
    private fun jx() = dm.widthPixels * 0.87f
    private fun jy() = dm.heightPixels * 0.77f
    private fun cx() = dm.widthPixels * 0.72f
    private fun cy() = dm.heightPixels * 0.86f

    fun fly(done: (() -> Unit)? = null) {
        if (!AimAssistService.ready) { done?.invoke(); return }
        val steps = min(60, (cfg.jumpDist.coerceIn(50, 250) / 4).coerceAtLeast(8))
        AimAssistService.tap(jx(), jy(), 40)
        for (i in 0 until steps) {
            ui.postDelayed({ AimAssistService.swipe(sx(), sy(), 0f, -dp(34f), 34) }, 60L + i * 42L)
        }
        ui.postDelayed({
            AimAssistService.tap(jx(), jy(), 45)
            AimAssistService.swipe(sx(), sy(), 0f, -dp(150f), 120)
        }, 60L + steps * 42L + 30L)
        ui.postDelayed({ done?.invoke() }, 60L + steps * 42L + 240L)
    }

    fun ghostOnce() {
        if (!AimAssistService.ready) return
        AimAssistService.hold(sx(), sy(), 120)
        AimAssistService.tap(cx(), cy(), 40)
        ui.postDelayed({ AimAssistService.tap(jx(), jy(), 40) }, 90)
        ui.postDelayed({ AimAssistService.tap(cx(), cy(), 40) }, 180)
    }

    fun setGhost(on: Boolean) {
        gh?.let { ui.removeCallbacks(it) }; gh = null
        if (!on) return
        val r = object : Runnable { override fun run() { ghostOnce(); ui.postDelayed(this, 2600) } }
        gh = r; ui.postDelayed(r, 400)
    }

    fun setFreeze(on: Boolean) {
        fz?.let { ui.removeCallbacks(it) }; fz = null
        if (!on) return
        val r = object : Runnable {
            override fun run() { AimAssistService.hold(sx(), sy(), 900); ui.postDelayed(this, 820) }
        }
        fz = r; ui.postDelayed(r, 120)
    }

    fun stopAll() { setFreeze(false); setGhost(false) }
}
