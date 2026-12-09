package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

/** 桌面小组件刷新：Android=WidgetUpdater，iOS 无小组件（后续接 WidgetKit）。 */
expect object WidgetBridge {
    fun updateCard(context: Context)
    fun updateSchedule(context: Context)
}
