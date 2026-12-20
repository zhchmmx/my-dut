package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.data.CampusMessage

/**
 * 消息通知与后台轮询的平台桥：Android 侧用 NotificationManager +
 * AlarmManager，iOS 侧用 UNUserNotificationCenter 做等价实现。
 */
expect object MessageNotifications {
    fun ensureChannel(context: Context)
    fun notifyNew(context: Context, message: CampusMessage)
}

expect object MessagePollingScheduler {
    fun schedule(context: Context)
    fun cancel(context: Context)
    fun setEnabled(context: Context, enabled: Boolean)
}
