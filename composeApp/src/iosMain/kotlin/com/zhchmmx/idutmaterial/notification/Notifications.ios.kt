package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idutmaterial.compat.PlatformContext
import platform.Foundation.NSNotificationCenter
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
    actual fun schedule(context: PlatformContext) = setEnabled(context, true)
    actual fun cancel(context: PlatformContext) = setEnabled(context, false)

    actual fun setEnabled(context: PlatformContext, enabled: Boolean) {
        // Swift 端按 AppSettings 和登录态重新调度，避免维护第二份开关。
        NSNotificationCenter.defaultCenter.postNotificationName("PollingChanged", null, null)
    }
}
