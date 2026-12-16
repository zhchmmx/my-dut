package com.zhchmmx.idutmaterial

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.zhchmmx.idutmaterial.ui.theme.AppButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 上轮启动卡住的追踪页：显示「进程启动 → 各阶段」的时间线，便于真机截图定位。
 */
@Composable
fun StartupTraceScreen(trace: String, onContinue: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("上次启动未画出首帧", fontSize = 20.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                "下面是上次启动的时间线，截这张图发给开发者即可定位。",
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = trace.ifBlank { "（无记录）" },
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
            AppButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text("继续启动")
            }
        }
    }
}