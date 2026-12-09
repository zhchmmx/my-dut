package com.zhchmmx.idutmaterial

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.zhchmmx.idut.platform.AndroidContextHolder
import com.zhchmmx.idutmaterial.notification.MessageNotifications
import com.zhchmmx.idutmaterial.ui.AppRoot
import com.zhchmmx.idutmaterial.ui.Navigator
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import com.zhchmmx.idutmaterial.web.SportsWebActivity
import com.zhchmmx.idutmaterial.web.WebActivity

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 用户拒绝时消息页会保留“开启通知”入口。 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AndroidContextHolder.appContext = applicationContext
        AndroidContextHolder.setActivity(this)
        LaunchTrace.mark("main-oncreate")
        val openMessages = intent?.getBooleanExtra(MessageNotifications.EXTRA_OPEN_MESSAGES, false) == true

        // 上一轮卡在启动页：先把上轮追踪显示出来（可截图），用户点“继续启动”再进 App。
        if (LaunchTrace.lastRunStuck) {
            setContent {
                IdutTheme {
                    StartupTraceScreen(
                        trace = LaunchTrace.lastRunTrace,
                        onContinue = {
                            // 记为已过首帧，避免下次启动又被诊断页拦住。
                            LaunchTrace.mark("first-frame")
                            recreate()
                        }
                    )
                }
            }
            return
        }

        // 先挂界面，保证首帧尽快画出来；会话注入/通知权限等放到首帧之后。
        setContent {
            IdutTheme {
                AppRoot(navigator = Navigator(this), startTab = if (openMessages) 1 else 0)
            }
        }
        LaunchTrace.mark("content-set")

        Choreographer.getInstance().postFrameCallback {
            LaunchTrace.mark("first-frame")
            AndroidStartup.runAfterFirstFrame(application)
            requestNotificationPermissionIfNeeded()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(MessageNotifications.EXTRA_OPEN_MESSAGES, false)) {
            recreate()
        }
    }

    override fun onResume() {
        super.onResume()
        AndroidContextHolder.setActivity(this)
    }

    override fun onDestroy() {
        AndroidContextHolder.setActivity(null)
        super.onDestroy()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

fun openWeb(
    context: Context,
    url: String,
    title: String,
    desktop: Boolean = false,
    weishao: Boolean = false,
    thenUrl: String? = null,
    thenMatch: String? = null
) {
    val intent = Intent(context, WebActivity::class.java).apply {
        putExtra(WebActivity.EXTRA_URL, url)
        putExtra(WebActivity.EXTRA_TITLE, title)
        putExtra(WebActivity.EXTRA_DESKTOP, desktop)
        putExtra(WebActivity.EXTRA_WEISHAO, weishao)
        putExtra(WebActivity.EXTRA_THEN_URL, thenUrl)
        putExtra(WebActivity.EXTRA_THEN_MATCH, thenMatch)
    }
    context.startActivity(intent)
}