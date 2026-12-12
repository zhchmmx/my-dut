@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.zhchmmx.idutmaterial.compat

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSUUID
import platform.Foundation.NSURL
import platform.Foundation.NSTimer
import platform.Foundation.URLByAppendingPathComponent
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.distantPast
import platform.Foundation.writeToURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIImage
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UILabel
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.NSTextAlignmentCenter
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

actual fun toast(context: PlatformContext, message: String) {
    dispatch_async(dispatch_get_main_queue()) {
        val window = keyWindow() ?: return@dispatch_async
        val ww = window.bounds.useContents { size.width }
        val wh = window.bounds.useContents { size.height }
        val bottomInset = window.safeAreaInsets.useContents { bottom }
        val label = UILabel(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)).apply {
            text = message
            textColor = UIColor.whiteColor
            backgroundColor = UIColor.colorWithWhite(0.0, 0.78)
            textAlignment = NSTextAlignmentCenter
            numberOfLines = 0
            font = UIFont.systemFontOfSize(15.0)
            layer.cornerRadius = 14.0
            clipsToBounds = true
            userInteractionEnabled = false
            // 不能设 translatesAutoresizingMaskIntoConstraints = false：
            // 那样 setFrame 会被 Auto Layout 忽略，label 直接被顶到屏幕最上方。
        }
        val padH = 16.0
        val padV = 10.0
        val maxWidth = (ww - 48.0).coerceAtLeast(160.0)
        // 先把最大行宽定死再 sizeToFit，长文本才会换行；
        // sizeThatFits 在 Kotlin/Native 的 UIKit 绑定里重载有歧义，这里不用。
        label.preferredMaxLayoutWidth = maxWidth - padH * 2
        label.sizeToFit()
        val textW = label.frame.useContents { size.width }
        val textH = label.frame.useContents { size.height }
        val w = (textW + padH * 2).coerceAtMost(maxWidth)
        val h = textH + padV * 2
        // 贴着底部安全区往上放，避开底部导航栏。
        val y = wh - bottomInset - h - 88.0
        label.setFrame(CGRectMake((ww - w) / 2.0, y, w, h))
        window.addSubview(label)
        NSTimer.scheduledTimerWithTimeInterval(1.8, false) { label.removeFromSuperview() }
    }
}

private fun keyWindow(): UIWindow? {
    val scenes = UIApplication.sharedApplication.connectedScenes
    for (scene in scenes) {
        val ws = scene as? UIWindowScene ?: continue
        for (w in ws.windows) {
            val win = w as? UIWindow ?: continue
            if (win.isKeyWindow()) return win
        }
    }
    return UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow
}

internal fun rootViewController(): UIViewController? = keyWindow()?.rootViewController

actual fun clipboardSet(context: PlatformContext, label: String, text: String) {
    UIPasteboard.generalPasteboard.string = text
}

actual fun openExternal(context: PlatformContext, url: String) {
    val nsUrl = NSURL.URLWithString(url) ?: return
    dispatch_async(dispatch_get_main_queue()) {
        UIApplication.sharedApplication.openURL(nsUrl, options = emptyMap<Any?, Any?>(), completionHandler = null)
    }
}

actual fun shareText(context: PlatformContext, text: String) {
    dispatch_async(dispatch_get_main_queue()) {
        val vc = platform.UIKit.UIActivityViewController(
            activityItems = listOf(text),
            applicationActivities = null
        )
        rootViewController()?.presentViewController(vc, animated = true, completion = null)
    }
}

private class ImagePickDelegate(
    private val onDone: (ByteArray?) -> Unit
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>
    ) {
        val image = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
        val data = image?.let { platform.UIKit.UIImageJPEGRepresentation(it, 0.92) }
        picker.dismissViewControllerAnimated(true, completion = null)
        onDone(data?.toByteArrayCompat())
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onDone(null)
    }
}

private fun NSData.toByteArrayCompat(): ByteArray {
    val result = ByteArray(length.toInt())
    if (result.isNotEmpty()) {
        result.usePinned { pinned ->
            platform.posix.memcpy(pinned.addressOf(0), bytes, length)
        }
    }
    return result
}

private var pickDelegate: ImagePickDelegate? = null

