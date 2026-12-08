package com.zhchmmx.idut.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhchmmx.idut.data.CardRepository
import com.zhchmmx.idut.data.SessionRefresher
import com.zhchmmx.idut.ui.ErrorBox
import com.zhchmmx.idut.ui.LoadingBox
import com.zhchmmx.idut.ui.ScreenScaffold
import kotlinx.coroutines.launch

@Composable
fun CardScreen(
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenWeb: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf(CardRepository.cached()) }
    var loading by remember { mutableStateOf(info == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            needLogin = false
            SessionRefresher.ensureSkey()
            when (val result = CardRepository.load()) {
                is CardRepository.Result.Ok -> info = result.info
                is CardRepository.Result.NeedLogin -> {
                    needLogin = true
                    error = result.message
                }
                is CardRepository.Result.Error -> error = result.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (info == null) refresh()
    }

    ScreenScaffold(
        title = "玉兰卡",
        onBack = onBack,
        actions = {
            IconButton(onClick = { refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新")
            }
        }
    ) { modifier ->
        when {
            loading && info == null -> LoadingBox("正在同步余额…", modifier)
            needLogin && info == null -> ErrorBox(
                error ?: "请先登录",
                modifier,
                onRetry = onNeedLogin,
                retryLabel = "去登录",
                extraAction = {
                    OutlinedButton(onClick = {
                        onOpenWeb("https://card.m.dlut.edu.cn/", "玉兰卡")
                    }) { Text("打开玉兰卡网页") }
                }
            )
            info == null -> ErrorBox(
                error ?: "余额读取失败",
                modifier,
                onRetry = { refresh() },
                extraAction = {
                    OutlinedButton(onClick = {
                        onOpenWeb("https://card.m.dlut.edu.cn/", "玉兰卡")
                    }) { Text("打开玉兰卡网页") }
                }
            )
            else -> {
                Column(
                    modifier = modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(Modifier.fillMaxWidth().padding(24.dp)) {
                            Text("卡内余额", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "¥ ${info!!.balance}",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                listOfNotNull(
                                    info!!.source,
                                    info!!.lastTime
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (error != null) {
                        Text(
                            error!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = { onOpenWeb("https://card.m.dlut.edu.cn/", "玉兰卡") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("充值 / 流水 / 挂失（官方玉兰卡）")
                    }
                    Text(
                        "余额只读；充值、流水与挂失由官方玉兰卡 H5 处理。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}