package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.openExternal

actual suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    silent: Boolean,
    onProgress: (Int) -> Unit
): String? {
    // iOS 安装包不走 APK：打开释放页/下载链接，由 TestFlight / App Store 承接更新。
    // 静默下载在 iOS 无意义（platformSupportsSilentUpdate=false），兜底直接返回。
    if (silent) return null
    onProgress(100)
    openExternal(context, info.downloadUrl)
    return null
}

actual fun platformCachedUpdate(context: Context, version: String): Boolean = false

actual fun platformOnValidatedWifi(context: Context): Boolean = false

actual val platformSupportsSilentUpdate: Boolean = false

actual fun platformInstallCached(context: Context, version: String): String? =
    "iOS 请通过 TestFlight / App Store 更新。"
