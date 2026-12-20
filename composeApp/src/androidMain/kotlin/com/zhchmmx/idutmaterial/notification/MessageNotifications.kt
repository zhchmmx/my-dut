package com.zhchmmx.idutmaterial.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.zhchmmx.idutmaterial.MainActivity
import com.zhchmmx.idutmaterial.R
import com.zhchmmx.idutmaterial.data.CampusMessage
import com.zhchmmx.idutmaterial.data.messageNotificationText

actual object MessageNotifications {

    const val CHANNEL_ID = "message_center_v1"
    const val EXTRA_OPEN_MESSAGES = "open_messages"

    actual fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // 旧版本遗留的课程/考试提醒渠道，升级后一并移除。
        manager.deleteNotificationChannel("course_reminder_v1")
        manager.deleteNotificationChannel("exam_reminder_v1")
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "消息通知",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "学校通知、应用消息和办事进度到达时提醒"
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    actual fun notifyNew(context: Context, message: CampusMessage) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MESSAGES, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            message.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notice = messageNotificationText(message)
        val body = notice.body
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle(notice.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup("message_center")
            .build()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(message.id.hashCode(), notification)
    }
}
