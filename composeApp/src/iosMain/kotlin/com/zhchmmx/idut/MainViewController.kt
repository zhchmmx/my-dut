package com.zhchmmx.idut

import androidx.compose.ui.window.ComposeUIViewController
import com.zhchmmx.idutmaterial.ui.IosRoot
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import platform.UIKit.UIViewController
import platform.WebKit.WKWebsiteDataStore

/** iosApp 的 SwiftUI 通过 MainViewControllerKt.MainViewController() 进入 Compose。 */
fun MainViewController(): UIViewController {
    // 先把 WebKit 的全局初始化钉在主线程。后台 Cookie 回调也不能直接碰
    // WKWebsiteDataStore，否则会触发 WebKit 的非主线程断言并闪退。
    WKWebsiteDataStore.defaultDataStore()
    return ComposeUIViewController {
        IdutTheme { IosRoot() }
    }
}