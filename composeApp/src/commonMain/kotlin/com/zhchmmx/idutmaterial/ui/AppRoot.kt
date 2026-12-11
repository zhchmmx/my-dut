package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.awaitFirstFrame
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.CampusModule
import com.zhchmmx.idutmaterial.data.HomeShortcutStore
import com.zhchmmx.idutmaterial.data.LoginBus
import com.zhchmmx.idutmaterial.data.MessageRepository
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.OfficialAppRepository
import com.zhchmmx.idutmaterial.data.OfficialServiceBootstrap
import com.zhchmmx.idutmaterial.data.OfficialServiceStore
import com.zhchmmx.idutmaterial.data.SchoolAppRepository
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.data.UpdateManager
import com.zhchmmx.idutmaterial.data.platformSupportsSilentUpdate
import com.zhchmmx.idutmaterial.ui.theme.AppBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 页面跳转的平台桥：Android 走原版 Activity intent，iOS 走共享路由栈。 */
expect class Navigator {
    fun openNative(id: String)
    fun openLogin()
    fun openAllServices()
    fun openWeb(
        url: String,
        title: String,
        desktop: Boolean = false,
        weishao: Boolean = false,
        thenUrl: String? = null,
        thenMatch: String? = null
    )
}

/**
 * 原版 MainActivity.AppRoot 原样迁入 common：底部四 Tab + 首页/消息/服务/我的。
 */
@Composable
fun AppRoot(navigator: Navigator, startTab: Int = 0) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(startTab) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var unreadCount by remember {
        mutableIntStateOf(MessageRepository.cached(context).count { !it.isRead })
    }
    val loggedIn by LoginBus.state.collectAsState()
    val updateState by UpdateManager.state.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // 首帧之后再做网络/初始化，避免冷启动时把启动页拖住。
        awaitFirstFrame()
        UpdateManager.check(context, manual = false)
        // 先拿上次缓存的学校服务列表补默认入口，不联网、不拖首屏。
        if (OfficialServiceBootstrap.seedFromCache(context) > 0) refreshKey += 1
    }
    LaunchedEffect(Unit) {
        // CookieManager / WebView 首次初始化可能耗时数百毫秒到数秒，必须等首帧绘制完。
        awaitFirstFrame()
        AuthManager.injectSession(context)
        LoginBus.refresh(context)
        // 应用在前台时每分钟同步一次消息；后台由平台调度兜底。
        while (true) {
            runCatching { MessageRepository.poll(context, notifyNew = true) }
                .onSuccess { unreadCount = it.unreadCount }
            delay(60_000L)
        }
    }

    // 登录后顺手缓存原版服务端的“成绩查询”入口，之后点成绩可以直接开网页。
    // 顺便把学校原版服务列表拉一次，确保五个默认入口不是只在“全部服务”页才出现。
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            runCatching {
                SchoolAppRepository.resolve(
                    context = context,
                    keywords = listOf("成绩查询", "成绩"),
                    cacheKey = "grade_query",
                    force = false
                )
            }
            runCatching {
                val result = OfficialAppRepository.load(context, force = false)
                if (result is com.zhchmmx.idutmaterial.data.OfficialAppResult.Ok) {
                    if (OfficialServiceBootstrap.seed(
                            context,
                            result.entries,
                            markDone = !result.fromCache
                        ) > 0
                    ) refreshKey += 1
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                LoginBus.refresh(context)
                refreshKey += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openModule: (CampusModule) -> Unit = { module ->
        if (module.id == "schedule") {
            navigator.openNative("schedule")
        } else if (module.id == "score") {
            // 成绩不再进入原生页：能拿到原版服务端入口就直接打开，
            // 没有缓存时打开教务成绩网页；不在点击后等待联网解析。
            val cached = SchoolAppRepository.cached(context, "grade_query")
            val url = if (cached != null) {
                SportsPlatform.officialUrl(
                    raw = cached.url,
                    type = cached.type,
                    verify = AuthManager.verify(context)
                )
            } else {
                ModuleCatalog.GRADE_URL
            }
            AuthManager.injectSession(context)
            navigator.openWeb(
                url = url,
                title = "成绩查询",
                desktop = cached == null
            )
        } else if (module.id == "exam") {
            navigator.openNative("exam")
        } else if (module.id == "ecard") {
            navigator.openNative("ecard")
        } else if (module.id == "network") {
            navigator.openNative("network")
        } else if (module.id == "campus_run") {
            navigator.openNative("campus_run")
        } else if (module.id == "physique") {
            // 原版走 SportsWebActivity（MODE_VIEW + PATH_PHYSIQUE）：
            // 它负责直连/网关切换、CAS 换票注入和平台会话捕获。
            // 之前误改成 openWeb 且把裸路径当 URL，必然「网页打不开」。
            navigator.openNative("physique")
        } else if (module.id == "campus_map") {
            // 地图走自带入口，不碰原版服务；定位由网页桥接管。
            navigator.openWeb(module.url, module.name)
        } else if (module.isOfficial) {
            AuthManager.injectSession(context)
            val url = SportsPlatform.officialUrl(
                raw = module.url,
                type = module.officialType,
                verify = AuthManager.verify(context)
            )
            navigator.openWeb(
                url = url,
                title = module.name,
                desktop = module.desktopMode,
                weishao = true
            )
        } else {
            AuthManager.injectSession(context)
            navigator.openWeb(module.url, module.name, module.desktopMode)
        }
    }

    val openLogin: () -> Unit = { navigator.openLogin() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text("首页") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            if (unreadCount > 99) "99+"
                                            else unreadCount.toString()
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.MailOutline, contentDescription = null)
                        }
                    },
                    label = { Text("消息") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Outlined.Widgets, contentDescription = null) },
                    label = { Text("服务") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    label = { Text("我的") }
                )
            }
        }
    ) { innerPadding ->
        AppBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    loggedIn = loggedIn,
                    refreshKey = refreshKey,
                    onOpenModule = openModule,
                    onLogin = openLogin
                )

                1 -> MessagesScreen(
                    refreshKey = refreshKey,
                    onLogin = openLogin,
                    onUnreadCountChange = { unreadCount = it }
                )

                2 -> ServicesScreen(
                    refreshKey = refreshKey,
                    onOpenModule = openModule,
                    onRemoveOfficial = { module ->
                        OfficialServiceStore.remove(context, module.id)
                        HomeShortcutStore.save(
                            context,
                            HomeShortcutStore.load(context) - module.id
                        )
                        refreshKey += 1
                        toast(context, "已从服务列表移除")
                    },
                    onOpenAllServices = { navigator.openAllServices() }
                )

                else -> ProfileScreen(
                    loggedIn = loggedIn,
                    onLogin = openLogin,
                    onLoggedOut = { /* LoginBus 已自动刷新 */ },
                    onCheckUpdate = {
                        scope.launch { UpdateManager.check(context, manual = true) }
                    }
                )
            }
        }
    }

    UpdateDialog(
        state = updateState,
        onDownload = { info ->
            // iOS 没有自动安装渠道：直接带用户去 Release 页，不走下载流程。
            if (platformSupportsSilentUpdate) {
                UpdateManager.download(context, info)
            } else {
                UpdateManager.openReleasePage(context, info)
            }
        },
        onDismiss = UpdateManager::dismiss
    )
}