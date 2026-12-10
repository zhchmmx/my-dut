package com.zhchmmx.idutmaterial

import android.os.Handler
import android.os.Looper

/**
 * 启动期重活集中在这里，统一由首个 Activity 的首帧之后触发。
 *
 * Application.onCreate 里同步做 CookieManager/WebView 初始化、会话注入、通知渠道和
 * 闹钟调度，会让首帧迟迟画不出来（Android 12+ 一直停在系统启动页）。分帧执行后
 * 界面先出来，这些初始化随后跟上，行为与原版一致。
 */
object AndroidStartup {

    private val main = Handler(Looper.getMainLooper())
    private var started = false

    /** 首帧绘制完成后调用；重复调用无副作用。 */
    fun runAfterFirstFrame(app: android.app.Application) {
        if (started) return
        started = true
        LaunchTrace.mark("post-first-frame-start")

        // 第一步：CookieManager / WebView provider 冷启动 + 会话注入（必须主线程，可能慢）。
        main.post {
            LaunchTrace.mark("initializing-webview-cookie")
            runCatching { android.webkit.CookieManager.getInstance().setAcceptCookie(true) }
            LaunchTrace.mark("webview-cookie-ready")
            runCatching { com.zhchmmx.idutmaterial.data.AuthManager.injectSession(app) }
            LaunchTrace.mark("session-injected")

            // 第二步：通知渠道 / 轮询 / 闹钟调度，继续分帧，避免一帧里堆太多。
            main.post {
                runCatching {
                    com.zhchmmx.idutmaterial.notification.MessageNotifications.ensureChannel(app)
                    com.zhchmmx.idutmaterial.notification.ReminderNotifications.ensureChannels(app)
                }
                LaunchTrace.mark("notifications-ready")
                main.post {
                    runCatching {
                        com.zhchmmx.idutmaterial.notification.MessagePollingScheduler.schedule(app)
                        com.zhchmmx.idutmaterial.notification.ReminderScheduler.onAppStart(app)
                    }
                    LaunchTrace.mark("schedulers-ready")
                }
            }
        }
    }
}