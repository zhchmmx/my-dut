package com.zhchmmx.idutmaterial.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.CampusRunBridge
import com.zhchmmx.idutmaterial.data.CampusRunSnapshot
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.data.SportsRepository
import com.zhchmmx.idutmaterial.data.SportsSessionStore
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private data class IosCampusRunState(
    val hasSession: Boolean = false,
    val snapshot: CampusRunSnapshot? = null,
    val error: String? = null,
    val monitoring: Boolean = false,
    val loading: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IosCampusRunHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(IosCampusRunState()) }

    LaunchedEffect(Unit) {
        AuthManager.injectSession(context)
    }

    // 从体育平台登录页返回时，IosRootContent 会重新创建本页面，refreshKey 随之重置；
    // 这里再监听栈长度，保证返回后立刻重新拉一次状态。
    LaunchedEffect(refreshKey, IosNavHub.stack.size) {
        while (true) {
            state = loadState(context)
            if (state.hasSession) {
                CampusRunBridge.start(context)
                val snapshot = state.snapshot
                com.zhchmmx.idutmaterial.liveactivity.IosLiveActivity.update(
                    distanceMeters = snapshot?.distanceMeters ?: 0,
                    goalMeters = snapshot?.goalMeters ?: 3000,
                    isRunning = snapshot?.isRunning == true,
                    isCompleted = snapshot?.isCompleted == true,
                    status = snapshot?.statusLabel ?: "读取中"
                )
            } else {
                CampusRunBridge.stop(context)
            }
            delay(if (state.snapshot?.isRunning == true) 10_000L else 30_000L)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("校园跑") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                if (!state.hasSession) {
                    IosLoginCard(
                        error = state.error,
                        onLogin = {
                            IosNavHub.push(
                                IosRoute.SportsWeb(
                                    SportsPlatform.PATH_RUN,
                                    "登录体育平台",
                                    loginMode = true
                                )
                            )
                        }
                    )
                } else {
                    IosRunStatusCard(state.snapshot, state.error)
                }
            }

            if (state.hasSession && state.monitoring) {
                item {
                    IosBackgroundCard()
                }
                item { IosCountdownCard(state.snapshot) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { refreshKey += 1 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("刷新")
                        }
                        OutlinedButton(
                            onClick = {
                                IosNavHub.push(
                                    IosRoute.SportsWeb(
                                        SportsPlatform.PATH_RUN,
                                        "校园跑网页版",
                                        loginMode = false
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("网页版")
                        }
                    }
                    state.error?.let { error ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                item { IosRunCountCard(state.snapshot) }
            }

            item {
                TextButton(
                    onClick = {
                        IosNavHub.push(
                            IosRoute.SportsWeb(
                                SportsPlatform.PATH_PHYSIQUE,
                                "体质测评",
                                loginMode = false
                            )
                        )
                    }
                ) {
                    Text("打开体质测评")
                }
            }

            item {
                Text(
                    text = "数据来自学校体育与健康平台；校园跑状态约每 10 秒更新一次。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            item {
                Text(
                    text = "iOS 的实时活动会跟随校园跑状态更新；系统限制后台刷新时，状态可能停在最后一次刷新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private suspend fun loadState(context: com.zhchmmx.idutmaterial.compat.PlatformContext): IosCampusRunState {
    if (SportsSessionStore.get(context) == null) {
        return IosCampusRunState(
            hasSession = false,
            error = null,
            monitoring = false,
            loading = false
        )
    }
    val snapshot = runCatching { SportsRepository.load(context) }.getOrNull()
    return try {
        IosCampusRunState(
            hasSession = true,
            snapshot = snapshot,
            error = if (snapshot == null) "暂时无法获取校园跑状态，请稍后重试。" else null,
            monitoring = AppSettings.isCampusRunMonitoringEnabled(context) &&
                SportsSessionStore.isMonitoring(context),
            loading = false
        )
    } catch (e: Exception) {
        IosCampusRunState(
            hasSession = true,
            error = e.message ?: "暂时无法获取校园跑状态，请稍后重试。",
            monitoring = AppSettings.isCampusRunMonitoringEnabled(context) &&
                SportsSessionStore.isMonitoring(context),
            loading = false
        )
    }
}

@Composable
private fun IosLoginCard(error: String?, onLogin: () -> Unit) {
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Login,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "先登录体育平台",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = error ?: "用统一身份认证登录一次，之后就能直接查看校园跑状态。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onLogin) { Text("登录体育平台") }
        }
    }
}

@Composable
private fun IosRunStatusCard(snapshot: CampusRunSnapshot?, error: String?) {
    val running = snapshot?.isRunning == true
    val completed = snapshot?.isCompleted == true && snapshot.success != false
    val failed = snapshot?.isCompleted == true && snapshot.success == false
    val statusText = when {
        snapshot?.statusLabel != null -> snapshot.statusLabel
        error != null -> "暂时无法读取"
        else -> "读取中…"
    }
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val green = if (dark) Color(0xFF8BD99A) else Color(0xFF2E7D32)
    val greenContainer = if (dark) Color(0xFF1B3323) else Color(0xFFE7F4E8)
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                running -> MaterialTheme.colorScheme.primaryContainer
                completed -> greenContainer
                failed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (completed) Icons.Outlined.CheckCircle
                    else Icons.Outlined.DirectionsRun,
                    contentDescription = null,
                    tint = when {
                        completed -> green
                        running -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "健身长跑 · ${snapshot?.period ?: SportsRepository.currentPeriodLabel()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        running -> MaterialTheme.colorScheme.onPrimaryContainer
                        completed -> green
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = when {
                    completed -> green
                    running -> MaterialTheme.colorScheme.onPrimaryContainer
                    failed -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(Modifier.height(4.dp))
            val goal = snapshot?.goalMeters?.coerceAtLeast(1) ?: 3000
            val distance = snapshot?.distanceMeters ?: 0
            Text(
                text = when {
                    snapshot == null -> "稍后刷新重试"
                    completed -> "${if (distance > 0) distance else goal} 米 · 合格"
                    failed -> "${distance} 米 · 未达标"
                    running -> "${distance} 米"
                    distance > 0 -> "本次 ${distance} 米"
                    snapshot.hasTask -> "当前没有进行中的校园跑"
                    else -> "今日没有校园跑任务"
                },
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = when {
                    completed -> green
                    running -> MaterialTheme.colorScheme.onPrimaryContainer
                    failed -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { (distance.toFloat() / goal).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = when {
                    completed -> green
                    running -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = when {
                    completed -> green.copy(alpha = 0.22f)
                    running -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.22f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "已记录 ${distance} 米",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (running) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "目标 ${goal} 米",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (running) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (snapshot?.timeText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "锻炼时长 ${snapshot.timeText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (running) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "更新于 ${formatTime(snapshot?.updatedAt ?: 0L)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (running) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IosCountdownCard(snapshot: CampusRunSnapshot?) {
    val running = snapshot?.isRunning == true
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "距下一个打卡点",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        snapshot == null -> "暂无数据"
                        running -> snapshot.countdownSeconds?.let { formatCountdown(it) } ?: "暂无倒计时"
                        snapshot.isCompleted && snapshot.success == false -> "已结束 · 未通过"
                        snapshot.isCompleted -> "已完成"
                        !snapshot.hasTask -> "今日无任务"
                        else -> "未起跑"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                Icons.Outlined.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IosRunCountCard(snapshot: CampusRunSnapshot?) {
    val target = snapshot?.targetCount?.coerceAtLeast(1) ?: 30
    val done = snapshot?.completedCount
    val progress = if (done != null) (done.toFloat() / target).coerceIn(0f, 1f) else 0f
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.DirectionsRun,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "本学期校园跑",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (done != null) "已跑 $done / $target 次" else "共 $target 次",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (done != null) "$done/$target" else "目标 $target 次",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun IosBackgroundCard() {
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "让实时活动跟手",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "iOS 会按系统策略限制后台刷新。保持本应用在后台运行，并允许通知，实时活动会更容易保持最新。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatCountdown(seconds: Int): String {
    val total = seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
}

private fun formatTime(timestamp: Long): String {
    if (timestamp <= 0L) return "刚刚"
    return runCatching {
        val local = Instant.fromEpochMilliseconds(timestamp)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        val h = local.hour.toString().padStart(2, '0')
        val m = local.minute.toString().padStart(2, '0')
        val s = local.second.toString().padStart(2, '0')
        "$h:$m:$s"
    }.getOrDefault("刚刚")
}
