package com.zhchmmx.idut.data

import com.zhchmmx.idut.util.Prefs

/**
 * 应用的全局开关（自 Android 版移植）。
 *
 * KMP 分支说明：提醒/后台轮询依赖 Android 专属的 WorkManager 与通知体系，
 * 本分支暂不迁移；开关仍持久化，供后续接入平台提醒时使用。
 */
object AppSettings {

    private val prefs = Prefs("app_settings")

    private const val KEY_COURSE_REMINDER = "course_reminder"
    private const val KEY_EXAM_REMINDER = "exam_reminder"
    private const val KEY_MESSAGE_NOTIFY = "message_notify"
    private const val KEY_MESSAGE_BACKGROUND = "message_background"

    fun isCourseReminderEnabled(): Boolean = prefs.getBoolean(KEY_COURSE_REMINDER, true)

    fun setCourseReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COURSE_REMINDER, enabled).apply()
    }

    fun isExamReminderEnabled(): Boolean = prefs.getBoolean(KEY_EXAM_REMINDER, true)

    fun setExamReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_EXAM_REMINDER, enabled).apply()
    }

    fun isMessageNotifyEnabled(): Boolean = prefs.getBoolean(KEY_MESSAGE_NOTIFY, true)

    fun setMessageNotifyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MESSAGE_NOTIFY, enabled).apply()
    }

    fun isMessageBackgroundEnabled(): Boolean = prefs.getBoolean(KEY_MESSAGE_BACKGROUND, true)

    fun setMessageBackgroundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MESSAGE_BACKGROUND, enabled).apply()
    }
}