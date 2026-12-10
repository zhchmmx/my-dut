package com.zhchmmx.idutmaterial.compat

import androidx.compose.ui.window.DialogProperties

actual fun edgeToEdgeDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
