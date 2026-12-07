package com.macaron.autobook.monitor

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.macaron.autobook.overlay.FloatingBookkeepingService

class PaymentNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString().orEmpty()
        val bigText = extras.getCharSequence("android.bigText")?.toString().orEmpty()

        val fullText = "$title $text $bigText"
        PaymentRuleEngine.parse(pkg, fullText)?.let { parsed ->
            FloatingBookkeepingService.show(
                context = applicationContext,
                amount = parsed.amount,
                type = parsed.type,
                sourceApp = parsed.sourceApp
            )
        }
    }
}
