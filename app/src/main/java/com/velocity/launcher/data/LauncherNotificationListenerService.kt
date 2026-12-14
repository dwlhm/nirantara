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
     * Badge verdicts keyed by notification key: the owning app's [Badges.key], or null when the
     * notification carries no visible content. Reading a notification's extras means unparcelling its bundle, so
     * only the notification an event actually reports is re-evaluated; every other active
     * notification is reused from here.
     */
    private val badgeCache = mutableMapOf<String, String?>()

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
        badgeCache.clear()
        _notifiedApps.value = emptySet()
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
     * Republishes the apps ([Badges.key]) that should show a badge, re-evaluating only [changedKey] when
     * the event came from a single notification. When the resulting set equals the published one
     * nothing is emitted at all, so an event that changes nothing costs no recomposition.
     */
    private fun updateAllActiveNotifications(changedKey: String?) {
        try {
            val sbns = activeNotifications ?: emptyArray()
            val liveKeys = HashSet<String>(sbns.size)
            val packages = HashSet<String>()
            for (sbn in sbns) {
                liveKeys.add(sbn.key)
                val badgePackage = if (sbn.key != changedKey && badgeCache.containsKey(sbn.key)) {
                    badgeCache[sbn.key]
                } else {
                    badgePackageOf(sbn).also { badgeCache[sbn.key] = it }
                }
                if (badgePackage != null) {
                    packages.add(badgePackage)
                }
            }
            badgeCache.keys.retainAll(liveKeys)

            if (packages != _notifiedApps.value) {
                _notifiedApps.value = packages
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    /**
     * Returns the app to badge for [sbn] - its package in the profile that posted it - or null when it
     * has neither a title nor a text. Only
     * the presence of content is checked; the content itself is never retained (see
     * docs/backlog/04_notification_preview.md).
     */
    private fun badgePackageOf(sbn: StatusBarNotification): String? {
        return try {
            val extras = sbn.notification?.extras ?: return null
            val hasContent = listOf(
                Notification.EXTRA_TITLE,
                Notification.EXTRA_TITLE_BIG,
                Notification.EXTRA_TEXT,
                Notification.EXTRA_BIG_TEXT
            ).any { !extras.getCharSequence(it).isNullOrBlank() }
            if (hasContent) Badges.key(sbn.packageName, sbn.user.hashCode()) else null
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private val _notifiedApps = MutableStateFlow<Set<String>>(emptySet())
        /** [Badges.key]s of the apps with a notification that has content. */
        val notifiedApps: StateFlow<Set<String>> = _notifiedApps.asStateFlow()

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
