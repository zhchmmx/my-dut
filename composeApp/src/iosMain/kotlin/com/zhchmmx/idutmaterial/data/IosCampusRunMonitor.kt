package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idutmaterial.compat.platformContext
import com.zhchmmx.idutmaterial.liveactivity.IosLiveActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * iOS 的校园跑监测。iOS 没有前台服务，所以这套逻辑跑在 App 进程里：
 *
 * - 起跑中：离开校园跑页面也继续轮询，实时活动保留；
 * - 未起跑 / 已跑完：离开页面就结束实时活动、停止轮询；
 * - App 退到后台且未起跑：同样结束；
 * - 回到前台再按状态恢复。
 *
 * 轮询只在这里做一份，页面只订阅 [snapshot]，避免两套循环重复打接口。
 */
object IosCampusRunMonitor {

    private const val ACTIVE_INTERVAL_MS = 10_000L
    private const val IDLE_INTERVAL_MS = 30_000L
    private const val FINISHED_LINGER_MS = 2_500L
    /** 平台连续几次判会话过期就认为本地 token 救不回来了。 */
    private const val MAX_AUTH_FAILURES = 2

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    /** 手动刷新 / 页面重新进入时打断等待，立刻拉一次。 */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    @kotlin.concurrent.Volatile
    private var screenVisible = false

    /** 连续被平台判定登录态过期的次数；取数成功即清零。 */
    private var authFailures = 0

    private val _snapshot = MutableStateFlow<CampusRunSnapshot?>(null)
    val snapshot: StateFlow<CampusRunSnapshot?> = _snapshot.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _hasSession = MutableStateFlow(false)
    val hasSession: StateFlow<Boolean> = _hasSession.asStateFlow()

    fun enterScreen(context: PlatformContext) {
        screenVisible = true
        _hasSession.value = SportsSessionStore.get(context) != null
        if (_hasSession.value) {
            ensureStarted(context)
        } else {
            stopQuietly()
        }
    }

    fun leaveScreen(context: PlatformContext) {
        screenVisible = false
        if (_snapshot.value?.isRunning != true) {
            stop(context)
        }
    }

    fun ensureStarted(context: PlatformContext) {
        if (loopJob?.isActive == true) {
            wake.trySend(Unit)
            return
        }
        if (!AppSettings.isCampusRunMonitoringEnabled(context)) return
        if (SportsSessionStore.get(context) == null) return
        // 手动重登回来后会话是新抓的，这里一并把「有登录态」翻回 true，
        // 否则页面还停在「登录体育平台」卡片上。
        _hasSession.value = true
        SportsSessionStore.setMonitoring(context, true)
        _active.value = true
        IosLiveActivity.start()
        loopJob = scope.launch { runLoop(context) }
    }

    fun requestRefresh() {
        val context = platformContext()
        if (loopJob?.isActive == true) {
            wake.trySend(Unit)
        } else {
            ensureStarted(context)
        }
    }

    /** 实时活动上的「刷新」按钮：App 可能刚被系统在后台拉起来，不走开关判断。 */
    fun refreshFromIntent() {
        val context = platformContext()
        _hasSession.value = SportsSessionStore.get(context) != null
        if (!_hasSession.value) {
            IosLiveActivity.stop()
            return
        }
        if (loopJob?.isActive == true) {
            wake.trySend(Unit)
        } else {
            _active.value = true
            IosLiveActivity.start()
            loopJob = scope.launch { runLoop(context) }
        }
    }

    fun appDidEnterBackground() {
        val context = platformContext()
        // 跑完 / 没在跑就不该继续占着实时活动；在跑则留着。
        if (_snapshot.value?.isRunning != true) stop(context)
    }

    fun appDidBecomeActive() {
        val context = platformContext()
        scope.launch { syncCookies() }
        _hasSession.value = SportsSessionStore.get(context) != null
        // 只有之前真的开着监测才自动恢复；否则一进 App 就冒实时活动。
        if (_hasSession.value &&
            AppSettings.isCampusRunMonitoringEnabled(context) &&
            SportsSessionStore.isMonitoring(context)
        ) {
            ensureStarted(context)
        }
    }

    fun stop(context: PlatformContext) {
        stopLoop()
        _active.value = false
        SportsSessionStore.setMonitoring(context, false)
        IosLiveActivity.stop()
    }

    private fun stopLoop() {
        loopJob?.cancel()
        loopJob = null
    }

    /** 只结束实时活动，不改设置（没有登录态时用）。 */
    private fun stopQuietly() {
        stopLoop()
        _active.value = false
        _snapshot.value = null
        IosLiveActivity.stop()
    }

    private fun finish(context: PlatformContext) {
        _active.value = false
        SportsSessionStore.setMonitoring(context, false)
        IosLiveActivity.stop()
        loopJob = null
    }

    private suspend fun runLoop(context: PlatformContext) {
        // iOS 的 Cookie 只在内存镜像里，App 重启后是空的；不先同步回来，
        // 请求会不带 Cookie 去打平台，被当成「登录已过期」。
        syncCookies()
        while (currentCoroutineContext().isActive) {
            val snapshot = try {
                SportsRepository.load(context)
            } catch (e: CancellationException) {
                // 页面离开 / 退后台主动取消，不是平台出错，别写进 error。
                throw e
            } catch (e: Exception) {
                _snapshot.value = null
                _error.value = e.message ?: "暂时无法获取校园跑状态，请稍后重试。"
                if (SportsSessionStore.get(context) == null) {
                    _hasSession.value = false
                    finish(context)
                    return
                }
                // 平台自己说「会话已经过期」＝我们手里这份 token 已经作废，
                // 后台没有页面可以重抓，只能退回「登录体育平台」按钮让用户重登。
                // 连续两次才算，避免一次抖动就把会话清了。
                if (e is SportsAuthExpiredException && e.strong) {
                    authFailures += 1
                    if (authFailures >= MAX_AUTH_FAILURES) {
                        SportsSessionStore.clear(context)
                        authFailures = 0
                        _hasSession.value = false
                        _error.value = "体育平台登录已过期，请重新登录"
                        Diagnostics.log(context, "校园跑会话过期，已清空本地登录态待重登")
                        finish(context)
                        return
                    }
                    _error.value = "体育平台登录已过期，正在重试…"
                } else {
                    authFailures = 0
                }
                if (!screenVisible) {
                    finish(context)
                    return
                }
                pause(IDLE_INTERVAL_MS)
                continue
            }

            authFailures = 0
            _snapshot.value = snapshot
            _error.value = null
            _hasSession.value = true
            publish(snapshot)

            when {
                snapshot.isRunning -> pause(ACTIVE_INTERVAL_MS)
                snapshot.isCompleted -> {
                    // 先把完成态显示一会儿，再收掉实时活动。
                    pause(FINISHED_LINGER_MS)
                    finish(context)
                    return
                }
                !screenVisible -> {
                    finish(context)
                    return
                }
                else -> pause(IDLE_INTERVAL_MS)
            }
        }
    }

    private fun publish(snapshot: CampusRunSnapshot) {
        IosLiveActivity.update(
            distanceMeters = snapshot.distanceMeters,
            goalMeters = if (snapshot.goalMeters > 0) snapshot.goalMeters else 3000,
            isRunning = snapshot.isRunning,
            isCompleted = snapshot.isCompleted,
            status = snapshot.statusLabel
        )
    }

    private suspend fun pause(ms: Long) {
        withTimeoutOrNull(ms) { wake.receive() }
    }

    private suspend fun syncCookies() {
        runCatching { CookieBridge.syncFromPlatform() }
    }
}
