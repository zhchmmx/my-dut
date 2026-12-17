package com.zhchmmx.idutmaterial.compat

import kotlinx.cinterop.ExperimentalForeignApi
import platform.EventKit.EKAlarm
import platform.EventKit.EKAuthorizationStatusAuthorized
import platform.EventKit.EKEvent
import platform.EventKit.EKEventStore
import platform.EventKit.EKEntityType
import platform.EventKit.EKRecurrenceEnd
import platform.EventKit.EKRecurrenceFrequency
import platform.EventKit.EKRecurrenceRule
import platform.EventKit.EKSpan
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.objc.sel_registerName

/**
 * iOS 侧走 EventKit。
 *
 * 与 Android 行为对齐：写入（重复课用系统每周重复规则）、按描述标记行查重、按标记删除。
 * 所有函数都是阻塞的，调用方必须放到后台线程（Dispatchers.Default）上执行；
 * [requestAccessBlocking] 内部用信号量等待系统授权弹窗，绝不能在主线程调用。
 */
@OptIn(ExperimentalForeignApi::class)
actual object SystemCalendar {

    actual val supported: Boolean = true

    private const val KEY_MARKER = "MyDUT-"
    private const val REMINDER_SECONDS = -30.0 * 60.0

    /** 1970 纪元到 NSDate 参考日期（2001-01-01 UTC）的秒数。 */
    private const val EPOCH_TO_REFERENCE = 978307200.0

    private val store by lazy { EKEventStore() }

    actual fun hasPermission(): Boolean =
        EKEventStore.authorizationStatusForEntityType(EKEntityType.EKEntityTypeEvent) ==
            EKAuthorizationStatusAuthorized

    /**
     * 已有权限直接返回；否则弹系统授权框并阻塞等待结果。
     * iOS 17+ 用 Full Access 授权，旧系统用旧接口。
     */
    actual fun requestAccessBlocking(): Boolean {
        if (hasPermission()) return true
        val semaphore = dispatch_semaphore_create(0)
        var granted = false
        val completion: (Boolean, NSError?) -> Unit = { ok, _ ->
            granted = ok
            dispatch_semaphore_signal(semaphore)
        }
        val fullAccessSelector = sel_registerName("requestFullAccessToEventsWithCompletion:")
        if (store.respondsToSelector(fullAccessSelector)) {
            store.requestFullAccessToEventsWithCompletion(completion)
        } else {
            store.requestAccessToEntityType(EKEntityType.EKEntityTypeEvent, completion)
        }
        dispatch_semaphore_wait(semaphore, DISPATCH_TIME_FOREVER)
        return granted && hasPermission()
    }

    /** 描述里第一行形如 `MyDUT-XXX|key` 的标记行。 */
    private fun markerLine(notes: String?): String? =
        notes?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith(KEY_MARKER) && it.contains('|') }

    /** 前后三年的窗口足够覆盖在校期间的日程。 */
    private fun markedEvents(): List<Pair<EKEvent, String>> {
        if (!hasPermission()) return emptyList()
        val nowRef = NSDate().timeIntervalSinceReferenceDate
        val start = NSDate(timeIntervalSinceReferenceDate = nowRef - 3.0 * 365 * 24 * 3600)
        val end = NSDate(timeIntervalSinceReferenceDate = nowRef + 3.0 * 365 * 24 * 3600)
        val predicate = store.predicateForEventsWithStartDate(start, end, calendars = null)
        val events = store.eventsMatchingPredicate(predicate)
        val result = mutableListOf<Pair<EKEvent, String>>()
        events.forEach { item ->
            val event = item as? EKEvent ?: return@forEach
            val line = markerLine(event.notes) ?: return@forEach
            result += event to line
        }
        return result
    }

    actual fun existingKeys(): Set<String> =
        markedEvents().map { it.second.substringAfter('|').trim() }.toSet()

    actual fun existingMarkers(): Set<String> = markedEvents().map { it.second }.toSet()

    /** 只认本 App 生成的 `FREQ=WEEKLY;COUNT=n`。 */
    private fun weeklyRule(rrule: String?): EKRecurrenceRule? {
        if (rrule.isNullOrBlank() || !rrule.contains("FREQ=WEEKLY")) return null
        val count = Regex("COUNT=(\\d+)").find(rrule)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        if (count < 1) return null
        return EKRecurrenceRule(
            recurrenceWithFrequency = EKRecurrenceFrequency.EKRecurrenceFrequencyWeekly,
            interval = 1L,
            end = EKRecurrenceEnd.recurrenceEndWithOccurrenceCount(count.toULong())
        )
    }

    actual fun insert(draft: CalendarEventDraft): Boolean {
        if (!hasPermission()) return false
        val calendar = store.defaultCalendarForNewEvents ?: return false
        val event = EKEvent.eventWithEventStore(store)
        event.title = draft.title
        event.notes = draft.description
        event.location = draft.location
        event.startDate = NSDate(
            timeIntervalSinceReferenceDate = draft.startMillis / 1000.0 - EPOCH_TO_REFERENCE
        )
        event.endDate = NSDate(
            timeIntervalSinceReferenceDate = draft.endMillis / 1000.0 - EPOCH_TO_REFERENCE
        )
        event.calendar = calendar
        weeklyRule(draft.rrule)?.let { event.addRecurrenceRule(it) }
        event.addAlarm(EKAlarm.alarmWithRelativeOffset(REMINDER_SECONDS))
        return runCatching {
            store.saveEvent(event, span = EKSpan.EKSpanThisEvent, commit = true, error = null)
        }.getOrDefault(false)
    }

    actual fun delete(match: (String) -> Boolean): Int {
        if (!hasPermission()) return 0
        var deleted = 0
        markedEvents().forEach { (event, line) ->
            if (!match(line)) return@forEach
            val ok = runCatching {
                // 重复日程整条系列一起删。
                store.removeEvent(event, span = EKSpan.EKSpanFutureEvents, commit = true, error = null)
            }.getOrDefault(false)
            if (ok) deleted += 1
        }
        return deleted
    }
}