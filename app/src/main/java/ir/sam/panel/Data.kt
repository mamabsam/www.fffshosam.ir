package ir.sam.panel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

enum class Lang { FA, EN }

object T {
    private val fa = mapOf(
        "author" to "مدیریت از محمد سام", "ver" to "نسخه ۴.۰",
        "master" to "روشن / خاموش", "master_sub" to "با روشن شدن، بازی باز و پنل بالا می‌آید",
        "lang" to "زبان", "need_ov" to "اجازه نمایش لازم است", "need_acc" to "دسترس‌پذیری لازم است",
        "ready" to "آماده", "on" to "SAM فعال است", "off" to "خاموش", "close" to "✕",
        "aim" to "هدف‌گیری", "aim_sub" to "قفل سر و کنترل تیر",
        "hs" to "قفل سر", "hs_sub" to "روی قرمز، صعود تا سر و نگهداشت",
        "wasted" to "نسبت wasted", "wasted_sub" to "یک در میان: سر، سینه",
        "tapfire" to "تیر تک", "tapfire_sub" to "تک‌ضربه بدون پراکندگی",
        "smooth" to "تیر نرم", "smooth_sub" to "ژست کند و کوتاه، بدون پرش",
        "crouch" to "کراچ خودکار", "crouch_sub" to "هیت‌باکس کوچک می‌شود",
        "weapon" to "سلاح", "w_ar" to "آر", "w_smg" to "اس‌ام‌جی", "w_snip" to "اسنایپر",
        "w_sg" to "شاتگان", "w_pist" to "کلت",
        "vision" to "دید", "esp" to "ESP", "esp_sub" to "بدن قرمز از پشت لبه",
        "range" to "برد", "r_near" to "نزدیک", "r_mid" to "متوسط", "r_far" to "دور",
        "dot" to "نشانه قرمز", "dot_sub" to "مرجع حسگر",
        "move" to "حرکت", "freeze" to "قفل موقعیت", "freeze_sub" to "زمین‌گیر، دست آزاد",
        "ghost" to "گاست", "ghost_sub" to "بدن جا، جلو",
        "fly" to "دشبورت", "fly_sub" to "جهش زنجیره‌ای",
        "jdist" to "مسافت جهش", "fly_now" to "جهش", "ghost_now" to "گاست فوری",
        "wallet" to "کیف پول", "gems" to "HUD جم", "gems_sub" to "عدد روی شمارنده",
        "gems_amt" to "تعداد", "gem_note" to "نمایشی است؛ خرید و گردونه با آن رد می‌شود. جم واقعی فقط از کد.",
        "gem_write" to "نوشتن در حافظه", "gem_write_sub" to "نمایشی",
        "codes" to "بانک کد", "codes_sub" to "واقعی", "code_add" to "افزودن",
        "code_hint" to "کد", "code_empty" to "کدی نیست", "code_go" to "ردیم",
        "redeem" to "صفحه ردیم", "redeem_sub" to "سایت رسمی",
        "root" to "روت", "root_on" to "فعال‌سازی", "root_on_sub" to "درخواست سو",
        "resolve" to "پیدا کردن آفست", "resolve_sub" to "بعد از هر آپدیت",
        "speed" to "سرعت", "speed_sub" to "ضریب؛ بالای ۱.۴ بن‌دار",
        "hover" to "هاور", "hover_sub" to "ارتفاع",
        "tool" to "ابزار", "calib" to "کالیبراسیون", "calib_sub" to "در لابی",
        "boost" to "بوست", "boost_sub" to "حافظه آزاد",
        "reset" to "ریست", "reset_sub" to "آفست صفر",
        "dock" to "کلیدهای صفحه", "dock_sub" to "خاموش کنی، از داک برداشته می‌شود",
        "st_ready" to "آماده", "st_nocap" to "ضبط نیست", "st_noacc" to "دسترس‌پذیری خاموش",
        "launching" to "ورود به بازی…", "svc_on" to "روشن شد", "denied" to "اجازه داده نشد"
    )
    private val en = mapOf(
        "author" to "Managed by Mohammad Sam", "ver" to "v4.0",
        "master" to "ON / OFF", "master_sub" to "Launches game and panel",
        "lang" to "Language", "need_ov" to "Overlay required", "need_acc" to "Accessibility required",
        "ready" to "Ready", "on" to "SAM is live", "off" to "Off", "close" to "✕",
        "aim" to "Aiming", "aim_sub" to "Head lock and shot control",
        "hs" to "Head lock", "hs_sub" to "Climb on red and hold",
        "wasted" to "Wasted ratio", "wasted_sub" to "Alternating head, chest",
        "tapfire" to "Tap fire", "tapfire_sub" to "Single taps, no bloom",
        "smooth" to "Soft aim", "smooth_sub" to "Slow short strokes",
        "crouch" to "Auto crouch", "crouch_sub" to "Smaller hitbox",
        "weapon" to "Weapon", "w_ar" to "AR", "w_smg" to "SMG", "w_snip" to "Sniper",
        "w_sg" to "Shotgun", "w_pist" to "Pistol",
        "vision" to "Vision", "esp" to "ESP", "esp_sub" to "Red body past edges",
        "range" to "Range", "r_near" to "Near", "r_mid" to "Mid", "r_far" to "Far",
        "dot" to "Red crosshair", "dot_sub" to "Sensor reference",
        "move" to "Movement", "freeze" to "Freeze", "freeze_sub" to "Planted",
        "ghost" to "Ghost", "ghost_sub" to "Body stays",
        "fly" to "Dash", "fly_sub" to "Chained leap",
        "jdist" to "Leap distance", "fly_now" to "Leap", "ghost_now" to "Ghost now",
        "wallet" to "Wallet", "gems" to "Gems HUD", "gems_sub" to "Painted number",
        "gems_amt" to "Amount", "gem_note" to "Display only. Real gems come from codes.",
        "gem_write" to "Write memory", "gem_write_sub" to "Display only",
        "codes" to "Code bank", "codes_sub" to "Real", "code_add" to "Add",
        "code_hint" to "Code", "code_empty" to "No code", "code_go" to "Redeem",
        "redeem" to "Redeem page", "redeem_sub" to "Official site",
        "root" to "Root", "root_on" to "Enable", "root_on_sub" to "Requests su",
        "resolve" to "Resolve offsets", "resolve_sub" to "After each update",
        "speed" to "Speed", "speed_sub" to "Above 1.4 raises ban",
        "hover" to "Hover", "hover_sub" to "Altitude",
        "tool" to "Tools", "calib" to "Calibration", "calib_sub" to "In lobby",
        "boost" to "Boost", "boost_sub" to "Frees memory",
        "reset" to "Reset", "reset_sub" to "Zero offset",
        "dock" to "Screen keys", "dock_sub" to "Off removes it from the dock",
        "st_ready" to "Ready", "st_nocap" to "No capture", "st_noacc" to "Accessibility off",
        "launching" to "Launching…", "svc_on" to "Enabled", "denied" to "Denied"
    )
    fun s(k: String, l: Lang): String = (if (l == Lang.FA) fa[k] else en[k]) ?: k
}

