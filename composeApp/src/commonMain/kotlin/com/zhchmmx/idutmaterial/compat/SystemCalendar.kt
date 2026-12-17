package com.zhchmmx.idutmaterial.compat

/** 一条要写进系统日历的日程。 */
data class CalendarEventDraft(
    /** 业务侧的去重键，会以标记形式写进日程描述，读回时据此判断是否已添加。 */
    val key: String,
    val title: String,
    val description: String,
    val location: String,
    val startMillis: Long,
    val endMillis: Long,
    /** 重复规则（如 `FREQ=WEEKLY;COUNT=16`），null 表示只发生一次。 */
    val rrule: String? = null
)

/**
 * 系统日历读写。
 *
 * Android 走 CalendarContract；iOS 暂未接入（[supported] 为 false）。
 * 所有函数都是阻塞的，调用方必须放到 IO 线程上执行。
 */
expect object SystemCalendar {

    /** 当前平台是否支持写入系统日历。 */
    val supported: Boolean

    /** 是否已拿到读写日历的权限。 */
    fun hasPermission(): Boolean

    /** 日历里已经存在的日程 key（按描述里的标记识别），没权限时返回空集合。 */
    fun existingKeys(): Set<String>

    /** 写入一条日程，成功返回 true。 */
    fun insert(draft: CalendarEventDraft): Boolean
}
