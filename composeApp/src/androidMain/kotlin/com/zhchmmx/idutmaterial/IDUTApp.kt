package com.zhchmmx.idutmaterial

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import com.zhchmmx.idutmaterial.data.DebugOverlay
import com.zhchmmx.idutmaterial.data.LegacyPrefsMigration
import com.zhchmmx.idutmaterial.data.SessionRefresher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application 只做最基本的事：崩溃捕获、启动追踪、Context 落地、生命周期回调。
 *
 * WebView/CookieManager 初始化、会话注入、通知渠道、闹钟调度全部推迟到首帧之后
 * （见 [AndroidStartup]），否则冷启动会一直卡在系统启动页。
 */
class IDUTApp : Application() {

    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastSessionRefresh = 0L

    override fun onCreate() {
        super.onCreate()
        // 从 1.8.x 覆盖安装时先搬旧 SharedPreferences，再让 UI 读新存储。
        LegacyPrefsMigration.migrate(this)
        CrashReporter.install(this)
        LaunchTrace.install(this)
        com.zhchmmx.idut.platform.AndroidContextHolder.appContext = this
        LaunchTrace.mark("app-context-set")

        lastSessionRefresh = SystemClock.elapsedRealtime()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                LaunchTrace.mark("activity-created:" + activity.javaClass.simpleName)
                runCatching { (activity as? ComponentActivity)?.let { DebugOverlay.attach(it) } }
            }

            override fun onActivityResumed(activity: Activity) {
                LaunchTrace.mark("activity-resumed:" + activity.javaClass.simpleName)
                com.zhchmmx.idut.platform.AndroidContextHolder.setActivity(activity)
                val now = SystemClock.elapsedRealtime()
                if (now - lastSessionRefresh < 10 * 60 * 1000L) return
                lastSessionRefresh = now
                io.launch { runCatching { SessionRefresher.ensure(this@IDUTApp) } }
                io.launch { runCatching { SessionRefresher.ensureSkey(this@IDUTApp) } }
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) {
                com.zhchmmx.idut.platform.AndroidContextHolder.clearActivity(activity)
            }
        })
        LaunchTrace.mark("lifecycle-callbacks-registered")
    }
}