actual suspend fun pickImageBytes(context: PlatformContext): ByteArray? =
    suspendCancellableCoroutine { cont ->
        dispatch_async(dispatch_get_main_queue()) {
            val picker = UIImagePickerController()
            picker.sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
            val delegate = ImagePickDelegate { bytes ->
                pickDelegate = null
                if (cont.isActive) cont.resume(bytes)
            }
            pickDelegate = delegate
            picker.delegate = delegate
            rootViewController()?.presentViewController(picker, animated = true, completion = null)
        }
    }

actual fun decodeBytes(bytes: ByteArray): ImageBitmap? = runCatching {
    Image.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

private fun ByteArray.toNSDataCompat(): NSData = memScoped {
    NSData.create(bytes = allocArrayOf(this@toNSDataCompat), length = size.toULong())
}

actual fun dynamicScheme(context: PlatformContext, dark: Boolean): ColorScheme? = null

actual val supportsWallpaperAccent: Boolean = false

actual fun applySystemBars(context: PlatformContext, dark: Boolean, colorArgb: Int) {
    // iOS 系统栏由 SwiftUI 壳与 Info.plist 管理。
}

internal var iosNotificationGranted: Boolean = false

internal suspend fun refreshIosNotificationStatus() {
    val settings = suspendCancellableCoroutine { cont ->
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { s -> cont.resume(s) }
    }
    iosNotificationGranted = settings?.authorizationStatus in listOf(
        UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral
    )
}

actual fun notificationPermissionGranted(context: PlatformContext): Boolean = iosNotificationGranted

actual suspend fun requestNotificationPermission(context: PlatformContext): Boolean {
    val granted = suspendCancellableCoroutine { cont ->
        UNUserNotificationCenter.currentNotificationCenter()
            .requestAuthorizationWithOptions(
                platform.UserNotifications.UNAuthorizationOptionAlert or
                    platform.UserNotifications.UNAuthorizationOptionSound or
                    platform.UserNotifications.UNAuthorizationOptionBadge
            ) { ok, _ -> cont.resume(ok) }
    }
    iosNotificationGranted = granted
    return granted
}

actual fun canScheduleExactAlarms(context: PlatformContext): Boolean = true

actual fun openExactAlarmSettings(context: PlatformContext) = openAppDetailsSettings(context)

actual fun openAppNotificationSettings(context: PlatformContext) = openAppDetailsSettings(context)

actual fun openAppDetailsSettings(context: PlatformContext) {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
    dispatch_async(dispatch_get_main_queue()) {
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
    }
}

// iOS 网络状态：不做 NWPathMonitor 常驻监听，统一按可达处理（校园网判定见 NetworkProbe）。
private var networkDesc: String = "已连接"
private var networkUp: Boolean = true

internal fun startNetworkMonitor() {
    // no-op：iOS 侧网络可达性由请求结果反馈。
}

actual fun networkDescription(context: PlatformContext): String = networkDesc

actual fun isNetworkConnected(context: PlatformContext): Boolean = networkUp

actual fun qrBitmap(content: String, sizePx: Int): ImageBitmap? = null

actual fun wallpaperSeedColor(context: PlatformContext): Int? = null

actual fun uuidString(): String = NSUUID.UUID().UUIDString()

actual fun elapsedRealtime(): Long =
    (platform.Foundation.NSProcessInfo.processInfo.systemUptime * 1000).toLong()

actual fun logDebug(tag: String, message: String) {
    println("[$tag] $message")
}

actual object CacheFiles {
    private fun dirUrl(): NSURL {
        val base = NSFileManager.defaultManager.URLsForDirectory(
            platform.Foundation.NSCachesDirectory, platform.Foundation.NSUserDomainMask
        ).firstOrNull() as? NSURL ?: NSURL.fileURLWithPath("/tmp")
        return base.URLByAppendingPathComponent("idut", true)!!
    }
    private fun file(name: String): NSURL = dirUrl().URLByAppendingPathComponent(name, false)!!
    actual fun read(name: String): ByteArray? = runCatching {
        NSData.dataWithContentsOfURL(file(name))?.toByteArrayCompat()
    }.getOrNull()
    actual fun write(name: String, bytes: ByteArray) {
        runCatching {
            NSFileManager.defaultManager.createDirectoryAtURL(dirUrl(), true, null, null)
            bytes.toNSDataCompat().writeToURL(file(name), true)
        }
    }
    actual fun delete(name: String) {
        runCatching { NSFileManager.defaultManager.removeItemAtURL(file(name), null) }
    }
    actual fun exists(name: String): Boolean =
        NSFileManager.defaultManager.fileExistsAtPath(file(name).path ?: "")
    actual fun listNames(prefix: String): List<String> = runCatching {
        (NSFileManager.defaultManager.contentsOfDirectoryAtURL(dirUrl(), null, 0u, null) ?: emptyList<NSURL>())
            .mapNotNull { (it as? NSURL)?.lastPathComponent }
            .filter { it.startsWith(prefix) }
    }.getOrDefault(emptyList())
}

actual fun prepareBackgroundImage(bytes: ByteArray, maxEdge: Int): ByteArray? = runCatching {
    val image = UIImage.imageWithData(bytes.toNSDataCompat()) ?: return null
    val w = image.size.useContents { width }
    val h = image.size.useContents { height }
    val longest = maxOf(w, h)
    val scale = if (longest > maxEdge) maxEdge / longest else 1.0
    val target = CGSizeMake(w * scale, h * scale)
    platform.UIKit.UIGraphicsBeginImageContextWithOptions(target, false, 1.0)
    image.drawInRect(CGRectMake(0.0, 0.0, target.useContents { width }, target.useContents { height }))
    val scaled = platform.UIKit.UIGraphicsGetImageFromCurrentImageContext()
    platform.UIKit.UIGraphicsEndImageContext()
    (scaled ?: image).let { platform.UIKit.UIImageJPEGRepresentation(it, 0.88) }?.toByteArrayCompat()
}.getOrNull()

actual fun patternImage(name: String): ImageBitmap? = runCatching {
    // 优先走 UIImage：资源可能被 Xcode 合进 Assets.car，单纯用
    // NSBundle.pathForResource 在部分构建方式下拿不到路径。
    UIImage.imageNamed(name)?.let { image ->
        platform.UIKit.UIImagePNGRepresentation(image)?.toByteArrayCompat()
            ?.let { bytes ->
                return@runCatching Image.makeFromEncoded(bytes).toComposeImageBitmap()
            }
    }
    val candidates = listOfNotNull(
        platform.Foundation.NSBundle.mainBundle.pathForResource(name, ofType = "png"),
        platform.Foundation.NSBundle.mainBundle.pathForResource(name, ofType = "png", inDirectory = "iosApp"),
        platform.Foundation.NSBundle.mainBundle.URLForResource(name, withExtension = "png")?.path
    ).distinct()
    for (path in candidates) {
        val data = NSData.create(contentsOfFile = path) ?: continue
        val decoded = runCatching {
            Image.makeFromEncoded(data.toByteArrayCompat()).toComposeImageBitmap()
        }.getOrNull()
        if (decoded != null) return@runCatching decoded
    }
    null
}.getOrNull()

actual fun clearWebCache(context: PlatformContext) {
    runCatching {
        // 与 Cookie 桥一致：任何对 WKWebsiteDataStore 的访问都必须回主线程。
        dispatch_async(dispatch_get_main_queue()) {
            val store = platform.WebKit.WKWebsiteDataStore.defaultDataStore()
            val types = setOf(
                platform.WebKit.WKWebsiteDataTypeDiskCache,
                platform.WebKit.WKWebsiteDataTypeMemoryCache
            )
            store.removeDataOfTypes(types, NSDate.distantPast) {}
        }
    }
}

actual fun openSettingsScreen(context: PlatformContext) {
    com.zhchmmx.idutmaterial.ui.IosNavHub.push("settings")
}

actual fun platformLabel(): String = "iOS ${platform.UIKit.UIDevice.currentDevice.systemVersion}"

actual fun webViewVersion(): String? = null

actual fun webHostName(host: WebHost): String = "ComposeUIViewController"

actual fun stableDeviceId(context: PlatformContext): String =
    platform.UIKit.UIDevice.currentDevice.identifierForVendor?.UUIDString ?: ""