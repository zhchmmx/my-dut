package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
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

/** 与原版 BuildConfig.VERSION_NAME 对应。KMP 线固定领先主分支一个次版本。 */
object AppInfo {
    const val VERSION_NAME = "1.9.0"
}

/**
 * 更新检查/下载的唯一状态源（原版 UpdateManager）。
 * 下载/安装是平台行为：Android 走镜像下载 + FileProvider 安装，
 * iOS 侧打开释放页（App 更新走 TestFlight/App Store）。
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

/** 平台是否支持静默下载+点击安装（Android=true，iOS 走 TestFlight/App Store）。 */
expect val platformSupportsSilentUpdate: Boolean

/** 安装已下载好的该版本安装包；返回 null 表示成功。 */
expect fun platformInstallCached(context: Context, version: String): String?