package com.zhchmmx.idutmaterial.compat

/**
 * iOS 侧暂未接入 EventKit：这里先保持「不支持」，考试页不会显示加入日历的入口。
 * 之后接入时只需替换这个 actual，common 侧的逻辑不用动。
 */
actual object SystemCalendar {

    actual val supported: Boolean = false

    actual fun hasPermission(): Boolean = false

    actual fun existingKeys(): Set<String> = emptySet()

    actual fun existingMarkers(): Set<String> = emptySet()

    actual fun insert(draft: CalendarEventDraft): Boolean = false

    actual fun delete(match: (String) -> Boolean): Int = 0
}
