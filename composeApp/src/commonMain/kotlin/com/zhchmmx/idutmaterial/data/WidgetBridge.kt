package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

/** 小组件刷新：Android 用 WidgetUpdater，iOS 将玉兰卡余额和课表写入 App Group 并通知 WidgetKit 刷新。 */
expect object WidgetBridge {
    fun updateCard(context: Context)
    fun updateSchedule(context: Context)
}
