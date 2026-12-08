package com.zhchmmx.idut

import androidx.compose.ui.window.ComposeUIViewController
import com.zhchmmx.idut.data.LoginBus
import com.zhchmmx.idut.ui.App
import platform.UIKit.UIViewController

/** iosApp 的 SwiftUI 通过 MainViewControllerKt.MainViewController() 进入 Compose。 */
fun MainViewController(): UIViewController {
    LoginBus.refresh()
    return ComposeUIViewController { App() }
}