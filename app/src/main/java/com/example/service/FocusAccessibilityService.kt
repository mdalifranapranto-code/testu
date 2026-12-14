package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.FocusGuardApplication
import com.example.data.repository.AccessDecision
import com.example.system.AppLauncherHelper
import com.example.system.EssentialAppsCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var lastHandledPackage: String? = null

    @Volatile
    private var lastHandledAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        currentForegroundPackage = pkg

        if (EssentialAppsCatalog.isHardProtected(this, pkg)) return

        val now = System.currentTimeMillis()
        if (pkg == lastHandledPackage && (now - lastHandledAtMs) < 900L) {
            return
        }
        lastHandledPackage = pkg
        lastHandledAtMs = now

        val app = application as? FocusGuardApplication ?: return
        serviceScope.launch {
            when (val decision = app.repository.evaluateAppAccess(pkg, now)) {
                is AccessDecision.Allow -> Unit

                is AccessDecision.AllowActive,
                is AccessDecision.AllowEmergency -> {
                    SessionMonitorService.start(this@FocusAccessibilityService)
                }

                is AccessDecision.SelectDuration -> {
                    AppLauncherHelper.openGuardTimerScreen(
                        context = this@FocusAccessibilityService,
                        packageName = pkg,
                        appName = decision.appName
                    )
                }

                is AccessDecision.BreakRequired -> {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    AppLauncherHelper.openGuardBreakScreen(
                        context = this@FocusAccessibilityService,
                        packageName = pkg,
                        appName = decision.appName,
                        breakEndEpochMs = decision.breakEndEpochMs,
                        expiredJustNow = decision.expiredJustNow
                    )
                    SessionMonitorService.start(this@FocusAccessibilityService)
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        instanceRef = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instanceRef = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<FocusAccessibilityService>? = null

        @Volatile
        var currentForegroundPackage: String? = null
            private set

        fun requestGoHome(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }
}
