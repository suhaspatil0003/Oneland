package com.suhas.dotisland.overlay

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Notification access is opt-in in Android Settings. Only title and short text are forwarded. */
class DotIslandNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        sendBroadcast(android.content.Intent(DotIslandAccessibilityService.ACTION_NOTIFICATION_UPDATE).apply {
            setPackage(packageName)
            putExtra(DotIslandAccessibilityService.EXTRA_TITLE, title.ifBlank { "Notification" })
            putExtra(DotIslandAccessibilityService.EXTRA_DETAIL, text)
        })
    }
}
