package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.ui.theme.AppLinearProgressIndicator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Language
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
import com.zhchmmx.idutmaterial.ui.theme.AppTextButton
import com.zhchmmx.idutmaterial.ui.theme.AppTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idutmaterial.compat.CrashRecordDialog
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.refreshIosNotificationStatus
import com.zhchmmx.idutmaterial.compat.requestNotificationPermission
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.notification.ReminderScheduler
import com.zhchmmx.idutmaterial.ui.theme.appWindowColor

/** iOS 共享路由栈：Android 用 Activity intent，iOS 在这里压栈/弹栈。 */
sealed interface IosRoute {
    data class Native(val id: String) : IosRoute
    data class Web(
        val url: String,
        val title: String,
        val desktop: Boolean,
        val weishao: Boolean,
        val thenUrl: String?,
        val thenMatch: String?
    ) : IosRoute

    /** 体育平台的直连/WebVPN 页面；登录模式成功后会自行出栈。 */
    data class SportsWeb(
        val path: String,
        val title: String,
        val loginMode: Boolean
    ) : IosRoute

    data object Login : IosRoute
    data object AllServices : IosRoute
    data object Settings : IosRoute
}

object IosNavHub {
    val stack = mutableStateListOf<IosRoute>()

    fun push(route: IosRoute) { stack.add(route) }

    fun push(routeId: String) {
        when (routeId) {
            "settings" -> push(IosRoute.Settings)
            "login" -> push(IosRoute.Login)
            "all_services" -> push(IosRoute.AllServices)
            else -> push(IosRoute.Native(routeId))
        }
    }

    fun pushWeb(
        url: String,
        title: String,
        desktop: Boolean = false,
        weishao: Boolean = false,
        thenUrl: String? = null,
        thenMatch: String? = null
    ) {
        push(IosRoute.Web(url, title, desktop, weishao, thenUrl, thenMatch))
    }

    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }

    /**
     * Web 页面注册的返回拦截：返回 true 表示已被网页历史消费，页面不出栈。
     * 只在对应页面在场时有效，页面销毁时必须清掉。
     */
    var backInterceptor: (() -> Boolean)? = null

    /** 左滑返回 / 手势返回统一入口：先问网页，再出栈。 */
    fun requestBack() {
        if (backInterceptor?.invoke() != true) pop()
    }
}

actual class Navigator {
    actual fun openNative(id: String) {
        when (id) {
            "campus_run" -> IosNavHub.push(IosRoute.Native("campus_run"))
            "physique" -> IosNavHub.push(
                IosRoute.SportsWeb(SportsPlatform.PATH_PHYSIQUE, "体质测评", loginMode = false)
            )
            else -> IosNavHub.push(IosRoute.Native(id))
        }
    }

    actual fun openLogin() { IosNavHub.push(IosRoute.Login) }

    actual fun openAllServices() { IosNavHub.push(IosRoute.AllServices) }

    actual fun openWeb(
        url: String,
        title: String,
        desktop: Boolean,
        weishao: Boolean,
        thenUrl: String?,
        thenMatch: String?
    ) {
        IosNavHub.push(IosRoute.Web(url, title, desktop, weishao, thenUrl, thenMatch))
    }
}

/** iOS 根视图：栈空时是原版四 Tab 首页，否则渲染栈顶页面。 */
@Composable
fun IosRoot() {
    val context = LocalContext.current

    // 和 Android 的 MainActivity 对齐：启动后申请一次通知权限，并刷新设置页显示的状态。
    LaunchedEffect(Unit) {
        requestNotificationPermission(context)
        refreshIosNotificationStatus()
        ReminderScheduler.onAppStart(context)
    }

    Box(Modifier.fillMaxSize()) {
        IosRootContent()
        IosDebugButton()
        CrashRecordDialog()
    }
}

@Composable
private fun IosRootContent() {
    val stack = IosNavHub.stack
    if (stack.isEmpty()) {
        AppRoot(navigator = Navigator())
        return
    }
    val navigator = Navigator()
    val back = { IosNavHub.pop() }
    IosSwipeBack {
    when (val route = stack.last()) {
        is IosRoute.Native -> when (route.id) {
            "schedule" -> ScheduleHost(navigator, back)
            "exam" -> ExamHost(navigator, back)
            "ecard" -> CardHost(navigator, back)
            "network" -> NetworkHost(navigator, back)
            "virtual_card" -> VirtualCardHost(navigator, back)
            "campus_run" -> IosCampusRunHost(navigator, back)
            "settings" -> SettingsScreen(back)
            else -> AppRoot(navigator)
        }
        is IosRoute.Login -> LoginScreen(
            onBack = back,
            onWebLogin = {
                IosNavHub.pushWeb(
                    "${ModuleCatalog.SSO_LOGIN}?service=" +
                        com.zhchmmx.idutmaterial.compat.URLEncoder.encode(ModuleCatalog.EHALL, "UTF-8"),
                    "统一身份认证"
                )
            },
            onSuccess = { IosNavHub.pop() }
        )
        is IosRoute.AllServices -> AllServicesHost(navigator, back)
        is IosRoute.Settings -> SettingsScreen(back)
        is IosRoute.Web -> IosWebScreen(route, back)
        is IosRoute.SportsWeb -> IosSportsWebScreen(route, back)
    }
    }
}

