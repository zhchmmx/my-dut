package com.zhchmmx.idut

import androidx.compose.ui.window.ComposeUIViewController
import com.zhchmmx.idutmaterial.compat.*
import com.zhchmmx.idutmaterial.data.*
import com.zhchmmx.idutmaterial.ui.IosNavHub
import platform.Foundation.NSData
import com.zhchmmx.idutmaterial.compat.CrashRecord
import com.zhchmmx.idutmaterial.ui.IosRoot
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import platform.UIKit.UIViewController
import platform.WebKit.WKWebsiteDataStore

/** iosApp 的 SwiftUI 通过 MainViewControllerKt.MainViewController() 进入 Compose。 */
fun MainViewController(): UIViewController {
    // 先把 WebKit 的全局初始化钉在主线程。后台 Cookie 回调也不能直接碰
    // WKWebsiteDataStore，否则会触发 WebKit 的非主线程断言并闪退。
    WKWebsiteDataStore.defaultDataStore()
    // 旧版本留下的 NSURLSession Cookie 会和手工 Cookie 头打架，启动清一次。
    com.zhchmmx.idut.platform.CookieBridge.resetSystemCookieStore()
    // 未捕获异常写本地记录，下次启动弹出来；包是 strip 的，日志里认不出类名。
    CrashRecord.install()
    return ComposeUIViewController {
        IdutTheme { IosRoot() }
    }
}

fun installQr(renderer: (String, Int) -> NSData?) {
    renderQr = renderer
}

fun networkChanged(label: String, online: Boolean, local: Boolean, address: String?) {
    networkState.value = NetworkState(label, online, local, address)
}

fun openDestination(target: String) {
    val context = platformContext()
    AuthManager.injectSession(context)
    when {
        !AuthManager.isLoggedIn(context) -> IosNavHub.push("login")
        target == "virtual_card" -> IosNavHub.pushWeb(
            ModuleCatalog.ECARD_HOME, "出示虚拟卡", weishao = true,
            thenUrl = ModuleCatalog.ECARD_VIRTUAL_CARD, thenMatch = "openVirtualcard"
        )
        target == "schedule" || target == "ecard" -> IosNavHub.push(target)
    }
}

fun shouldRefreshMessages(): Boolean {
    val context = platformContext()
    return AuthManager.isLoggedIn(context) && AppSettings.isMessageBackgroundEnabled(context)
}

suspend fun refreshMessages() {
    if (shouldRefreshMessages()) {
        runCatching { MessageRepository.poll(platformContext(), notifyNew = true) }
    }
}