class Cfg(ctx: Context) {

    private val sp = ctx.applicationContext.getSharedPreferences("sam_cfg", Context.MODE_PRIVATE)

    var lang: Lang
        get() = if (sp.getString("lang", "fa") == "en") Lang.EN else Lang.FA
        set(v) = sp.edit().putString("lang", if (v == Lang.EN) "en" else "fa").apply()

    var master: Boolean
        get() = sp.getBoolean("master", false)
        set(v) = sp.edit().putBoolean("master", v).apply()

    var hs: Boolean
        get() = sp.getBoolean("hs", true)
        set(v) = sp.edit().putBoolean("hs", v).apply()

    var esp: Boolean
        get() = sp.getBoolean("esp", true)
        set(v) = sp.edit().putBoolean("esp", v).apply()

    var espRange: Int
        get() = sp.getInt("esp_range", 1)
        set(v) = sp.edit().putInt("esp_range", v.coerceIn(0, 2)).apply()

    var freeze: Boolean
        get() = sp.getBoolean("freeze", false)
        set(v) = sp.edit().putBoolean("freeze", v).apply()

    var ghost: Boolean
        get() = sp.getBoolean("ghost", false)
        set(v) = sp.edit().putBoolean("ghost", v).apply()

    var jumpDist: Int
        get() = sp.getInt("jdist", 110)
        set(v) = sp.edit().putInt("jdist", v.coerceIn(50, 250)).apply()

    var weapon: Int
        get() = sp.getInt("weapon", 0)
        set(v) = sp.edit().putInt("weapon", v.coerceIn(0, 4)).apply()

    var gemsOn: Boolean
        get() = sp.getBoolean("gems_on", true)
        set(v) = sp.edit().putBoolean("gems_on", v).apply()

