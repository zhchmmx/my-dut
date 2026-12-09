package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.openExternal

actual suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    onProgress: (Int) -> Unit
): String? {
    // iOS 安装包不走 APK：打开释放页/下载链接，由 TestFlight / App Store 承接更新。
    onProgress(100)
    openExternal(context, info.downloadUrl)
    return null
}