package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import com.zhchmmx.idutmaterial.data.CampusMessage
import com.zhchmmx.idutmaterial.data.messageNotificationText
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/**
 * iOS 消息通知：UNUserNotificationCenter 等价实现 Android 的
 * NotificationManager + AlarmManager。后台轮询由 iosApp 的 BGTaskScheduler 承接。
 */

private fun center() = UNUserNotificationCenter.currentNotificationCenter()

private fun requestAuthOnce() {
    center().requestAuthorizationWithOptions(
        platform.UserNotifications.UNAuthorizationOptionAlert or
            platform.UserNotifications.UNAuthorizationOptionSound or
            platform.UserNotifications.UNAuthorizationOptionBadge
    ) { _, _ -> }
}

private fun post(id: String, title: String, body: String) {
    val content = UNMutableNotificationContent()
    content.setTitle(title)
    content.setBody(body)
    content.setSound(UNNotificationSound.defaultSound())
    val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(1.0, false)
    center().addNotificationRequest(
        UNNotificationRequest.requestWithIdentifier(id, content, trigger)
    ) { _ -> }
}

actual object MessageNotifications {
    actual fun ensureChannel(context: PlatformContext) { requestAuthOnce() }

    actual fun notifyNew(context: PlatformContext, message: CampusMessage) {
        requestAuthOnce()
        val notice = messageNotificationText(message)
        post("msg-${message.id}", notice.title, notice.body.take(120))
    }
}

actual object MessagePollingScheduler {
    // iOS 的后台刷新由 iosApp Swift 侧 BGAppRefreshTask 注册；
    // 这里只维护开关，前台轮询由 AppRoot 的 LaunchedEffect 负责。
    actual fun schedule(context: PlatformContext) {
        context.getSharedPreferences("message_polling", 0).edit().putBoolean("enabled", true).apply()
    }

    actual fun cancel(context: PlatformContext) {
        context.getSharedPreferences("message_polling", 0).edit().putBoolean("enabled", false).apply()
    }

    actual fun setEnabled(context: PlatformContext, enabled: Boolean) {
        if (enabled) schedule(context) else cancel(context)
    }
}
