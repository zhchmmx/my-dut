package com.zhchmmx.idutmaterial.data

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.FileProvider
import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

actual suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    silent: Boolean,
    onProgress: (Int) -> Unit
): String? {
    val file = downloadWithMirrors(context, info, onProgress)
        ?: return "更新包下载失败，请检查网络后重试。"
    if (silent) {
        cleanOldApks(context, file)
        return null
    }
    return install(context, file)
}

actual fun platformCachedUpdate(context: Context, version: String): Boolean =
    apkFile(context, version).let { it.exists() && isZip(it) }

actual fun platformOnValidatedWifi(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    // 校园 WiFi 未登录时没有真实外网，等验证通过再下载，避免白跑一轮镜像。
    if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

actual val platformSupportsSilentUpdate: Boolean = true

/** 跟打包参数走：CI 会把 build.gradle.kts 的 versionName 改成 tag 里的版本号。 */
actual fun platformVersionName(): String = runCatching {
    val context = com.zhchmmx.idut.platform.AndroidContextHolder.appContext
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
}.getOrDefault("")

actual fun platformInstallCached(context: Context, version: String): String? {
    val file = apkFile(context, version)
    if (!file.exists() || !isZip(file)) return "更新包不存在，请重新下载。"
    return install(context, file)
}

private fun install(context: Context, file: File): String? {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { context.startActivity(intent) }.exceptionOrNull()
        ?.let { "安装器没有打开，请稍后重试。" }
}

private fun apkFile(context: Context, version: String): File {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    val safeVersion = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
    return File(dir, "MyDUT-$safeVersion.apk")
}

private fun cleanOldApks(context: Context, keep: File) {
    runCatching {
        File(context.cacheDir, "updates").listFiles()?.forEach { file ->
            if (file != keep) file.delete()
        }
    }
}

private fun downloadWithMirrors(
    context: Context,
    info: UpdateInfo,
    onProgress: (Int) -> Unit
): File? {
    val urls = buildList {
        UpdateRepository.downloadMirrors.forEach { prefix ->
            add(UpdateRepository.mirrorUrl(prefix, info.downloadUrl))
        }
        add(UpdateRepository.directFallbackUrl(info.downloadUrl))
    }
    urls.forEach { url ->
        val file = downloadOne(context, url, info.version, onProgress)
        if (file != null) return file
    }
    return null
}

private fun downloadOne(
    context: Context,
    url: String,
    version: String,
    onProgress: (Int) -> Unit
): File? {
    val target = apkFile(context, version)
    val temp = File(target.parentFile, "${target.name}.part")
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            useCaches = false
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive")
            setRequestProperty("User-Agent", "MyDUT")
        }
        if (connection.responseCode !in 200..299) return null

        if (temp.exists()) temp.delete()
        val total = connection.contentLengthLong
        connection.inputStream.use { input ->
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(8 * 1024)
                var downloaded = 0L
                var lastPercent = -2
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    val percent = if (total > 0) {
                        ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                    } else {
                        -1
                    }
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onProgress(percent)
                    }
                }
            }
        }
        if (!isZip(temp)) {
            temp.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        target
    } catch (_: Exception) {
        temp.delete()
        null
    } finally {
        connection?.disconnect()
    }
}

private fun isZip(file: File): Boolean {
    if (!file.exists() || file.length() < 4) return false
    return FileInputStream(file).use { input ->
        input.read() == 0x50 && input.read() == 0x4B
    }
}