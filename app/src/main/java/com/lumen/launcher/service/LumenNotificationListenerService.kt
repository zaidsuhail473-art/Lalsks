package com.lumen.launcher.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class LumenNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        syncAllActiveNotifications()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        syncAllActiveNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncAllActiveNotifications()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        activeBadges.clear()
        notifyObservers()
    }

    private fun syncAllActiveNotifications() {
        val current = try {
            activeNotifications ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }

        val counts = HashMap<String, Int>()
        val previews = HashMap<String, String>()

        for (sbn in current) {
            val pkg = sbn.packageName ?: continue
            val notif = sbn.notification ?: continue
            val isGroupSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0
            if (isOngoing || isGroupSummary) continue

            counts[pkg] = (counts[pkg] ?: 0) + 1
            if (pkg !in previews) {
                val extras = notif.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                val combined = listOf(title, text).filter { it.isNotEmpty() }.joinToString(": ")
                if (combined.isNotEmpty()) {
                    previews[pkg] = combined.take(90)
                }
            }
        }

        activeBadges.clear()
        counts.forEach { (pkg, count) ->
            activeBadges[pkg] = BadgeInfo(count = count, latestPreview = previews[pkg].orEmpty())
        }
        notifyObservers()
    }

    data class BadgeInfo(
        val count: Int,
        val latestPreview: String
    )

    companion object {
        private val activeBadges = ConcurrentHashMap<String, BadgeInfo>()
        private var onBadgesChangedListener: (() -> Unit)? = null

        fun setOnBadgesChangedListener(listener: (() -> Unit)?) {
            onBadgesChangedListener = listener
        }

        fun getBadgePackages(): Set<String> = activeBadges.keys.toSet()

        fun getBadgeInfo(packageName: String): BadgeInfo? = activeBadges[packageName]

        private fun notifyObservers() {
            onBadgesChangedListener?.invoke()
        }

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, LumenNotificationListenerService::class.java).flattenToString()
            return enabled.split(":").any { it.equals(target, ignoreCase = true) }
        }
    }
}
