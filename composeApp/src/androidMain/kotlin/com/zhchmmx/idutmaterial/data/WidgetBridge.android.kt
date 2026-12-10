package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.widget.WidgetUpdater

actual object WidgetBridge {
    actual fun updateCard(context: Context) {
        runCatching { WidgetUpdater.updateCard(context) }
    }
    actual fun updateSchedule(context: Context) {
        runCatching { WidgetUpdater.updateSchedule(context) }
    }
}
