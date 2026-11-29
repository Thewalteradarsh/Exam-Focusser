package com.regainclone.focus.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.HeldNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SilentFocusState {
    private val _isSilentFocusActive = MutableStateFlow(false)
    val isSilentFocusActive: StateFlow<Boolean> = _isSilentFocusActive.asStateFlow()

    @Volatile
    var activeSessionTag: String = "Focus"
        private set

    fun setSilentFocus(active: Boolean, tag: String) {
        _isSilentFocusActive.value = active
        if (tag.isNotBlank()) {
            activeSessionTag = tag
        }
    }
}

class SilentFocusNotificationService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val app by lazy { application as RegainApplication }

    @Volatile
    private var blockedPackages: Set<String> = emptySet()

    override fun onListenerConnected() {
        super.onListenerConnected()
        scope.launch {
            app.container.appBlockerRepository.appRules.collect { rules ->
                blockedPackages = rules
                    .filter { it.ruleType != AppRuleType.NONE }
                    .map { it.packageName }
                    .toSet()
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!SilentFocusState.isSilentFocusActive.value) return

        val pkg = sbn.packageName ?: return
        if (pkg == packageName || pkg == "android" || pkg == "com.android.systemui") return

        val notification = sbn.notification ?: return
        val category = notification.category
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            sbn.isOngoing
        ) {
            return
        }

        // Hold notifications from blocked apps, or non-messaging alerts if strict silent mode
        val shouldHold = blockedPackages.contains(pkg) ||
            category == Notification.CATEGORY_SOCIAL ||
            category == Notification.CATEGORY_PROMO ||
            category == Notification.CATEGORY_RECOMMENDATION

        if (!shouldHold) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))

        runCatching { cancelNotification(sbn.key) }

        scope.launch {
            app.container.scheduleRepository.recordHeldNotification(
                HeldNotification(
                    packageName = pkg,
                    appName = appLabel,
                    title = title.ifBlank { appLabel },
                    text = text.ifBlank { "Held during Silent Focus" },
                    timestampMs = System.currentTimeMillis(),
                    sessionTag = SilentFocusState.activeSessionTag
                )
            )
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

