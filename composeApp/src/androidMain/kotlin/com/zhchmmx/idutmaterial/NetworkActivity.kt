package com.zhchmmx.idutmaterial

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.Campus
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.ui.NetworkScreen
import com.zhchmmx.idutmaterial.ui.NetworkUiState
import com.zhchmmx.idutmaterial.web.NetworkWebReader
import com.zhchmmx.idutmaterial.web.PanjinLogin
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 原生网络自助页：显示本月已用流量、剩余流量和网费余额。
 * 右上角保留网页版入口，充值、断网等操作仍交给官方页面。
 */
class NetworkActivity : ComponentActivity() {

    private var state by mutableStateOf<NetworkUiState>(NetworkUiState.Loading)
    private var campus by mutableStateOf(Campus.MAIN)
    private var webReader: NetworkWebReader? = null
    private var loadJob: Job? = null
    private var generation = 0
    private var resumedOnce = false
    private var lastAutoRefreshAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        campus = AppSettings.campus(this)
        setContent {
            IdutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NetworkScreen(
                        campus = campus,
                        state = state,
                        showNetPay = campus != Campus.PANJIN,
                        onBack = { finish() },
                        onRefresh = { if (webReader == null) load() },
                        onLogin = {
                            startActivity(
                                Intent(this@NetworkActivity, LoginActivity::class.java)
                            )
                        },
                        onOpenWeb = {
                            AuthManager.injectSession(this@NetworkActivity)
                            openWeb(
                                this@NetworkActivity,
                                if (campus == Campus.PANJIN) ModuleCatalog.PANJIN_NETWORK_SELF
                                else ModuleCatalog.NETWORK_SELF,
                                "网络自助（网页版）",
                                false
                            )
                        },
                        onNetPay = {
                            AuthManager.injectSession(this@NetworkActivity)
                            openWeb(
                                this@NetworkActivity,
                                ModuleCatalog.ECARD_HOME,
                                "网费充值",
                                weishao = true,
                                thenUrl = ModuleCatalog.ECARD_NETPAY,
                                thenMatch = "openNetPay"
                            )
                        }
                    )
                }
            }
        }
        load()
    }

    override fun onResume() {
        super.onResume()
        val current = AppSettings.campus(this)
        if (current != campus) {
            campus = current
            load()
            return
        }
        val now = System.currentTimeMillis()
        if (resumedOnce && webReader == null && now - lastAutoRefreshAt >= 30_000L) {
            load()
        }
        resumedOnce = true
    }

    override fun onDestroy() {
        generation += 1
        loadJob?.cancel()
        loadJob = null
        webReader?.cancel()
        webReader = null
        super.onDestroy()
    }

    /**
     * 同一时间只允许一个刷新任务。旧请求即使晚回来，也会因为 generation 不一致
     * 被丢掉，不会覆盖用户刚刷新出来的新数据。
     */
    private fun load() {
        generation += 1
        val current = generation
        lastAutoRefreshAt = System.currentTimeMillis()
        loadJob?.cancel()
        webReader?.cancel()
        webReader = null

        NetworkRepository.cached(this, campus)?.let {
            state = NetworkUiState.Content(it, fromCache = true, refreshing = true)
        } ?: run {
            state = NetworkUiState.Loading
        }

        loadJob = lifecycleScope.launch {
            if (campus == Campus.PANJIN) {
                val result = PanjinLogin.fetch(this@NetworkActivity, this@NetworkActivity)
                if (current != generation) return@launch
                when (result) {
                    is NetworkRepository.Result.Ok -> {
                        NetworkRepository.cache(this@NetworkActivity, result.status)
                        state = NetworkUiState.Content(result.status)
                    }

                    is NetworkRepository.Result.NeedLogin -> {
                        val cache = NetworkRepository.cached(this@NetworkActivity, campus)
                        state = if (cache != null) {
                            NetworkUiState.Content(
                                cache, fromCache = true,
                                needLogin = true, notice = result.message
                            )
                        } else {
                            NetworkUiState.Failure(result.message, needLogin = true)
                        }
                    }

                    is NetworkRepository.Result.Error -> {
                        val cache = NetworkRepository.cached(this@NetworkActivity, campus)
                        state = if (cache != null) {
                            NetworkUiState.Content(cache, fromCache = true, notice = result.message)
                        } else {
                            NetworkUiState.Failure(result.message)
                        }
                    }
                }
                return@launch
            }

            val result = withContext(Dispatchers.IO) {
                NetworkRepository.load(this@NetworkActivity)
            }
            if (current != generation) return@launch
            when (result) {
                is NetworkRepository.Result.Ok -> {
                    val stable = NetworkRepository.stabilize(
                        this@NetworkActivity,
                        result.status
                    )
                    NetworkRepository.cache(this@NetworkActivity, stable)
                    state = NetworkUiState.Content(
                        stable,
                        fromCache = stable !== result.status
                    )
                }

                is NetworkRepository.Result.NeedLogin -> {
                    NetworkRepository.cached(this@NetworkActivity, campus)?.let {
                        state = NetworkUiState.Content(
                            it, fromCache = true,
                            needLogin = true, notice = result.message
                        )
                    } ?: run {
                        state = NetworkUiState.Failure(result.message, needLogin = true)
                    }
                }

                is NetworkRepository.Result.Error -> {
                    com.zhchmmx.idutmaterial.data.Diagnostics.log(
                        this@NetworkActivity,
                        "网络页：直连失败，转网页兜底"
                    )
                    NetworkRepository.cached(this@NetworkActivity, campus)?.let {
                        // 网页兜底还在进行中，先按「正在同步」显示，失败后 loadViaWeb 再给提示。
                        state = NetworkUiState.Content(it, fromCache = true, refreshing = true)
                    } ?: run {
                        state = NetworkUiState.Loading
                    }
                    loadViaWeb(current)
                }
            }
        }
    }

    private fun loadViaWeb(generationAtStart: Int) {
        if (webReader != null) return
        val reader = NetworkWebReader(
            activity = this,
            onResult = result@ { status ->
                if (generationAtStart != generation) return@result
                val stable = NetworkRepository.stabilize(this, status)
                NetworkRepository.cache(this, stable)
                state = NetworkUiState.Content(
                    stable,
                    fromCache = stable !== status
                )
                webReader = null
            },
            onFailure = failure@ { message ->
                if (generationAtStart != generation) return@failure
                val cache = NetworkRepository.cached(this, campus)
                state = if (cache != null) {
                    NetworkUiState.Content(cache, fromCache = true, notice = message)
                } else {
                    NetworkUiState.Failure(message)
                }
                webReader = null
            }
        )
        webReader = reader
        reader.start()
    }
}
