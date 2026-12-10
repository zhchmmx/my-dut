package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import com.zhchmmx.idut.ui.PlatformWebView
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.notification.ReminderScheduler
import com.zhchmmx.idutmaterial.compat.refreshIosNotificationStatus
import com.zhchmmx.idutmaterial.compat.requestNotificationPermission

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
    fun pushWeb(url: String, title: String, desktop: Boolean = false, weishao: Boolean = false) {
        push(IosRoute.Web(url, title, desktop, weishao, null, null))
    }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

actual class Navigator {
    actual fun openNative(id: String) {
        when (id) {
            "campus_run" -> IosNavHub.pushWeb(
                SportsPlatform.webVpnUrl(SportsPlatform.PATH_RUN),
                "校园跑网页版"
            )
            "smart_xuegong" -> IosNavHub.push(IosRoute.Native("smart_xuegong"))
            "physique" -> IosNavHub.pushWeb(
                SportsPlatform.webVpnUrl(SportsPlatform.PATH_PHYSIQUE),
                "体质测评"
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
    when (val route = stack.last()) {
        is IosRoute.Native -> when (route.id) {
            "schedule" -> ScheduleHost(navigator, back)
            "exam" -> ExamHost(navigator, back)
            "ecard" -> CardHost(navigator, back)
            "network" -> NetworkHost(navigator, back)
            "virtual_card" -> VirtualCardHost(navigator, back)
            "smart_xuegong" -> SmartXuegongHost(navigator, back)
            "settings" -> com.zhchmmx.idutmaterial.ui.SettingsScreen(back)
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosWebScreen(route: IosRoute.Web, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        PlatformWebView(
            url = route.url,
            modifier = Modifier.fillMaxSize().padding(padding)
        )
    }
}