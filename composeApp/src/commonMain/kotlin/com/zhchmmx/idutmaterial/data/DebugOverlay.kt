package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.WebHost

/** 右下角「复制诊断」按钮：Android 挂原生浮层，iOS 暂不提供。 */
expect object DebugOverlay {
    fun attach(activity: WebHost)
}
