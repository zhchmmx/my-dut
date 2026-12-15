package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.openExternal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class UpdateUiState {
    object Idle : UpdateUiState()
    object Checking : UpdateUiState()
    data class Available(val info: UpdateInfo) : UpdateUiState()
    data class Downloading(val version: String, val percent: Int) : UpdateUiState()
    data class NoUpdate(val version: String) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

/**
 * 首页顶部的更新横幅。自动检查不再弹窗：
 * 有更新就亮横幅，WiFi 下自动静默下载并在横幅里显示进度，
 * 下载完成后点击横幅安装；非 WiFi 不自动下载，点击横幅才开始下载。
 *
 * Ready 不携带文件句柄：安装包由平台侧管理（Android=cacheDir/updates，
 * iOS 无本地安装包），安装时按版本号取回。
 */
sealed class UpdateBannerState {
    object Hidden : UpdateBannerState()
    data class Available(val info: UpdateInfo) : UpdateBannerState()
    data class Downloading(val version: String, val notes: String, val percent: Int) : UpdateBannerState()
    data class Ready(val version: String, val notes: String) : UpdateBannerState()
}

/**
 * 当前版本号。
 *
 * 以前这里是写死的常量，而 CI 打包时只改 build.gradle.kts 里的 versionName，
 * 结果发 1.9.1 之后 App 仍以为自己是 1.9.0，永远提示「有新版本」。
 * 现在直接从平台读：Android=PackageManager 的 versionName，
 * iOS=Info.plist 的 CFBundleShortVersionString，两边都跟着打包参数走。
 */
object AppInfo {
    private const val FALLBACK_VERSION = "1.9.4-test"

    val VERSION_NAME: String
        get() = platformVersionName().ifBlank { FALLBACK_VERSION }
}

/**
 * 更新检查/下载的唯一状态源（原版 UpdateManager）。
 * 下载/安装是平台行为：Android 走镜像下载 + FileProvider 安装；
 * iOS 装不了 APK，也没上应用商店，只能打开 GitHub Release 页让用户自己下载 IPA。
 */
object UpdateManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private val _banner = MutableStateFlow<UpdateBannerState>(UpdateBannerState.Hidden)
    val banner: StateFlow<UpdateBannerState> = _banner.asStateFlow()

    private var downloadJob: Job? = null
    private var checking = false

    suspend fun check(context: Context, manual: Boolean = false) {
        if (checking || isDownloading()) return
        checking = true
        if (manual) _state.value = UpdateUiState.Checking
        val result = UpdateRepository.check(AppInfo.VERSION_NAME)
        checking = false
        if (result is UpdateCheckResult.Available) {
            prepareBanner(context, result.info, autoDownload = !manual)
        } else {
            _banner.value = UpdateBannerState.Hidden
        }
        _state.value = when (result) {
            is UpdateCheckResult.Available -> {
                // 自动检查只用横幅提示，不弹窗；手动检查保留原对话框。
                if (manual) UpdateUiState.Available(result.info) else UpdateUiState.Idle
            }
            is UpdateCheckResult.NoUpdate -> {
                if (manual) UpdateUiState.NoUpdate(result.latestVersion ?: AppInfo.VERSION_NAME)
                else UpdateUiState.Idle
            }

            is UpdateCheckResult.Failure -> {
                if (manual) UpdateUiState.Error(result.message)
                else UpdateUiState.Idle
            }
        }
    }

    /** 有更新时亮横幅；已下载过直接可安装，自动检查且 WiFi 下开始静默下载。 */
    private fun prepareBanner(context: Context, info: UpdateInfo, autoDownload: Boolean) {
        if (platformCachedUpdate(context, info.version)) {
            _banner.value = UpdateBannerState.Ready(info.version, info.releaseNotes)
            return
        }
        _banner.value = UpdateBannerState.Available(info)
        if (autoDownload && platformSupportsSilentUpdate && platformOnValidatedWifi(context)) {
            download(context, info, silent = true)
        }
    }

    fun download(context: Context, info: UpdateInfo, silent: Boolean = false) {
        if (isDownloading()) return
        downloadJob?.cancel()
        downloadJob = scope.launch {
            if (silent) {
                _banner.value = UpdateBannerState.Downloading(info.version, info.releaseNotes, -1)
            } else {
                _state.value = UpdateUiState.Downloading(info.version, -1)
            }
            val error = platformDownloadAndInstall(context, info, silent) { percent ->
                if (silent) {
                    _banner.value = UpdateBannerState.Downloading(info.version, info.releaseNotes, percent)
                } else {
                    _state.value = UpdateUiState.Downloading(info.version, percent)
                }
            }
            if (error != null) {
                if (silent) {
                    // 下载失败回到“点击下载”状态，用户点横幅可重试。
                    _banner.value = UpdateBannerState.Available(info)
                } else {
                    _state.value = UpdateUiState.Error(error)
                }
                return@launch
            }
            if (silent) {
                _banner.value = UpdateBannerState.Ready(info.version, info.releaseNotes)
            } else {
                _state.value = UpdateUiState.Idle
            }
        }
    }

    /** 横幅点击进入安装。 */
    fun installReady(context: Context) {
        val ready = _banner.value as? UpdateBannerState.Ready ?: return
        val error = platformInstallCached(context, ready.version)
        if (error != null) {
            _state.value = UpdateUiState.Error(error)
        }
    }

    /**
     * 没有自动安装渠道的平台（iOS）：iOS 装不了 APK，也没上应用商店，
     * 只能把用户带到 GitHub Release 页，由他自己下载未签名 IPA 再签名安装。
     */
    fun openReleasePage(context: Context, info: UpdateInfo) {
        openExternal(context, UpdateRepository.releasePageUrl(info.tagName))
    }

    private fun isDownloading(): Boolean =
        _state.value is UpdateUiState.Downloading ||
            _banner.value is UpdateBannerState.Downloading

    fun dismiss() {
        if (_state.value !is UpdateUiState.Checking &&
            _state.value !is UpdateUiState.Downloading
        ) {
            _state.value = UpdateUiState.Idle
        }
    }
}

/**
 * 返回 null 表示成功；否则为错误文案。
 * silent=true 只下载落盘不安装（Android），由横幅承接后续安装。
 */
expect suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    silent: Boolean,
    onProgress: (Int) -> Unit
): String?

/** 该版本安装包是否已下载完成（Android=cacheDir/updates 里的有效 APK）。 */
expect fun platformCachedUpdate(context: Context, version: String): Boolean

/** 已验证外网可达的 WiFi/以太网（校园 WiFi 未登录时不算）。iOS 恒 false。 */
expect fun platformOnValidatedWifi(context: Context): Boolean

/** 平台是否支持静默下载+点击安装（Android=true，iOS 只能跳 Release 页）。 */
expect val platformSupportsSilentUpdate: Boolean

/** 当前应用版本号（Android=versionName，iOS=CFBundleShortVersionString）。 */
expect fun platformVersionName(): String

/** 安装已下载好的该版本安装包；返回 null 表示成功。 */
expect fun platformInstallCached(context: Context, version: String): String?