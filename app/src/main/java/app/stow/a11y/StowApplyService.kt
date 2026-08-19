package app.stow.a11y

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class StowApplyService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* no-op in this task */ }

    override fun onInterrupt() {}
}
