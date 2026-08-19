package app.stow.a11y

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import app.stow.apply.ApplyQueue
import app.stow.apply.ApplySession
import app.stow.apply.MustangProfile

class StowApplyService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val q = queue ?: return
        val pkg = rootInActiveWindow?.packageName?.toString() ?: return
        if (pkg == MustangProfile.LAUNCHER) return
        if (pkg == packageName) return
        if (pkg == "com.android.systemui") return
        if ("inputmethod" in pkg) return
        q.cancelled = true
    }

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    companion object {
        @Volatile
        var instance: StowApplyService? = null

        @Volatile
        var session: ApplySession? = null

        @Volatile
        var queue: ApplyQueue? = null
    }
}
