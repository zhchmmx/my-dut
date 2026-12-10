package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

/** 校园跑持续活动：Android=前台服务通知，iOS=Live Activity（Swift 桥）。 */
expect object CampusRunBridge {
    fun start(context: Context)
    fun stop(context: Context)
}
