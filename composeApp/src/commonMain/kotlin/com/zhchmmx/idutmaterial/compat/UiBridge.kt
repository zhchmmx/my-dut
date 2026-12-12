package com.zhchmmx.idutmaterial.compat

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.ImageBitmap

/** Toast（iOS 侧用短暂浮层提示）。 */
expect fun toast(context: PlatformContext, message: String)

expect fun clipboardSet(context: PlatformContext, label: String, text: String)

/** 用系统浏览器/外部 App 打开链接。 */
expect fun openExternal(context: PlatformContext, url: String)

expect fun shareText(context: PlatformContext, text: String)

/** 系统图片选择器，返回图片字节；取消返回 null。 */
expect suspend fun pickImageBytes(context: PlatformContext): ByteArray?

/** 解码图片字节为 Compose ImageBitmap（验证码、背景图、官方图标等）。 */
expect fun decodeBytes(bytes: ByteArray): ImageBitmap?

/** Android 12+ 壁纸动态取色；不支持的平台返回 null。 */
expect fun dynamicScheme(context: PlatformContext, dark: Boolean): ColorScheme?

/** 是否支持“跟随壁纸”强调色（Android 12+；iOS 没有等价的系统取色）。 */
expect val supportsWallpaperAccent: Boolean

/** 状态栏/导航栏颜色与图标明暗。 */
expect fun applySystemBars(context: PlatformContext, dark: Boolean, colorArgb: Int)

/** 通知权限是否已授予。 */
expect fun notificationPermissionGranted(context: PlatformContext): Boolean

/** 请求通知权限（Android 13+ 弹系统框；iOS 走 UNUserNotificationCenter）。 */
expect suspend fun requestNotificationPermission(context: PlatformContext): Boolean

/** 精确闹钟权限（Android 12+）；其它平台恒 true。 */
expect fun canScheduleExactAlarms(context: PlatformContext): Boolean

expect fun openExactAlarmSettings(context: PlatformContext)

expect fun openAppNotificationSettings(context: PlatformContext)

expect fun openAppDetailsSettings(context: PlatformContext)

/** 校园网类型描述（wifi/移动网络/未连接），用于网络页提示。 */
expect fun networkDescription(context: PlatformContext): String

expect fun isNetworkConnected(context: PlatformContext): Boolean

/** 生成二维码位图（Android ZXing / iOS CoreImage）。 */
expect fun qrBitmap(content: String, sizePx: Int): ImageBitmap?

/** 壁纸主色（外观设置里"跟随壁纸"预览）；不支持返回 null。 */
expect fun wallpaperSeedColor(context: PlatformContext): Int?

expect fun uuidString(): String

/** 单调时钟毫秒（签名时间校准用）。 */
expect fun elapsedRealtime(): Long

expect fun logDebug(tag: String, message: String)

/** 应用缓存目录下的文件读写。 */
expect object CacheFiles {
    fun read(name: String): ByteArray?
    fun write(name: String, bytes: ByteArray)
    fun delete(name: String)
    fun exists(name: String): Boolean
    fun listNames(prefix: String): List<String>
}

/** 背景图预处理：限边采样 + 转 JPEG；平台实现。 */
expect fun prepareBackgroundImage(bytes: ByteArray, maxEdge: Int): ByteArray?
/** 内置花纹背景图（pattern_magnolia / pattern_dut）。 */
expect fun patternImage(name: String): ImageBitmap?

/** 清 WebView 缓存（设置页"清除网页缓存"）。 */
expect fun clearWebCache(context: PlatformContext)

/** 打开设置页（Android=SettingsActivity，iOS=共享路由）。 */
expect fun openSettingsScreen(context: PlatformContext)

/** 平台名 + 系统版本（诊断用，别在 iOS 上也写 Android）。 */
expect fun platformLabel(): String

/** WebView 内核版本（诊断用）。 */
expect fun webViewVersion(): String?

/** 宿主页面名（诊断用）。 */
expect fun webHostName(host: WebHost): String

/** 设备稳定标识（Android=ANDROID_ID，iOS=identifierForVendor），用作 whistle client_id。 */
expect fun stableDeviceId(context: PlatformContext): String
