package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

actual object CampusRunBridge {
    actual fun start(context: Context) {
        IosCampusRunMonitor.ensureStarted(context)
    }

    actual fun stop(context: Context) {
        IosCampusRunMonitor.stop(context)
    }
}
