package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

actual object CampusRunBridge {
    actual fun start(context: Context) {
        com.zhchmmx.idutmaterial.liveactivity.IosLiveActivity.start()
    }
    actual fun stop(context: Context) {
        com.zhchmmx.idutmaterial.liveactivity.IosLiveActivity.stop()
    }
}
