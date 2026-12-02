package com.fullfocus.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.model.FilteredNotificationItem
import java.util.UUID

class FocusNotificationListenerService : NotificationListenerService() {

    private lateinit var repository: FullFocusRepository

    override fun onCreate() {
        super.onCreate()
        repository = FullFocusRepository.getInstance(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!sbn.isClearable) return // Never silence ongoing system/media notifications

        val pkg = sbn.packageName ?: return
        val state = repository.currentState

        if (!FocusPolicyEngine.shouldFilterNotification(pkg, state)) return

        val extras = sbn.notification?.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (
            extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras?.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString()?.trim().orEmpty()

        val appName = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)

        if (title.isNotEmpty() || text.isNotEmpty()) {
            repository.addFilteredNotification(
                FilteredNotificationItem(
                    id = UUID.randomUUID().toString(),
                    packageName = pkg,
                    appName = appName,
                    title = title.ifEmpty { appName },
                    text = text.ifEmpty { "Nova notificação retida" },
                    timestampMs = sbn.postTime
                )
            )
        }

        // Silence & remove distracting notification from status bar
        runCatching { cancelNotification(sbn.key) }
    }
}
