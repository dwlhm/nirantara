package com.velocity.launcher.data

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class LauncherNotificationListenerService : NotificationListenerService() {

    /**
     * Materialized models keyed by notification key. Reading a notification's extras means
     * unparcelling its bundle, so only the notification an event actually reports is rebuilt; every
     * other active notification is reused from here.
     */
    private val modelCache = mutableMapOf<String, AppNotificationModel>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        serviceRef = WeakReference(this)
        updateAllActiveNotifications(null)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (serviceRef?.get() === this) {
            serviceRef = null
        }
        modelCache.clear()
        _activeNotifications.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        updateAllActiveNotifications(sbn.key)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn == null) return
        updateAllActiveNotifications(sbn.key)
    }

    /**
     * Republishes the grouped notification state, rebuilding only [changedKey] when the event came
     * from a single notification. When the resulting state equals the published one nothing is
     * emitted at all, so an event that changes nothing costs no recomposition.
     */
    private fun updateAllActiveNotifications(changedKey: String?) {
        try {
            val sbns = activeNotifications ?: emptyArray()
            val liveKeys = HashSet<String>(sbns.size)
            val models = ArrayList<AppNotificationModel>(sbns.size)
            for (sbn in sbns) {
                liveKeys.add(sbn.key)
                val cached = if (sbn.key == changedKey) null else modelCache[sbn.key]
                val model = cached ?: sbnToModel(sbn)?.also { modelCache[sbn.key] = it }
                if (model != null) {
                    models.add(model)
                }
            }
            modelCache.keys.retainAll(liveKeys)

            val grouped = models.groupBy { it.packageName }
            if (grouped != _activeNotifications.value) {
                _activeNotifications.value = grouped
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    private fun sbnToModel(sbn: StatusBarNotification): AppNotificationModel? {
        return try {
            val notification = sbn.notification ?: return null
            val extras = notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
                ?: ""
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: ""

            if (title.isBlank() && text.isBlank()) {
                return null
            }

            AppNotificationModel(
                key = sbn.key,
                packageName = sbn.packageName,
                title = title,
                text = text,
                postTime = sbn.postTime,
                isClearable = sbn.isClearable
            )
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private val _activeNotifications = MutableStateFlow<Map<String, List<AppNotificationModel>>>(emptyMap())
        val activeNotifications: StateFlow<Map<String, List<AppNotificationModel>>> = _activeNotifications.asStateFlow()

        /**
         * Weak because the framework does not guarantee [onListenerDisconnected] on process
         * teardown; a strong static reference would pin the Service past its own lifetime.
         */
        private var serviceRef: WeakReference<LauncherNotificationListenerService>? = null

        fun isNotificationAccessGranted(context: Context): Boolean {
            val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
            return enabledPackages.contains(context.packageName)
        }

        fun openNotificationAccessSettings(context: Context) {
            try {
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                // Ignore
            }
        }
    }
}
