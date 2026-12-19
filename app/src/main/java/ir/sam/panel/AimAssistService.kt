package ir.sam.panel

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class AimAssistService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private val q = ArrayDeque<GestureDescription>()
    private var busy = false

    override fun onServiceConnected() {
        instance = this
        val i = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_DEFAULT
            notificationTimeout = 80
        }
        .this.servicelnfo=i(AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES)
        try { setServiceInfo(i) } catch (_: Throwable) {}
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    private fun push(g: GestureDescription) {
        main.post {
            if (q.size > 14) q.removeFirst()
            q.addLast(g); pump()
        }
    }

    private fun pump() {
        if (busy) return
        val g = q.removeFirstOrNull() ?: return
        busy = true
        try {
            dispatchGesture(g, object : GestureResultCallback() {
                override fun onCompleted(d: GestureDescription?) { busy = false; pump() }
                override fun onCancelled(d: GestureDescription?) { busy = false; pump() }
            }, main)
        } catch (_: Throwable) { busy = false; main.postDelayed({ pump() }, 20) }
    }

    companion object {
        @Volatile var instance: AimAssistService? = null
            private set
        val ready: Boolean get() = instance != null

        private fun c(v: Float, lo: Float, hi: Float) = v.coerceIn(lo, hi)

        fun swipe(x: Float, y: Float, dx: Float, dy: Float, ms: Long): Boolean {
            val s = instance ?: return false
            val dm = s.resources.displayMetrics
            val sx = c(x, 8f, dm.widthPixels - 8f)
            val sy = c(y, 8f, dm.heightPixels - 8f)
            val ex = c(x + dx, 8f, dm.widthPixels - 8f)
            val ey = c(y + dy, 8f, dm.heightPixels - 8f)
            if (Math.abs(ex - sx) < 0.6f && Math.abs(ey - sy) < 0.6f) return false
            val p = Path().apply { moveTo(sx, sy); lineTo(ex, ey) }
            s.push(GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0L, ms.coerceIn(24L, 900L)))
                .build())
            return true
        }

        fun tap(x: Float, y: Float, ms: Long = 36) = swipe(x, y, 0.7f, 0.7f, ms)

        fun hold(x: Float, y: Float, ms: Long): Boolean {
            val s = instance ?: return false
            val dm = s.resources.displayMetrics
            val px = c(x, 8f, dm.widthPixels - 8f)
            val py = c(y, 8f, dm.heightPixels - 8f)
            val p = Path().apply { moveTo(px, py); lineTo(px + 0.8f, py + 0.8f) }
            s.push(GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0L, ms.coerceIn(40L, 9000L)))
                .build())
            return true
        }
    }
}
