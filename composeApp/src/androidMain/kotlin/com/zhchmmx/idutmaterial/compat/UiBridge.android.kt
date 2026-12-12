package com.zhchmmx.idutmaterial.compat

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.zhchmmx.idut.platform.AndroidContextHolder
import com.zhchmmx.idutmaterial.compat.Base64 as CompatBase64
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID as JUUID
import kotlin.coroutines.resume

actual fun toast(context: PlatformContext, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

actual fun clipboardSet(context: PlatformContext, label: String, text: String) {
    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

actual fun openExternal(context: PlatformContext, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

actual fun shareText(context: PlatformContext, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

actual suspend fun pickImageBytes(context: PlatformContext): ByteArray? {
    val activity = context as? ComponentActivity ?: return null
    return suspendCancellableCoroutine { cont ->
        val key = "pick-image-" + JUUID.randomUUID().toString()
        val contract = ActivityResultContracts.PickVisualMedia()
        lateinit var launcher: androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest>
        val callback = androidx.activity.result.ActivityResultCallback<Uri?> { uri ->
            runCatching { launcher.unregister() }
            val bytes = uri?.let { runCatching { context.contentResolver.openInputStream(it)?.use { s -> s.readBytes() } }.getOrNull() }
            if (cont.isActive) cont.resume(bytes)
        }
        launcher = activity.activityResultRegistry.register(key, contract, callback)
        cont.invokeOnCancellation { runCatching { launcher.unregister() } }
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

actual fun decodeBytes(bytes: ByteArray): ImageBitmap? = runCatching {
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

actual fun dynamicScheme(context: PlatformContext, dark: Boolean): ColorScheme? =
    if (android.os.Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

actual val supportsWallpaperAccent: Boolean
    get() = android.os.Build.VERSION.SDK_INT >= 31

actual fun applySystemBars(context: PlatformContext, dark: Boolean, colorArgb: Int) {
    val activity = context as? ComponentActivity ?: return
    val window = activity.window
    window.statusBarColor = colorArgb
    window.navigationBarColor = colorArgb
    androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = !dark
        isAppearanceLightNavigationBars = !dark
    }
}

actual fun notificationPermissionGranted(context: PlatformContext): Boolean =
    android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

actual suspend fun requestNotificationPermission(context: PlatformContext): Boolean {
    if (notificationPermissionGranted(context)) return true
    val activity = context as? ComponentActivity ?: return false
    return suspendCancellableCoroutine { cont ->
        val key = "notif-perm-" + JUUID.randomUUID().toString()
        val contract = ActivityResultContracts.RequestPermission()
        lateinit var launcher: androidx.activity.result.ActivityResultLauncher<String>
        val callback = androidx.activity.result.ActivityResultCallback<Boolean> { granted ->
            runCatching { launcher.unregister() }
            if (cont.isActive) cont.resume(granted)
        }
        launcher = activity.activityResultRegistry.register(key, contract, callback)
        cont.invokeOnCancellation { runCatching { launcher.unregister() } }
        launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
}

actual fun canScheduleExactAlarms(context: PlatformContext): Boolean {
    if (android.os.Build.VERSION.SDK_INT < 31) return true
    val am = context.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
    return am.canScheduleExactAlarms()
}

actual fun openExactAlarmSettings(context: PlatformContext) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

actual fun openAppNotificationSettings(context: PlatformContext) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

actual fun openAppDetailsSettings(context: PlatformContext) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

actual fun networkDescription(context: PlatformContext): String {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return "未连接") ?: return "未连接"
    return when {
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi‑Fi"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动网络"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "有线网络"
        else -> "已连接"
    }
}

actual fun isNetworkConnected(context: PlatformContext): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
    return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

actual fun qrBitmap(content: String, sizePx: Int): ImageBitmap? = runCatching {
    val hints = mapOf(
        com.google.zxing.EncodeHintType.MARGIN to 1,
        com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
        content, com.google.zxing.BarcodeFormat.QR_CODE, sizePx, sizePx, hints
    )
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) for (y in 0 until sizePx) {
        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    bmp.asImageBitmap()
}.getOrNull()

actual fun wallpaperSeedColor(context: PlatformContext): Int? {
    if (android.os.Build.VERSION.SDK_INT < 27) return null
    return runCatching {
        android.app.WallpaperManager.getInstance(context)
            .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
    }.getOrNull()
}

actual fun uuidString(): String = JUUID.randomUUID().toString()

actual fun elapsedRealtime(): Long = android.os.SystemClock.elapsedRealtime()

actual fun logDebug(tag: String, message: String) {
    android.util.Log.d(tag, message)
}

actual object CacheFiles {
    private fun dir() = java.io.File(AndroidContextHolder.appContext.cacheDir, "idut").apply { mkdirs() }
    actual fun read(name: String): ByteArray? = runCatching {
        val f = java.io.File(dir(), name)
        if (f.exists()) f.readBytes() else null
    }.getOrNull()
    actual fun write(name: String, bytes: ByteArray) {
        runCatching { java.io.File(dir(), name).writeBytes(bytes) }
    }
    actual fun delete(name: String) {
        runCatching { java.io.File(dir(), name).delete() }
    }
    actual fun exists(name: String): Boolean = java.io.File(dir(), name).exists()
    actual fun listNames(prefix: String): List<String> =
        dir().listFiles()?.map { it.name }?.filter { it.startsWith(prefix) } ?: emptyList()
}

actual fun prepareBackgroundImage(bytes: ByteArray, maxEdge: Int): ByteArray? = runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / sample > maxEdge) sample *= 2
    val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val out = java.io.ByteArrayOutputStream()
    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
    bitmap.recycle()
    out.toByteArray()
}.getOrNull()
actual fun patternImage(name: String): ImageBitmap? = runCatching {
    val res = AndroidContextHolder.appContext.resources
    val id = when (name) {
        "pattern_magnolia" -> com.zhchmmx.idutmaterial.R.drawable.pattern_magnolia
        else -> com.zhchmmx.idutmaterial.R.drawable.pattern_dut
    }
    android.graphics.BitmapFactory.decodeResource(res, id)?.asImageBitmap()
}.getOrNull()

actual fun clearWebCache(context: PlatformContext) {
    runCatching { android.webkit.WebView(context).clearCache(true) }
}

actual fun openSettingsScreen(context: PlatformContext) {
    context.startActivity(
        android.content.Intent(context, com.zhchmmx.idutmaterial.SettingsActivity::class.java)
    )
}

actual fun platformLabel(): String = "Android ${android.os.Build.VERSION.RELEASE}"

actual fun webViewVersion(): String? =
    runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull()

actual fun webHostName(host: WebHost): String = host.javaClass.simpleName

actual fun stableDeviceId(context: PlatformContext): String =
    android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: ""
