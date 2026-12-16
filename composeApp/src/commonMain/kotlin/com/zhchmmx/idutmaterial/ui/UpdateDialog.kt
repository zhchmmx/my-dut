package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.ui.theme.AppLinearProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.zhchmmx.idutmaterial.ui.theme.AppAlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.theme.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.UpdateInfo
import com.zhchmmx.idutmaterial.data.UpdateUiState
import com.zhchmmx.idutmaterial.data.platformSupportsSilentUpdate

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDownload: (UpdateInfo) -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        UpdateUiState.Idle, UpdateUiState.Checking -> Unit

        is UpdateUiState.Available -> AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("发现新版本 ${state.info.version}") },
            text = {
                Column {
                    Text(
                        text = "当前版本 ${com.zhchmmx.idutmaterial.data.AppInfo.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.info.releaseNotes
                            .ifBlank { "新版本已发布。" }
                            .take(600),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                AppTextButton(onClick = { onDownload(state.info) }) {
                    Text(if (platformSupportsSilentUpdate) "下载并安装" else "前往下载")
                }
            },
            dismissButton = {
                AppTextButton(onClick = onDismiss) { Text("稍后") }
            }
        )

        is UpdateUiState.Downloading -> AppAlertDialog(
            onDismissRequest = {},
            title = { Text("正在下载更新") },
            text = {
                Column {
                    Text(
                        text = if (state.percent >= 0) {
                            "My大工 ${state.version} · ${state.percent}%"
                        } else {
                            "My大工 ${state.version} · 正在下载"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    if (state.percent >= 0) {
                        AppLinearProgressIndicator(
                            progress = { state.percent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        AppLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {}
        )

        is UpdateUiState.NoUpdate -> AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("已是最新版本") },
            text = {
                Text(
                    "当前版本 ${com.zhchmmx.idutmaterial.data.AppInfo.VERSION_NAME}，GitHub Release 上暂未发现更新的版本。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                AppTextButton(onClick = onDismiss) { Text("知道了") }
            }
        )

        is UpdateUiState.Error -> AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("更新没有完成") },
            text = {
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                AppTextButton(onClick = onDismiss) { Text("知道了") }
            }
        )
    }
}