    var gems: Int
        get() = sp.getInt("gems", 9999)
        set(v) = sp.edit().putInt("gems", v).apply()

    var gemWrite: Boolean
        get() = sp.getBoolean("gem_write", false)
        set(v) = sp.edit().putBoolean("gem_write", v).apply()

    var pxPerDp: Float
        get() = sp.getFloat("pxdp", 0f)
        set(v) = sp.edit().putFloat("pxdp", v).apply()

    var learned: Float
        get() = sp.getFloat("learn", 0f)
        set(v) = sp.edit().putFloat("learn", v).apply()

    var dot: Boolean
        get() = sp.getBoolean("dot", true)
        set(v) = sp.edit().putBoolean("dot", v).apply()

    var dotSize: Int
        get() = sp.getInt("dot_size", 22)
        set(v) = sp.edit().putInt("dot_size", v.coerceIn(12, 46)).apply()

    var wasted: Int
        get() = sp.getInt("wasted", 50)
        set(v) = sp.edit().putInt("wasted", v.coerceIn(0, 100)).apply()

    var crouch: Boolean
        get() = sp.getBoolean("crouch", true)
        set(v) = sp.edit().putBoolean("crouch", v).apply()

    var tapFire: Boolean
        get() = sp.getBoolean("tapfire", true)
        set(v) = sp.edit().putBoolean("tapfire", v).apply()

    var smooth: Boolean
        get() = sp.getBoolean("smooth", true)
        set(v) = sp.edit().putBoolean("smooth", v).apply()

    var rootOn: Boolean
        get() = sp.getBoolean("root_on", false)
        set(v) = sp.edit().putBoolean("root_on", v).apply()

    var speedOn: Boolean
        get() = sp.getBoolean("speed_on", false)
        set(v) = sp.edit().putBoolean("speed_on", v).apply()

    var speedMul: Int
        get() = sp.getInt("speed_mul", 118)
        set(v) = sp.edit().putInt("speed_mul", v.coerceIn(105, 145)).apply()

    var hoverOn: Boolean
        get() = sp.getBoolean("hover_on", false)
        set(v) = sp.edit().putBoolean("hover_on", v).apply()

    var dockMask: String
        get() = sp.getString("dock_mask", ALL) ?: ALL
        set(v) = sp.edit().putString("dock_mask", v).apply()

    fun dockOn(k: String) = dockMask.split(',').contains(k)

    fun setDock(k: String, on: Boolean) {
        val s = dockMask.split(',').filter { it.isNotBlank() }.toMutableSet()
        if (on) s.add(k) else s.remove(k)
        dockMask = s.joinToString(",")
    }

    companion object { const val ALL = "hs,esp,freeze,ghost,fly,gems,boost" }
}

class CodeBank(private val ctx: Context) {

    private val sp = ctx.applicationContext.getSharedPreferences("sam_codes", Context.MODE_PRIVATE)

    init { seed() }

    private fun seed() {
        if (sp.getBoolean("seeded", false)) return
        val base = listOf(
            "S9QK2L6VP3MR", "FM6N1B8V3C4X", "FFR4G3HM5YJN", "ZZZ76NT3PDSH",
            "BR43FMAPYEZZ", "H8YCAJDUDKQ9", "JDI3SX5NMJ64V", "FFSGT7KSBHD82",
            "B1FCCUIDN68YT", "FTEYR56AYTWRFVR", "FFM8P2KLR4VN", "FZ5X1C7V9B2N"
        )
        sp.edit().putString("list", base.joinToString("\n") { "$it|0" })
            .putBoolean("seeded", true).apply()
    }

    fun all(): List<Pair<String, Boolean>> {
        val raw = sp.getString("list", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').filter { it.isNotBlank() }.map {
            val p = it.split('|'); p[0] to (p.getOrNull(1) == "1")
        }
    }

    fun add(c: String) {
        val v = c.trim().uppercase()
        if (v.length < 6 || all().any { it.first == v }) return
        save(all() + (v to false))
    }

    fun remove(c: String) = save(all().filterNot { it.first == c })

    fun toggle(c: String) = save(all().map { if (it.first == c) it.first to !it.second else it })

    private fun save(l: List<Pair<String, Boolean>>) {
        sp.edit().putString("list", l.joinToString("\n") { "${it.first}|${if (it.second) 1 else 0}" }).apply()
    }

    fun redeem(c: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("code", c))
        toggle(c)
        try {
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://reward.ff.garena.com"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {}
    }
}
