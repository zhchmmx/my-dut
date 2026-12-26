package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WarningAmber
import com.zhchmmx.idutmaterial.ui.glass.AlertDialog
import com.zhchmmx.idutmaterial.ui.glass.Card
import com.zhchmmx.idutmaterial.ui.glass.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.zhchmmx.idutmaterial.ui.glass.FilterChip
import com.zhchmmx.idutmaterial.ui.glass.HorizontalDivider
import androidx.compose.material3.Icon
import com.zhchmmx.idutmaterial.ui.glass.IconButton
import androidx.compose.material3.MaterialTheme
import com.zhchmmx.idutmaterial.ui.glass.OutlinedButton
import com.zhchmmx.idutmaterial.ui.glass.OutlinedTextField
import com.zhchmmx.idutmaterial.ui.glass.Scaffold
import com.zhchmmx.idutmaterial.ui.glass.Switch
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.glass.TextButton
import com.zhchmmx.idutmaterial.ui.glass.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.zhchmmx.idutmaterial.compat.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.AppIconChoice
import com.zhchmmx.idutmaterial.data.AppIconColor
import com.zhchmmx.idutmaterial.data.AppIconService
import com.zhchmmx.idutmaterial.data.AppIconStyle
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.Campus
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.MessageRepository
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.ThanksEntry
import com.zhchmmx.idutmaterial.data.ThanksRepository
import com.zhchmmx.idutmaterial.data.ThanksResult
import com.zhchmmx.idutmaterial.compat.openExternal
import com.zhchmmx.idutmaterial.compat.openWebPage
import com.zhchmmx.idutmaterial.compat.toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val campus by remember(context) { AppSettings.campusFlow(context) }.collectAsState()
    var messageNotify by remember { mutableStateOf(AppSettings.isMessageNotifyEnabled(context)) }
    var messageBackground by remember { mutableStateOf(AppSettings.isMessageBackgroundEnabled(context)) }
    var campusRun by remember { mutableStateOf(AppSettings.isCampusRunMonitoringEnabled(context)) }
    var debugMode by remember { mutableStateOf(Diagnostics.enabled(context)) }
    var debugUrl by remember { mutableStateOf("") }
    var iconChoice by remember { mutableStateOf(AppIconService.current(context)) }
    var thanks by remember { mutableStateOf<ThanksResult?>(null) }
    var thanksReload by remember { mutableStateOf(0) }
    val notificationsAllowed = remember(context) {
        hasNotificationPermission(context)
    }

    // 名单来自仓库里的 thanks.json，进设置页就拉一次；点重试会再拉。
    LaunchedEffect(thanksReload) {
        thanks = ThanksRepository.load(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                    "应用图标",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AppIconSettingsCard(iconChoice) { target ->
                    if (target != iconChoice) {
                        AppIconService.apply(context, target) { ok ->
                            if (ok) {
                                iconChoice = target
                                toast(context, "应用图标已切换")
                            } else {
                                toast(context, "切换应用图标失败")
                            }
                        }
                    }
                }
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
                Card(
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
                                FilterChip(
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
                PermissionCard(
                    notificationsAllowed = notificationsAllowed,
                    onOpenNotificationSettings = {
                        openNotificationSettings(context)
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
                Card(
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
                            subtitle = "由系统调度，实际间隔受后台刷新和省电设置影响",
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
                Card(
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
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ToggleRow(
                            icon = Icons.Outlined.BugReport,
                            title = "调试模式",
                            subtitle = "开启后显示复制诊断按钮，并可输入任意链接在应用内打开",
                            checked = debugMode,
                            onCheckedChange = { enabled ->
                                debugMode = enabled
                                Diagnostics.setEnabled(context, enabled)
                            }
                        )
                        if (debugMode) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = debugUrl,
                                    onValueChange = { debugUrl = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    placeholder = { Text("输入 http:// 或 https:// 链接") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val raw = debugUrl.trim()
                                        if (raw.isBlank()) {
                                            toast(context, "请先输入链接")
                                        } else {
                                            val target = when {
                                                raw.startsWith("http://", ignoreCase = true) ||
                                                    raw.startsWith("https://", ignoreCase = true) -> raw
                                                raw.contains("://") -> {
                                                    toast(context, "只支持 http:// 或 https:// 链接")
                                                    null
                                                }
                                                else -> "https://$raw"
                                            }
                                            if (target != null) {
                                                openWebPage(context, target, "调试网页")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("打开")
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(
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
private fun AppIconSettingsCard(
    choice: AppIconChoice,
    onSelect: (AppIconChoice) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("样式", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppIconStyle.entries.forEach { style ->
                    FilterChip(
                        selected = choice.style == style,
                        onClick = { onSelect(choice.copy(style = style)) },
                        label = { Text(style.label) }
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("颜色", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Text(
                    choice.color.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconColor.entries.forEach { color ->
                    val selected = choice.color == color
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(color.argb))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape
                            )
                            .clickable { onSelect(choice.copy(color = color)) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = color.label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Text(
                "系统启用主题配色时自动跟随系统，普通模式使用所选颜色。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
    onOpenNotificationSettings: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notificationsAllowed) {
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
                if (notificationsAllowed) "已开启，新消息可以发到通知栏。"
                else "未开启，消息只能进到 App 内。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!notificationsAllowed) {
                    OutlinedButton(onClick = onOpenNotificationSettings) {
                        Text("开启通知")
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
