package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import platform.Foundation.NSDate
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSUserDefaults
import platform.Foundation.timeIntervalSince1970

actual object WidgetBridge {
    private const val WIDGET_GROUP = "group.com.zhchmmx.idutmaterial"
    private const val CARD_WIDGET_BALANCE_KEY = "card_widget_balance"
    private const val CARD_WIDGET_UPDATED_AT_KEY = "card_widget_updated_at"
    private const val CARD_WIDGET_CHANGED_NOTIFICATION = "CardBalanceWidgetDidChange"

    internal fun clearSharedData() {
        val defaults = NSUserDefaults(suiteName = WIDGET_GROUP)
        listOf(CARD_WIDGET_BALANCE_KEY, CARD_WIDGET_UPDATED_AT_KEY, "schedule_json", "schedule_sync")
            .forEach { defaults?.removeObjectForKey(it) }
        defaults?.synchronize()
        val center = NSNotificationCenter.defaultCenter
        center.postNotificationName(CARD_WIDGET_CHANGED_NOTIFICATION, null, null)
        center.postNotificationName("ScheduleDidChange", null, null)
    }

    actual fun updateCard(context: Context) {
        runCatching {
            val defaults = NSUserDefaults(suiteName = WIDGET_GROUP)
            val balance = if (AuthManager.isLoggedIn(context)) {
                CardRepository.cached(context)?.balance?.trim()
            } else {
                null
            }
            if (balance.isNullOrEmpty()) {
                defaults?.removeObjectForKey(CARD_WIDGET_BALANCE_KEY)
                defaults?.removeObjectForKey(CARD_WIDGET_UPDATED_AT_KEY)
            } else {
                defaults?.setObject(balance, forKey = CARD_WIDGET_BALANCE_KEY)
                defaults?.setDouble(NSDate().timeIntervalSince1970, forKey = CARD_WIDGET_UPDATED_AT_KEY)
            }
            defaults?.synchronize()
            NSNotificationCenter.defaultCenter.postNotificationName(
                CARD_WIDGET_CHANGED_NOTIFICATION,
                `object` = null,
                userInfo = null
            )
        }
    }

    actual fun updateSchedule(context: Context) {
        val defaults = NSUserDefaults(suiteName = WIDGET_GROUP)
        val raw = if (AuthManager.isLoggedIn(context)) ScheduleRepository.cachedJson(context) else null
        if (raw == null) {
            defaults?.removeObjectForKey("schedule_json")
            defaults?.removeObjectForKey("schedule_sync")
        } else {
            defaults?.setObject(raw, forKey = "schedule_json")
            defaults?.setDouble(NSDate().timeIntervalSince1970, forKey = "schedule_sync")
        }
        defaults?.synchronize()
        NSNotificationCenter.defaultCenter.postNotificationName("ScheduleDidChange", null, null)
    }
}