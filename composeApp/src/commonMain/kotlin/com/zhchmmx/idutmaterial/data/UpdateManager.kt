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

/** 与原版 BuildConfig.VERSION_NAME 对应。 */
object AppInfo {
    const val VERSION_NAME = "1.8.13"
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

    private var downloadJob: Job? = null
    private var checking = false

    suspend fun check(context: Context, manual: Boolean = false) {
        if (checking || _state.value is UpdateUiState.Downloading) return
        checking = true
        _state.value = UpdateUiState.Checking
        val result = UpdateRepository.check(AppInfo.VERSION_NAME)
        checking = false
        _state.value = when (result) {
            is UpdateCheckResult.Available -> UpdateUiState.Available(result.info)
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

    fun download(context: Context, info: UpdateInfo) {
        if (_state.value is UpdateUiState.Downloading) return
        downloadJob?.cancel()
        downloadJob = scope.launch {
            _state.value = UpdateUiState.Downloading(info.version, -1)
            val error = platformDownloadAndInstall(context, info) { percent ->
                _state.value = UpdateUiState.Downloading(info.version, percent)
            }
            _state.value = if (error == null) UpdateUiState.Idle else UpdateUiState.Error(error)
        }
    }

    fun dismiss() {
        if (_state.value !is UpdateUiState.Checking &&
            _state.value !is UpdateUiState.Downloading
        ) {
            _state.value = UpdateUiState.Idle
        }
    }
}

/** 返回 null 表示成功；否则为错误文案。 */
expect suspend fun platformDownloadAndInstall(
    context: Context,
    info: UpdateInfo,
    onProgress: (Int) -> Unit
): String?