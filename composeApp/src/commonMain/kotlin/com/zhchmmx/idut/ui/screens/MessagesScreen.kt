package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.CampusMessage
import com.zhchmmx.idut.data.MessageRepository
import com.zhchmmx.idut.ui.ErrorBox
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.ScreenScaffold
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private fun formatTime(millis: Long): String {
    if (millis <= 0L) return ""
    val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
    fun p(n: Int) = n.toString().padStart(2, '0')
    return "${dt.year}-${p(dt.monthNumber)}-${p(dt.dayOfMonth)} ${p(dt.hour)}:${p(dt.minute)}"
}

@Composable
fun MessagesScreen(onBack: () -> Unit, onNeedLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf(MessageRepository.cached()) }
    var loading by remember { mutableStateOf(messages.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<CampusMessage?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            val feed = MessageRepository.poll()
            messages = feed.messages
            error = feed.error
            needLogin = feed.error == "登录后查看消息"
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    ScreenScaffold(
        title = "消息",
        onBack = onBack,
        actions = {
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
        }
    ) { modifier ->
        when {
            loading && messages.isEmpty() -> LoadingBox("正在同步消息…", modifier)
            needLogin && messages.isEmpty() -> ErrorBox(
                "登录后查看消息",
                modifier,
                onRetry = onNeedLogin,
                retryLabel = "去登录"
            )
            messages.isEmpty() -> ErrorBox(
                error ?: "暂无消息",
                modifier,
                onRetry = { refresh() },
                retryLabel = "刷新"
            )
            else -> {
                LazyColumn(
                    modifier = modifier,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (error != null) {
                        item {
                            Text(
                                error!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    items(messages, key = { it.id }) { message ->
                        Card {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        MessageRepository.markRead(message.id)
                                        messages = messages.map {
                                            if (it.id == message.id) it.copy(isRead = true) else it
                                        }
                                        detail = message.copy(isRead = true)
                                        scope.launch {
                                            runCatching {
                                                MessageRepository.fetchDetail(message)
                                            }.getOrNull()?.let { merged ->
                                                detail = merged
                                                messages = MessageRepository.cached()
                                            }
                                        }
                                    }
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        message.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (message.isRead) FontWeight.Normal else FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!message.isRead) {
                                        Text(
                                            "未读",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    listOf(message.source, message.type, formatTime(message.timeMillis))
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (message.content.isNotBlank()) {
                                    Text(
                                        message.content.take(80),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    detail?.let { message ->
        AlertDialog(
            onDismissRequest = { detail = null },
            confirmButton = {
                TextButton(onClick = { detail = null }) { Text("关闭") }
            },
            title = { Text(message.title) },
            text = {
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        listOf(message.source, formatTime(message.timeMillis))
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        message.content.ifBlank { "（正文为空，可能需要在官方 App 查看）" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        )
    }
}