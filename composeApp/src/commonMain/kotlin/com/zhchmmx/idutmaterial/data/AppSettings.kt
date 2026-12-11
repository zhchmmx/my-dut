package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.getSharedPreferences

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 校园网校区。主校区走 Dr.COM，盘锦校区走锐捷 SAM+ 自助中心。 */
enum class Campus(val id: String, val label: String) {
    MAIN("main", "主校区"),
    PANJIN("panjin", "盘锦校区");

    companion object {
        fun fromId(id: String?): Campus = entries.firstOrNull { it.id == id } ?: MAIN
    }
}

/**
 * 应用的全局开关。默认开启，设置页只负责持久化和即时生效。
 */
object AppSettings {

    private const val PREFS = "app_settings"
    private const val KEY_CAMPUS = "campus"
    private const val KEY_COURSE_REMINDER = "course_reminder"
    private const val KEY_EXAM_REMINDER = "exam_reminder"
    private const val KEY_MESSAGE_NOTIFY = "message_notify"
    private const val KEY_MESSAGE_BACKGROUND = "message_background"
    private const val KEY_CAMPUS_RUN_MONITORING = "campus_run_monitoring"
    private const val KEY_OPTIMIZED_ICONS = "optimized_icons"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, 0)

    private val _campusFlow = MutableStateFlow(Campus.MAIN)
    private var campusLoaded = false

    fun campus(context: Context): Campus {
        if (!campusLoaded) {
            _campusFlow.value = Campus.fromId(prefs(context).getString(KEY_CAMPUS, null))
            campusLoaded = true
        }
        return _campusFlow.value
    }

    fun campusFlow(context: Context): StateFlow<Campus> {
        campus(context)
        return _campusFlow
    }

    /**
     * 切换校区。各校区的网络状态缓存本来就分开存（status_main / status_panjin），
     * 所以这里不再清缓存——否则切一次就把主校区的历史记录抹掉，
     * Dr.COM 偶发返回 0 时就没有可回退的非零记录了。
     */
    fun setCampus(context: Context, campus: Campus) {
        prefs(context).edit().putString(KEY_CAMPUS, campus.id).apply()
        campusLoaded = true
        _campusFlow.value = campus
    }

    fun isCourseReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_COURSE_REMINDER, true)

    fun setCourseReminderEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_COURSE_REMINDER, enabled).apply()
    }

    fun isExamReminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_EXAM_REMINDER, true)

    fun setExamReminderEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_EXAM_REMINDER, enabled).apply()
    }

    fun isMessageNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MESSAGE_NOTIFY, true)

    fun setMessageNotifyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MESSAGE_NOTIFY, enabled).apply()
    }

    fun isMessageBackgroundEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MESSAGE_BACKGROUND, true)

    fun setMessageBackgroundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MESSAGE_BACKGROUND, enabled).apply()
    }

    fun isCampusRunMonitoringEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CAMPUS_RUN_MONITORING, true)

    fun setCampusRunMonitoringEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAMPUS_RUN_MONITORING, enabled).apply()
    }

    fun anyReminderEnabled(context: Context): Boolean =
        isCourseReminderEnabled(context) || isExamReminderEnabled(context)

    private val _optimizedIconsFlow = MutableStateFlow(true)
    private var optimizedIconsLoaded = false

    /**
     * 学校服务统一用项目图标库里的图标，风格和自建模块一致。
     * 默认开启；关掉就回到学校下发的原版图标。
     */
    fun isOptimizedIconsEnabled(context: Context): Boolean {
        if (!optimizedIconsLoaded) {
            _optimizedIconsFlow.value = prefs(context).getBoolean(KEY_OPTIMIZED_ICONS, true)
            optimizedIconsLoaded = true
        }
        return _optimizedIconsFlow.value
    }

    fun optimizedIconsFlow(context: Context): StateFlow<Boolean> {
        isOptimizedIconsEnabled(context)
        return _optimizedIconsFlow
    }

    fun setOptimizedIconsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_OPTIMIZED_ICONS, enabled).apply()
        optimizedIconsLoaded = true
        _optimizedIconsFlow.value = enabled
    }
}
