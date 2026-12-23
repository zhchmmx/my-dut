package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.WebHost
import com.zhchmmx.idutmaterial.compat.clipboardSet
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.WebDiagnostics

/**
 * iOS 的 Compose 根层调试入口。
 *
 * Android 侧沿用原生 decorView 浮层；iOS 没有 Activity/decorView，直接在
 * Compose 根节点盖一个按钮，所有原生页、Web 页和设置页都能看到。
 */
@Composable
fun BoxScope.IosDebugButton() {
    val context = LocalContext.current
    if (!Diagnostics.enabled(context)) return

    ExtendedFloatingActionButton(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 96.dp),
        text = { Text("诊断") },
        icon = { Icon(Icons.Outlined.BugReport, contentDescription = null) },
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        onClick = {
            WebDiagnostics.refreshThen {
                val text = Diagnostics.snapshot(context, WebHost.INSTANCE)
                clipboardSet(context, "My大工诊断", text)
                toast(context, "诊断信息已复制")
            }
        }
    )
}
