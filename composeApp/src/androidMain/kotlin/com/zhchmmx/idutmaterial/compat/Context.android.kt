package com.zhchmmx.idutmaterial.compat

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.ui.platform.LocalContext as AndroidLocalContext

actual typealias PlatformContext = Context

actual val LocalContext: ProvidableCompositionLocal<PlatformContext> = AndroidLocalContext

actual val PlatformContext.applicationContext: PlatformContext get() = this.applicationContext

actual typealias WebHost = ComponentActivity

actual fun webHostOrNull(context: PlatformContext): WebHost? = context as? ComponentActivity

actual object Build {
    actual object VERSION {
        actual val SDK_INT: Int get() = android.os.Build.VERSION.SDK_INT
        actual val RELEASE: String get() = android.os.Build.VERSION.RELEASE ?: ""
    }
    actual val MODEL: String get() = android.os.Build.MODEL ?: ""
}
actual fun platformContext(): PlatformContext =
    com.zhchmmx.idut.platform.AndroidContextHolder.activity()
        ?: com.zhchmmx.idut.platform.AndroidContextHolder.appContext
