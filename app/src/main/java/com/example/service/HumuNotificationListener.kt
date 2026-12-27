package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.NotifItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NotificationBridge {
    private val _recent = MutableStateFlow<List<NotifItem>>(emptyList())
    val recent: StateFlow<List<NotifItem>> = _recent.asStateFlow()

    var onIncoming: ((NotifItem) -> Unit)? = null

    fun push(item: NotifItem) {
        val current = _recent.value.filterNot { it.key == item.key }
        _recent.value = (listOf(item) + current).take(30)
        onIncoming?.invoke(item)
    }

    fun clear() {
        _recent.value = emptyList()
    }
}

class HumuNotificationListener : NotificationListenerService() {

    private val watchedApps = setOf(
        "com.whatsapp",
        "com.facebook.orca",
        "com.google.android.apps.messaging",
        "org.telegram.messenger",
        "com.imo.android.imoim"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val status = sbn ?: return
        if (status.packageName == packageName) return
        val extras = status.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(status.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(status.packageName)

        if (status.packageName in watchedApps || status.notification.category == Notification.CATEGORY_MESSAGE ||
            status.notification.category == Notification.CATEGORY_CALL
        ) {
            NotificationBridge.push(
                NotifItem(
                    key = status.key,
                    packageName = status.packageName,
                    appName = appLabel,
                    sender = title.ifBlank { appLabel },
                    text = text,
                    timestamp = status.postTime
                )
            )
        }
    }
}
