package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.CampusRunService
import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

actual object CampusRunBridge {
    actual fun start(context: Context) { CampusRunService.start(context) }
    actual fun stop(context: Context) { CampusRunService.stop(context) }
}
