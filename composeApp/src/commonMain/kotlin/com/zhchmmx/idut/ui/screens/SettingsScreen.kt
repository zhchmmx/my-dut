package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.AppSettings
import com.zhchmmx.idut.data.AuthManager
import com.zhchmmx.idut.data.Diagnostics
import com.zhchmmx.idut.data.MessageRepository
import com.zhchmmx.idut.ui.ScreenScaffold
import com.zhchmmx.idut.ui.theme.Appearance
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    accentIndex: Int,
    darkMode: String,
    onAccentChange: (Int) -> Unit,
    onDarkModeChange: (String) -> Unit,
    onLoggedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var courseReminder by remember { mutableStateOf(AppSettings.isCourseReminderEnabled()) }
    var examReminder by remember { mutableStateOf(AppSettings.isExamReminderEnabled()) }
    var messageNotify by remember { mutableStateOf(AppSettings.isMessageNotifyEnabled()) }
    var diagEnabled by remember { mutableStateOf(Diagnostics.enabled()) }
    var showLog by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var logged by remember { mutableStateOf(AuthManager.isLoggedIn()) }

    ScreenScaffold(title = "设置", onBack = onBack) { modifier ->
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("账号", style = MaterialTheme.typography.titleMedium)
                        if (logged) {
                            Text(
                                listOfNotNull(
                                    AuthManager.displayName(),
                                    AuthManager.studentNumber()
                                ).joinToString(" · ").ifBlank { "已登录" },
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                "skey 续期：${AuthManager.skeyRefreshStatus()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { confirmLogout = true }) {
                                Text("退出登录", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Text(
                                "未登录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("外观", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "强调色",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Appearance.accents.forEachIndexed { index, (_, color) ->
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable { onAccentChange(index) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (index == accentIndex) {
                                        Text("✓", color = androidx.compose.ui.graphics.Color.White)
                                    }
                                }
                            }
                        }
                        Text(
                            "深色模式",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色")
                                .forEach { (mode, label) ->
                                    FilterChip(
                                        selected = darkMode == mode,
                                        onClick = { onDarkModeChange(mode) },
                                        label = { Text(label) }
                                    )
                                }
                        }
                    }
                }
            }

            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("提醒", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "KMP 分支暂未接入系统通知与后台轮询，开关先保存偏好。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingSwitch("上课提醒", courseReminder) {
                            courseReminder = it
                            AppSettings.setCourseReminderEnabled(it)
                        }
                        SettingSwitch("考试提醒", examReminder) {
                            examReminder = it
                            AppSettings.setExamReminderEnabled(it)
                        }
                        SettingSwitch("新消息通知", messageNotify) {
                            messageNotify = it
                            AppSettings.setMessageNotifyEnabled(it)
                        }
                    }
                }
            }

            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("诊断", style = MaterialTheme.typography.titleMedium)
                        SettingSwitch("记录同步日志", diagEnabled) {
                            diagEnabled = it
                            Diagnostics.setEnabled(it)
                        }
                        TextButton(onClick = { showLog = true }) { Text("查看日志") }
                    }
                }
            }

            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("关于", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "My大工 KMP 2.0.0 · kmp-migration 分支\n" +
                                "Kotlin Multiplatform + Compose Multiplatform，Android 与 iOS 共享登录、" +
                                "课表、成绩、考试、玉兰卡与消息逻辑。\n" +
                                "桌面小组件、校园跑、扫码等 Android 专属功能暂未迁移，请使用 main 分支版本。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showLog) {
        AlertDialog(
            onDismissRequest = { showLog = false },
            confirmButton = {
                TextButton(onClick = {
                    Diagnostics.clear()
                    showLog = false
                }) { Text("清空并关闭") }
            },
            dismissButton = {
                TextButton(onClick = { showLog = false }) { Text("关闭") }
            },
            title = { Text("同步日志") },
            text = {
                Column(Modifier.heightIn(max = 420.dp)) {
                    Text(
                        Diagnostics.text().ifBlank { "暂无日志" },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        AuthManager.clear()
                        MessageRepository.clearCache()
                        logged = false
                        onLoggedOut()
                    }
                }) { Text("退出", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            },
            title = { Text("退出登录") },
            text = { Text("将清除本机保存的登录态与消息缓存。") }
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}