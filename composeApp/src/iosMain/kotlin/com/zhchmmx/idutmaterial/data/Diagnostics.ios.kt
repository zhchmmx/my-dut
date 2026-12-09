package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.WebHost

actual object DebugOverlay {
    actual fun attach(activity: WebHost) {
        // iOS 侧诊断入口后续接 SwiftUI 调试页。
    }
}
