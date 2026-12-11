package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.openExternal
import platform.Foundation.NSBundle

actual suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    silent: Boolean,
    onProgress: (Int) -> Unit
): String? {
    // iOS 装不了 APK，这个 App 也没上 TestFlight / App Store：没有自动安装渠道。
    // 静默下载在 iOS 无意义（platformSupportsSilentUpdate=false），兜底直接返回。
    if (silent) return null
    onProgress(100)
    openExternal(context, UpdateRepository.releasePageUrl(info.tagName))
    return null
}

actual fun platformCachedUpdate(context: Context, version: String): Boolean = false

actual fun platformOnValidatedWifi(context: Context): Boolean = false

actual val platformSupportsSilentUpdate: Boolean = false

/** 跟打包参数走：xcodebuild 用 MARKETING_VERSION 写进 Info.plist。 */
actual fun platformVersionName(): String = runCatching {
    (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String)
        .orEmpty()
}.getOrDefault("")

actual fun platformInstallCached(context: Context, version: String): String? {
    // iOS 不会有下载好的安装包；真走到这里也只是把用户带去 Release 页。
    openExternal(context, UpdateRepository.releasePageUrl(null))
    return null
}
