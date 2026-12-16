package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.ui.theme.AppLinearProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.theme.AppIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.theme.AppTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.data.SportsProbeState
import com.zhchmmx.idutmaterial.data.SportsRepository
import com.zhchmmx.idutmaterial.data.SportsSessionScript
import com.zhchmmx.idutmaterial.data.SportsSessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.zhchmmx.idutmaterial.ui.theme.appWindowColor

/**
 * 体育平台专用 WebView（iOS）。
 *
 * Android 的 SportsWebActivity 会先试校内直连，失败切 WebVPN，并从平台页面
 * 抓 token 供原生校园跑使用。iOS 侧直接走 WebVPN 的 https 入口，省掉内网
 * 直连在移动网络下必然超时的那一步；登录成功后的 token 抓取与 Android 一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IosSportsWebScreen(route: IosRoute.SportsWeb, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(route) {
        IosWebController().apply {
            configure(
                desktop = false,
                weishao = true,
                thenUrl = null,
                thenMatch = null,
                sportsMode = true
            )
            onExternalOpenFailed = { scheme ->
                toast(context, "手机里没有能打开 ${scheme}:// 的应用")
            }
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("正在打开体育平台…") }
    var ready by remember { mutableStateOf(false) }
    var targetRequested by remember { mutableStateOf(false) }
    var targetLoaded by remember { mutableStateOf(false) }
    var targetReloads by remember { mutableStateOf(0) }
    var idleChecks by remember { mutableStateOf(0) }
    var sessionAccepted by remember { mutableStateOf(false) }
    var gatewayReloaded by remember { mutableStateOf(false) }
    var pageLogs by remember { mutableStateOf(0) }
    var usedWebVpnFallback by remember { mutableStateOf(false) }
    // 平台明确说会话过期后，最多自动重登两次；再多就交给用户手动点刷新。
    var reloginReloads by remember { mutableStateOf(0) }
    val pollJob = remember { mutableStateOf<Job?>(null) }

    // 和 Android 的 loadDirect 一致：默认先走校内直连（202.118.65.138:8081）。
    // iOS 之前无条件把它包成 WebVPN，连探活请求都要穿一层网关，
    // 网关转发超时就回 abnormal=TIMEOUT，和安卓的成功率天然不同。
    var target by remember(route.path) {
        mutableStateOf(SportsPlatform.directUrl(route.path))
    }
    var entry by remember(route.path) {
        mutableStateOf(SportsPlatform.directUrl(route.path))
    }

    fun loadTarget(delayMs: Long = 0L) {
        if (targetRequested) return
        targetRequested = true
        scope.launch {
            if (delayMs > 0) delay(delayMs)
            status = "正在打开体育平台…"
            controller.load(target)
        }
    }

    /**
     * Android 的 switchToWebVpn：先打开 WEBVPN_LOGIN 让网关把 ticket 建起来，
     * 再打被包了一层的目标。iOS 之前直接打 wrap 后的目标，跳过了建票据这一步。
     * 这里只负责打开网关登录页，目标页交给 onPageFinished 里那一段接着打，
     * 免得网关跳到 CAS 登录页时被定时任务打断。
     */
    fun switchToWebVpn(reason: String) {
        if (usedWebVpnFallback) return
        usedWebVpnFallback = true
        status = reason
        target = if (SportsPlatform.isWebVpn(entry)) entry else SportsPlatform.wrap(entry)
        targetLoaded = false
        targetReloads = 0
        targetRequested = false
        controller.load(SportsPlatform.WEBVPN_LOGIN)
    }

    /**
     * 校外直连内网 IP 时页面会一直卡在很低的进度而不报错（Android 用同一套 5 秒看门狗）。
     * 5 秒内还没落到平台页就改走校园网关。
     */
    fun armDirectWatchdog() {
        scope.launch {
            delay(5_000L)
            if (targetLoaded || sessionAccepted || usedWebVpnFallback) return@launch
            if (SportsPlatform.isWebVpn(controller.currentUrl.orEmpty())) return@launch
            switchToWebVpn("校园网直连响应慢，正在切换校园网关…")
        }
    }

    /**
     * 页面没停在体育平台时的轮询，和 Android 的 scheduleTargetCheck 一套思路：
     * 先等页面自己跳完（网关/CAS 的中间页会停好几秒），连续多轮还不动才重新请求
     * 一次入口，最多两次，之后停手让用户手动刷新。
     *
     * 之前这里每次 onPageFinished 都无条件重载入口，页面只要没落在 /mobilenew
     * 就每 1.2 秒刷一次，永远打不开。
     */
    fun scheduleTargetCheck() {
        if (targetLoaded || sessionAccepted) return
        pollJob.value?.cancel()
        pollJob.value = scope.launch {
            while (true) {
                delay(1_500L)
                if (targetLoaded || sessionAccepted) return@launch
                val current = controller.currentUrl.orEmpty()
                if (isSportsPlatformPage(current)) return@launch
                if (isSportsLoginPage(current) || controller.loading) {
                    idleChecks = 0
                    continue
                }
                idleChecks += 1
                if (idleChecks < 8) continue
                idleChecks = 0
                if (targetReloads >= 2) {
                    status = "页面没有停在体育平台，点右上角刷新重试"
                    return@launch
                }
                targetReloads += 1
                targetRequested = false
                loadTarget()
                return@launch
            }
        }
    }

    LaunchedEffect(route) {
        AuthManager.injectSession(context)
        CookieBridge.flush()
        // 和 Android 的 loadDirect 一样，先问学校服务端下发的原版入口；
        // 之前 iOS 直接拿写死的 /mobile 拼 WebVPN，平台换入口后就会白屏。
        val resolved = runCatching {
            SportsPlatform.entryUrl(context, route.path, force = true)
        }.getOrDefault(SportsPlatform.directUrl(route.path))
        entry = resolved
        // 直连地址原样打开，不再强行包成 WebVPN —— 这一步是「模仿安卓链路」的关键。
        // 只有服务端下发的入口本身就是 WebVPN 时才直接用它。
        target = resolved
        ready = true
        targetLoaded = false
        targetReloads = 0
        idleChecks = 0
        controller.load(target)
        targetRequested = true
        if (!SportsPlatform.isWebVpn(resolved)) armDirectWatchdog()
    }
    DisposableEffect(controller) {
        // 左滑返回时先让网页退历史，和返回按钮保持一致。
        IosNavHub.backInterceptor = { controller.goBack() }
        onDispose {
            IosNavHub.backInterceptor = null
            pollJob.value?.cancel()
            controller.release()
        }
    }

    controller.onPageFinished = { url ->
        // 先记落脚点：抓不到 token 和「压根没进平台页」是两回事。
        // 没有这条，日志里只剩一句「无 token」，没法判断是哪一种。
        if (pageLogs < 12) {
            pageLogs += 1
            Diagnostics.log(context, "体育平台网页落脚｜${url.take(120)}")
        }
        when {
            isSportsLoginPage(url) -> {
                status = "请完成统一身份认证登录"
                idleChecks = 0
                // 页面回到 CAS / 网关登录页＝平台已经把上一轮 token 作废了，
                // 这时候清掉旧记录是对的；等重登完成落到平台页会再抓一次新的。
                controller.clearLiveAuth()
                sessionAccepted = false
                scheduleTargetCheck()
            }

            // 只要不是登录页就抓一次。以前这里卡 isSportsPlatformPage(url)，
            // 平台把路由换成不含 /mobile 之后，正确的平台页面也会被当成「还没进去」，
            // 抓取代码一次都不跑，诊断里永远只有一句「无 token」。
            else -> {
                val platformPage = isSportsPlatformPage(url)
                if (!platformPage) {
                    // /cas/mobileCheckJump、网关门户这类中间页，不要抓：
                    // 它们的 URL 会被当成平台前缀，且此时页面自己的接口还没跑起来。
                    //
                    // 但这里也不能清 live 记录：中间页往往紧跟着就跳回平台页，
                    // 清掉等于把刚抓到的 token 和真实接口前缀扔掉，退化成拿
                    // localStorage 里的旧 token 去探活，必然「登录已过期」。
                    status = "正在跳转到体育平台…"
                } else {
                    targetLoaded = true
                    idleChecks = 0
                    status = "正在读取平台登录态…"
                    captureSession(
                        controller, context, scope, 0, sessionAccepted,
                        route, onBack, gatewayReloaded, reloginReloads,
                        onGatewayReload = {
                            gatewayReloaded = true
                            controller.reload()
                        },
                        onReloginReload = {
                            reloginReloads += 1
                            controller.reload()
                        },
                        onAccepted = {
                            sessionAccepted = true
                            status = "已连接体育平台"
                        },
                        onStatus = { status = it }
                    )
                }
            }
        }
    }
    controller.onPageError = { message ->
        if (!usedWebVpnFallback) {
            switchToWebVpn("校园网直连不可用，正在切换校园网关…")
        } else {
            status = "网页打不开：$message"
        }
    }

    Scaffold(
        containerColor = appWindowColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.statusBarsPadding(),
        topBar = {
            AppTopBar(
                title = { Text(route.title) },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    AppIconButton(onClick = {
                        if (!controller.goBack()) onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    AppIconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("刷新") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.reload()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("进入平台") },
                            leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                // 手动操作不受自动重载次数限制。
                                targetRequested = false
                                targetLoaded = false
                                targetReloads = 0
                                idleChecks = 0
                                loadTarget()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("用浏览器打开") },
                            leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.openInBrowser()
                            }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (controller.loading) {
                AppLinearProgressIndicator(
                    progress = { controller.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Box(modifier = Modifier.fillMaxSize()) {
                if (ready) {
                    IosWebView(
                        url = target,
                        controller = controller,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
            }
        }
    }
}

private fun isSportsLoginPage(url: String): Boolean =
    url.contains("/cas/login") ||
        url.contains("sso.dlut.edu.cn") ||
        url.contains("webvpn.dlut.edu.cn/login")

/** 抓取脚本会把页面里的键名一并回传，这里拼成一行方便写进诊断。 */
private fun keysOf(json: JSONObject?, key: String): String {
    val array = json?.optJSONArray(key) ?: return "-"
    return "[${(0 until array.length()).joinToString(",") { array.optString(it) }.take(180)}]"
}

private fun isSportsPlatformPage(url: String): Boolean {
    val path = url.substringBefore('?').substringBefore('#')
    return path.contains("/mobilenew/") ||
        path.endsWith("/mobilenew") ||
        path.contains("/mobile/") ||
        path.endsWith("/mobile")
}

private fun captureSession(
    controller: IosWebController,
    context: com.zhchmmx.idutmaterial.compat.PlatformContext,
    scope: kotlinx.coroutines.CoroutineScope,
    attempt: Int,
    alreadyAccepted: Boolean,
    route: IosRoute.SportsWeb,
    onBack: () -> Unit,
    gatewayReloaded: Boolean,
    reloginReloads: Int,
    onGatewayReload: () -> Unit,
    onReloginReload: () -> Unit,
    onAccepted: () -> Unit,
    onStatus: (String) -> Unit
) {
    if (alreadyAccepted) return
    // 页面还没把带 token 的请求发出来时，只是在等，不当作失败：上限到就停手等用户刷新。
    // 真正「平台拒绝且重登也救不回来」的收尾在下面的 expired 分支里做。
    if (attempt > 60) return
    // 抓不到 token 时只是在等页面把请求发出来，不能按「被平台拒绝」处理，
    // 更不能因此提前收手；只有真拿到 token 却没通过探活才提示。
    if (attempt >= 24) {
        onStatus("还没读到登录态，可点右上角刷新重试")
    }
    controller.evaluate(SportsSessionScript.SCRIPT) { raw ->
        val json = runCatching { JSONObject(raw ?: "{}") }.getOrNull()
        val token = json?.optString("token").orEmpty()
        val userId = json?.optString("userId").orEmpty()
        val apiBase = json?.optString("apiBase").orEmpty()
        val source = json?.optString("tokenSource").orEmpty().ifBlank { "storage" }
        val header = json?.optString("authHeader").orEmpty().ifBlank { "storage" }
        val userAgent = json?.optString("userAgent").orEmpty()
        val bodyKeys = json?.optString("bodyKeys").orEmpty()
        // 页面真实发出去的接口地址：apiBase 是不是拼错了，看它一眼就知道。
        val liveUrl = json?.optString("liveUrl").orEmpty()
        val recentApi = json?.optString("recentApi").orEmpty()
        val configBase = json?.optString("configBase").orEmpty()
        val liveAt = json?.optLong("authAt", 0L) ?: 0L
        val probeDetail = json?.optString("authAbnormal").orEmpty()
        // 页面自己那发请求的状态码：302 说明连页面都被网关踢回登录页。
        val authStatus = json?.optInt("authStatus", 0) ?: 0
        if (token.isBlank() || apiBase.isBlank()) {
            // 这正是最难受的一段：探活根本没发出去，日志里只有「无 token」。
            // 把页面里真实存在的键名记下来，才能判断是注入没生效、平台换了取 token 的方式，
            // 还是页面压根没加载出来。
            if (attempt == 3 || attempt == 12 || attempt == 24) {
                Diagnostics.log(
                    context,
                    "抓不到体育平台 token｜url=${json?.optString("url").orEmpty().take(100)}｜" +
                        "base=${apiBase.take(70)}｜local=${keysOf(json, "localKeys")}｜" +
                        "session=${keysOf(json, "sessionKeys")}｜" +
                        "native=${json?.optBoolean("hasNativeToken")}｜" +
                        "bodyKeys=${bodyKeys.take(80)}｜auth=${authStatus}"
                )
            }
            scope.launch {
                delay(1_500L)
                captureSession(
                    controller, context, scope, attempt + 1, alreadyAccepted,
                    route, onBack, gatewayReloaded, reloginReloads,
                    onGatewayReload, onReloginReload, onAccepted, onStatus
                )
            }
            return@evaluate
        }
        scope.launch {
            if (liveAt == 0L) {
                // 只有 localStorage 里的旧 token、页面自己的接口还没发出来时，
                // 不要立刻探活：那用的是上一轮的前缀和 ticket，必失败。
                // 等 3 秒让页面跑起来，下一轮就能拿到 live token 和真实接口地址。
                if (attempt < 12) {
                    delay(3_000L)
                    captureSession(
                        controller, context, scope, attempt + 1, alreadyAccepted,
                        route, onBack, gatewayReloaded, reloginReloads,
                        onGatewayReload, onReloginReload, onAccepted, onStatus
                    )
                    return@launch
                }
                Diagnostics.log(context, "页面自己没发出带 token 的接口请求｜api=${recentApi.take(160)}")
            }
            // WKWebView 的 Cookie 在 WebKit 自己的存储里，先同步到 HTTP 层，
            // 否则探活请求会拿着空 Cookie 去访问平台。
            CookieBridge.syncFromPlatform()
            val probe = SportsRepository.probe(context, token, userId, apiBase, userAgent)
            if (probe.state == SportsProbeState.OK) {
                SportsSessionStore.save(context, token, probe.userId, probe.apiBase, userAgent)
                Diagnostics.log(
                    context,
                    "体育平台已连接｜token=$source($header)｜${probe.detail.take(80)}"
                )
                onAccepted()
                if (route.loginMode) onBack()
            } else {
                // 把真实原因留在诊断里：是平台拒了 token，还是根本没连上接口。
                Diagnostics.log(
                    context,
                    "探活失败｜token=$source($header)｜abnormal=${probeDetail.ifBlank { "无" }}｜" +
                        "body=${bodyKeys.ifBlank { "无" }}｜page=${authStatus}｜" +
                        "cfg=${configBase.take(70)}｜api=${recentApi.take(220)}"
                )
                Diagnostics.log(
                    context,
                    "探活详情｜req=${shortPathOf(liveUrl)}｜base=${shortPathOf(apiBase)}｜" +
                        probe.detail.take(110)
                )
                // abnormal=TIMEOUT 是网关回的响应头，不是我们这边网络超时：同一秒里
                // 页面自己的请求是 200，原生连接却被网关判超时。WKWebView 拦不到页面请求，
                // 那就反过来——让页面替我们发这一发，同源、同 Cookie、同连接栈。
                // 注意 abnormal=TIMEOUT 在 probe() 里也算 REJECTED，不能按 state 跳过。
                run {
                    val uid = userId.ifBlank {
                        AuthManager.studentNumber(context).orEmpty()
                    }
                    var accepted = false
                    for (base in pageBases(apiBase)) {
                        val inPage = fetchInPageProbe(controller, base, token, uid)
                        if (inPage.passed) {
                            SportsSessionStore.save(context, token, inPage.userId, base, userAgent)
                            Diagnostics.log(
                                context,
                                "网页内请求 PASS｜uid=${inPage.userId.ifBlank { "-" }}｜" +
                                    "base=${base.take(70)}"
                            )
                            onAccepted()
                            accepted = true
                            break
                        }
                        Diagnostics.log(
                            context,
                            "网页内请求失败｜code=${inPage.code}｜abnormal=${inPage.abnormal}｜" +
                                "base=${shortPathOf(base)}｜" + inPage.body.take(60)
                        )
                    }
                    if (accepted) {
                        if (route.loginMode) onBack()
                        return@launch
                    }
                }
                // 302 = 网关不认这份会话。网页走一次完整跳转，CAS 会自动重新登录
                // 并把新票写回 WK；同步完再探一次。只自动来一次，避免无限刷新。
                val gatewayExpired = probe.detail.contains("302") || authStatus == 302
                if (gatewayExpired && !gatewayReloaded) {
                    onStatus("校园网关登录已过期，正在自动重新登录…")
                    onGatewayReload()
                    delay(6_000L)
                    captureSession(
                        controller, context, scope, attempt + 1, alreadyAccepted,
                        route, onBack, true, reloginReloads,
                        onGatewayReload, onReloginReload, onAccepted, onStatus
                    )
                    return@launch
                }
                // 平台自己说「会话已经过期」＝ 手上这份 token 已经作废，页面再发也只会被拒。
                // 对齐安卓的做法：清掉抓到的旧值，整页重新走一次 CAS（有票会自动过），
                // 再抓新签发的 token。自动重登两次仍失败，就清掉本地会话退回
                // 「登录体育平台」按钮，让用户手动重登——这是最后兜底。
                val tokenExpired = probe.detail.contains("过期") ||
                    probe.detail.contains("重新登录") ||
                    probe.detail.contains("鉴权") ||
                    probeDetail.contains("过期")
                if (tokenExpired) {
                    controller.clearLiveAuth()
                    if (reloginReloads < 2) {
                        onStatus("体育平台登录已过期，正在自动重新登录…（第 ${reloginReloads + 1} 次）")
                        Diagnostics.log(context, "会话过期，触发自动重登｜第 ${reloginReloads + 1} 次")
                        onReloginReload()
                        delay(8_000L)
                        captureSession(
                            controller, context, scope, attempt + 1, alreadyAccepted,
                            route, onBack, gatewayReloaded, reloginReloads + 1,
                            onGatewayReload, onReloginReload, onAccepted, onStatus
                        )
                        return@launch
                    }
                    Diagnostics.log(context, "自动重登仍失败，退回手动登录")
                    SportsSessionStore.clear(context)
                    onStatus("体育平台登录已过期，请重新登录")
                    onBack()
                    return@launch
                }
                delay(if (probe.state == SportsProbeState.REJECTED) 3_000L else 1_500L)
                captureSession(
                    controller, context, scope, attempt + 1, alreadyAccepted,
                    route, onBack, gatewayReloaded, reloginReloads,
                    onGatewayReload, onReloginReload, onAccepted, onStatus
                )
            }
        }
    }
}

private class InPageProbe(
    val passed: Boolean,
    val userId: String,
    val code: Int,
    val abnormal: String,
    val body: String
)

/**
 * 让当前页面用 fetch 发一次 findExeRule，头和请求体与原生 post() 完全一致。
 * 不带 Cookie 头（浏览器禁止手动设置，credentials:'include' 会自动带上），
 * 也不带 User-Agent（WebKit 忽略，页面自己的 UA 就是抓到的那一个）。
 */
private suspend fun fetchInPageProbe(
    controller: IosWebController,
    apiBase: String,
    token: String,
    userId: String
): InPageProbe {
    val rawToken = token.trim().removePrefix("Bearer ").trim()
    val headersJson = JSONObject().apply {
        put("Content-Type", "application/json;charset=UTF-8")
        put("Accept", "application/json, text/plain, */*")
        put("X-Requested-With", "XMLHttpRequest")
        put("Authorization", token.trim())
        put("tokenMobile", rawToken)
        put("token", rawToken)
    }.toString()
    val params = mapOf("userId" to userId)
    val body = JSONObject().apply {
        if (userId.isNotBlank()) put("userId", userId)
        put("sign", SportsPlatform.sign(params))
    }.toString()
    val requestUrl = apiBase.trimEnd('/') + "/extExercise/findExeRule"
    val raw = withTimeoutOrNull(40_000L) {
        suspendCancellableCoroutine<String?> { cont ->
            controller.fetchInPage(requestUrl, headersJson, body) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }
    } ?: return InPageProbe(false, userId, -1, "", "网页内没有回包｜$requestUrl")
    val json = runCatching { JSONObject(raw) }.getOrNull()
        ?: return InPageProbe(false, userId, -1, "", raw.take(80) + "｜" + requestUrl)
    val code = json.optInt("code", -1)
    val abnormal = json.optString("abnormal").orEmpty()
    val text = json.optString("body").orEmpty()
    val status = runCatching { JSONObject(text).optString("status") }.getOrNull().orEmpty()
    return InPageProbe(status == "PASS", userId, code, abnormal, text)
}

/** 从页面真实请求前缀出发，依次试它自己、网关根、/mobile/、/mobilenew/。 */
private fun pageBases(apiBase: String): List<String> {
    val normalized = apiBase.trimEnd('/') + "/"
    val root = when {
        normalized.contains("/mobilenew/") ->
            normalized.substringBefore("/mobilenew/").trimEnd('/') + "/"
        normalized.contains("/mobile/") ->
            normalized.substringBefore("/mobile/").trimEnd('/') + "/"
        else -> normalized
    }
    return listOf(
        normalized,
        root,
        root + "mobile/",
        root + "mobilenew/",
        root + "serviceGui/"
    ).distinct()
}

/** 去掉网关包装前缀，诊断里只留平台自己的路径。 */
private fun shortPathOf(url: String): String {
    val path = url.substringAfter("://", url)
    val idx = path.indexOf("/", path.indexOf("/") + 1)
    val rest = if (idx >= 0) path.substring(idx) else path
    val m = Regex("^/(https?-[0-9]+)/([0-9a-f]{32,})(/.*)?$", RegexOption.IGNORE_CASE).find(rest)
    return if (m != null) (m.groupValues[3].ifBlank { "/" }) else rest
}
