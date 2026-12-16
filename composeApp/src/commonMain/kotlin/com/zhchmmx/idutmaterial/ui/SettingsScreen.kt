package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import com.zhchmmx.idutmaterial.ui.theme.AppCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.zhchmmx.idutmaterial.ui.theme.AppFilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.theme.AppIconButton
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.theme.AppOutlinedButton
import androidx.compose.material3.Scaffold
import com.zhchmmx.idutmaterial.ui.theme.AppSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.zhchmmx.idutmaterial.ui.theme.AppTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.zhchmmx.idutmaterial.compat.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.Campus
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.MessageRepository
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.ThanksEntry
import com.zhchmmx.idutmaterial.data.ThanksRepository
import com.zhchmmx.idutmaterial.data.ThanksResult
import com.zhchmmx.idutmaterial.notification.ReminderScheduler
import com.zhchmmx.idutmaterial.compat.openExternal
import com.zhchmmx.idutmaterial.ui.theme.appWindowColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val campus by remember(context) { AppSettings.campusFlow(context) }.collectAsState()
    var courseReminder by remember { mutableStateOf(AppSettings.isCourseReminderEnabled(context)) }
    var examReminder by remember { mutableStateOf(AppSettings.isExamReminderEnabled(context)) }
    var messageNotify by remember { mutableStateOf(AppSettings.isMessageNotifyEnabled(context)) }
    var messageBackground by remember { mutableStateOf(AppSettings.isMessageBackgroundEnabled(context)) }
    var campusRun by remember { mutableStateOf(AppSettings.isCampusRunMonitoringEnabled(context)) }
    var debugMode by remember { mutableStateOf(Diagnostics.enabled(context)) }
    var thanks by remember { mutableStateOf<ThanksResult?>(null) }
    var thanksReload by remember { mutableStateOf(0) }
    val notificationsAllowed = remember(context) {
        hasNotificationPermission(context)
    }
    val exactAlarmsAllowed = remember(context) {
        com.zhchmmx.idutmaterial.compat.canScheduleExactAlarms(context)
    }

    // 名单来自仓库里的 thanks.json，进设置页就拉一次；点重试会再拉。
    LaunchedEffect(thanksReload) {
        thanks = ThanksRepository.load(context)
    }

    Scaffold(
        containerColor = appWindowColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppTopBar(
                title = { Text("设置") },
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        Icon(Icons.Outlined.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    "外观",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppearanceSettings(context)
            }

            item {
                Text(
                    "校区",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("校园网校区", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (campus == Campus.PANJIN) {
                                        "盘锦校区：锐捷自助中心（自动走统一认证 SSO）"
                                    } else {
                                        "主校区：Dr.COM 接口与微哨网络自助"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Campus.entries.forEach { option ->
                                AppFilterChip(
                                    selected = campus == option,
                                    onClick = {
                                        if (campus != option) AppSettings.setCampus(context, option)
                                    },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "提醒",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ToggleRow(
                            icon = Icons.Outlined.Alarm,
                            title = "课程提醒",
                            subtitle = "上课前 15 分钟发系统通知",
                            checked = courseReminder,
                            onCheckedChange = { enabled ->
                                courseReminder = enabled
                                AppSettings.setCourseReminderEnabled(context, enabled)
                                ReminderScheduler.onSettingsChanged(context)
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        ToggleRow(
                            icon = Icons.Outlined.WarningAmber,
                            title = "考试提醒",
                            subtitle = "考试前 15 分钟发系统通知",
                            checked = examReminder,
                            onCheckedChange = { enabled ->
                                examReminder = enabled
                                AppSettings.setExamReminderEnabled(context, enabled)
                                ReminderScheduler.onSettingsChanged(context)
                            }
                        )
                    }
                }
            }
            item {
                PermissionCard(
                    notificationsAllowed = notificationsAllowed,
                    exactAlarmsAllowed = exactAlarmsAllowed,
                    onOpenNotificationSettings = {
                        openNotificationSettings(context)
                    },
                    onOpenExactAlarmSettings = {
                        openExactAlarmSettings(context)
                    }
                )
            }

            item {
                Text(
                    "消息与监测",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ToggleRow(
                            icon = Icons.Outlined.Notifications,
                            title = "新消息系统通知",
                            subtitle = "消息到达时在通知栏提醒",
                            checked = messageNotify,
                            onCheckedChange = { enabled ->
                                messageNotify = enabled
                                AppSettings.setMessageNotifyEnabled(context, enabled)
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        ToggleRow(
                            icon = Icons.Outlined.Message,
                            title = "后台消息同步",
                            subtitle = "约每 15 分钟检查一次新消息",
                            checked = messageBackground,
                            onCheckedChange = { enabled ->
                                messageBackground = enabled
                                AppSettings.setMessageBackgroundEnabled(context, enabled)
                                com.zhchmmx.idutmaterial.notification.MessagePollingScheduler
                                    .setEnabled(context, enabled)
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        ToggleRow(
                            icon = Icons.Outlined.DirectionsRun,
                            title = "校园跑后台监测",
                            subtitle = "默认开启，起跑后显示实时状态",
                            checked = campusRun,
                            onCheckedChange = { enabled ->
                                campusRun = enabled
                                AppSettings.setCampusRunMonitoringEnabled(context, enabled)
                                com.zhchmmx.idutmaterial.data.SportsSessionStore
                                    .setMonitoring(context, enabled)
                                if (enabled &&
                                    com.zhchmmx.idutmaterial.data.SportsSessionStore.get(context) != null
                                ) {
                                    com.zhchmmx.idutmaterial.data.CampusRunBridge.start(context)
                                } else {
                                    com.zhchmmx.idutmaterial.data.CampusRunBridge.stop(context)
                                }
                            }
                        )
                    }
                }
            }

            item {
                Text(
                    "数据",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ActionRow(
                            icon = Icons.Outlined.CleaningServices,
                            title = "清除网页缓存",
                            subtitle = "清理登录页以外的网页缓存和浏览记录",
                            onClick = {
                                com.zhchmmx.idutmaterial.compat.clearWebCache(context)
                                com.zhchmmx.idutmaterial.compat.toast(context, "网页缓存已清除")
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        ActionRow(
                            icon = Icons.Outlined.Message,
                            title = "清除消息缓存",
                            subtitle = "下次同步会重新建立消息基线",
                            onClick = {
                                MessageRepository.clearCache(context)
                                com.zhchmmx.idutmaterial.compat.toast(context, "消息缓存已清除")
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                        ActionRow(
                            icon = Icons.Outlined.Info,
                            title = "清除网络流量缓存",
                            subtitle = "下次打开网络自助会重新读取",
                            onClick = {
                                NetworkRepository.clearCache(context)
                                com.zhchmmx.idutmaterial.compat.toast(context, "网络缓存已清除")
                            }
                        )
                    }
                }
            }
            item {
                Text(
                    "开发者",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ToggleRow(
                        icon = Icons.Outlined.BugReport,
                        title = "调试模式",
                        subtitle = "打开后每个页面右下角出现「复制诊断」按钮，重新进入页面生效",
                        checked = debugMode,
                        onCheckedChange = { enabled ->
                            debugMode = enabled
                            Diagnostics.setEnabled(context, enabled)
                        }
                    )
                }
            }
            item {
                AppCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "感谢名单",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        when (val current = thanks) {
                            null -> Text(
                                text = "加载中…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            is ThanksResult.Ok -> {
                                current.list.entries.forEach { entry ->
                                    ThanksRow(entry)
                                }
                                if (current.list.footer.isNotBlank()) {
                                    Text(
                                        text = current.list.footer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            is ThanksResult.Failure -> Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { thanksReload += 1 }
                            )
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun ThanksRow(entry: ThanksEntry) {
    val context = LocalContext.current
    val url = ThanksRepository.profileUrl(entry.id)
    Column(
        modifier = if (url != null) {
            Modifier.clickable { openExternal(context, url) }
        } else {
            Modifier
        }
    ) {
        Text(
            text = entry.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (entry.contribution.isNotBlank()) {
            Text(
                text = entry.contribution,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionCard(
    notificationsAllowed: Boolean,
    exactAlarmsAllowed: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    AppCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notificationsAllowed && exactAlarmsAllowed) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (notificationsAllowed) Icons.Outlined.CheckCircle
                    else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "通知权限",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (notificationsAllowed) "已开启，新消息和提醒可以发到通知栏。"
                else "未开启，提醒和消息只能进到 App 内。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!notificationsAllowed) {
                    AppOutlinedButton(onClick = onOpenNotificationSettings) {
                        Text("开启通知")
                    }
                }
                if (!exactAlarmsAllowed) {
                    AppOutlinedButton(onClick = onOpenExactAlarmSettings) {
                        Text("允许精确提醒")
                    }
                }
            }
        }
    }
}

private fun hasNotificationPermission(context: Context): Boolean =
    com.zhchmmx.idutmaterial.compat.notificationPermissionGranted(context)

private fun openNotificationSettings(context: Context) {
    com.zhchmmx.idutmaterial.compat.openAppNotificationSettings(context)
}

private fun openExactAlarmSettings(context: Context) {
    com.zhchmmx.idutmaterial.compat.openExactAlarmSettings(context)
}
