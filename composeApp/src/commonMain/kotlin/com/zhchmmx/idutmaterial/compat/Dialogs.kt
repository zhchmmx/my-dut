package com.zhchmmx.idutmaterial.compat

import androidx.compose.ui.window.DialogProperties

/** 全屏 bleed 对话框属性：Android 保留 decorFitsSystemWindows=false，iOS 用平台默认。 */
expect fun edgeToEdgeDialogProperties(): DialogProperties