/** 左边缘手势响应区宽度。 */
private val EDGE_WIDTH = 28.dp

/**
 * iOS 左边缘右滑返回。
 *
 * 只有在屏幕左侧约 28dp 内起手才接管；接管前不消费任何事件，所以左上角返回按钮、
 * 列表滚动、网页里的横向操作都照常工作。滑过 1/3 屏宽松手即返回，否则回弹。
 */
@Composable
private fun IosSwipeBack(content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var animating by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    val shown = if (animating) offset.value else dragPx

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .onSizeChanged { widthPx = it.width.toFloat() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = shown }
        ) {
            content()
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(EDGE_WIDTH)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    val edge = with(density) { EDGE_WIDTH.toPx() }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.position.x > edge || animating) return@awaitEachGesture

                        var dx = 0f
                        var dy = 0f
                        var dragging = false
                        var aborted = false
                        var released = false
                        while (!released) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                aborted = true
                                released = true
                                continue
                            }
                            if (!change.pressed) {
                                released = true
                                continue
                            }
                            val delta = change.positionChange()
                            dx += delta.x
                            dy += delta.y
                            if (!dragging) {
                                if (kotlin.math.abs(dy) > viewConfiguration.touchSlop &&
                                    kotlin.math.abs(dy) > kotlin.math.abs(dx)
                                ) {
                                    aborted = true
                                    released = true
                                    continue
                                }
                                if (dx <= viewConfiguration.touchSlop) continue
                                dragging = true
                            }
                            change.consume()
                            dragPx = dx.coerceIn(0f, widthPx)
                        }

                        if (!dragging) return@awaitEachGesture
                        val commit = !aborted && widthPx > 0f && dx > widthPx / 3f
                        val from = dragPx
                        // 手势作用域里不能调挂起函数，动画交给外部协程。
                        scope.launch {
                            animating = true
                            offset.snapTo(from)
                            if (commit) {
                                offset.animateTo(widthPx, tween(200))
                                IosNavHub.requestBack()
                            } else {
                                offset.animateTo(0f, tween(180))
                            }
                            offset.snapTo(0f)
                            dragPx = 0f
                            animating = false
                        }
                    }
                }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosWebScreen(route: IosRoute.Web, onBack: () -> Unit) {
    val context = LocalContext.current
    val controller = remember(route.url) {
        IosWebController().apply {
            configure(route.desktop, route.weishao, route.thenUrl, route.thenMatch)
            onExternalOpenFailed = { scheme ->
                toast(context, "手机里没有能打开 ${scheme}:// 的应用")
            }
            onCardTargetMissing = {
                toast(context, "没有找到带参数的入口，请在玉兰卡首页里点充值/流水")
            }
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(route.url) {
        // Android 的 WebActivity 在加载首屏前会注入 Cookie；iOS 必须同样先做，
        // 否则玉兰卡/教务这类依赖 CAS 会话的页面会直接跳到 404 或登录页。
        AuthManager.injectSession(context)
        // WKHTTPCookieStore 是异步写入；等 Cookie 真正落盘再加载首屏，
        // 否则玉兰卡/教务会拿着空会话直接跳到 404 或登录页。
        CookieBridge.flush()
        ready = true
        controller.load(route.url)
    }
    DisposableEffect(controller) {
        // 左滑返回时先让网页退历史，和返回按钮、Activity 行为保持一致。
        IosNavHub.backInterceptor = { controller.goBack() }
        onDispose {
            IosNavHub.backInterceptor = null
            controller.release()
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
                        // 和 Android 的系统返回一致：先退网页历史，再退页面。
                        if (!controller.goBack()) onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    AppIconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("刷新") },
                            leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.reload()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (controller.desktop) "手机版" else "桌面版") },
                            leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.setDesktop(!controller.desktop)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("在浏览器打开") },
                            leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.openInBrowser()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("用 WebVPN 打开") },
                            leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                controller.openWithWebVpn()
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
            Box(modifier = Modifier.fillMaxSize()) {
                if (ready) {
                    IosWebView(
                        url = route.url,
                        controller = controller,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                controller.errorText?.let { error ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "网页暂时打不开\n$error",
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        AppTextButton(onClick = { controller.reload() }) { Text("重试") }
                        AppTextButton(onClick = { controller.openInBrowser() }) { Text("用浏览器打开") }
                    }
                }
            }
        }
    }
}
