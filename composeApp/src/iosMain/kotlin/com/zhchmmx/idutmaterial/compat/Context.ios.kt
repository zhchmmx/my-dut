package com.zhchmmx.idutmaterial.compat

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

actual abstract class PlatformContext internal constructor()

actual val LocalContext: ProvidableCompositionLocal<PlatformContext> =
    staticCompositionLocalOf { IosPlatformContext() }

actual val PlatformContext.applicationContext: PlatformContext get() = this

actual class WebHost internal constructor() {
    companion object {
        val INSTANCE = WebHost()
    }
}

actual fun webHostOrNull(context: PlatformContext): WebHost? = WebHost.INSTANCE

actual object Build {
    actual object VERSION {
        actual val SDK_INT: Int = 0
        actual val RELEASE: String = platform.UIKit.UIDevice.currentDevice.systemVersion
    }
    actual val MODEL: String = platform.UIKit.UIDevice.currentDevice.model
}
actual fun platformContext(): PlatformContext = IosPlatformContext()

internal class IosPlatformContext : PlatformContext()
