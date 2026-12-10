package com.zhchmmx.idutmaterial.notification

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.data.CampusMessage
import com.zhchmmx.idutmaterial.data.ExamData
import com.zhchmmx.idutmaterial.data.ScheduleRepository

/**
 * 通知/提醒/后台轮询的平台桥：Android 侧 actual 就是原版的
 * NotificationManager + AlarmManager 实现；iOS 侧用
 * UNUserNotificationCenter 做等价实现。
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

expect object ReminderNotifications {
    fun ensureChannels(context: Context)
    fun notifyCourse(context: Context, title: String, detail: String, startText: String)
    fun notifyExam(context: Context, title: String, detail: String, startText: String)
    fun notifyTest(context: Context)
}

expect object ReminderScheduler {
    fun updateSchedule(context: Context, schedule: ScheduleRepository.Schedule)
    fun updateExam(context: Context, data: ExamData)
    fun onSettingsChanged(context: Context)
    fun scheduleUpcoming(context: Context)
    fun scheduleFromStored(context: Context)
    fun onAppStart(context: Context)
    fun openSchedule(context: Context)
    fun openExam(context: Context)
}