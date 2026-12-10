package com.zhchmmx.idut

import androidx.compose.ui.window.ComposeUIViewController
import com.zhchmmx.idutmaterial.ui.IosRoot
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import platform.UIKit.UIViewController

/** iosApp 的 SwiftUI 通过 MainViewControllerKt.MainViewController() 进入 Compose。 */
fun MainViewController(): UIViewController = ComposeUIViewController {
    IdutTheme { IosRoot() }
}