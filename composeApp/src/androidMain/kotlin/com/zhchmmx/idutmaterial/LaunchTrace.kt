package com.zhchmmx.idutmaterial

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

/**
 * 启动阶段追踪（仅 debug 路径使用）：把关键节点带时间戳写到 filesDir/launch-trace.txt。
 *
 * 若真机卡在启动页（首帧没画出来），下次启动会把上轮的追踪直接显示在屏幕上，
 * 不需要 adb logcat 也能看出卡在哪一步。
 *
 * release 包直接跳过：进程可能因通知、后台任务等原因启动但不会画首帧，
 * 这种正常情况不应在下次打开时弹诊断页。
 */
object LaunchTrace {

    private const val FILE_NAME = "launch-trace.txt"
    private var startedAt = 0L
    private var traceFile: File? = null

    /** 上一轮进程是否「起来了但没画出首帧」——典型的卡启动页。 */
    var lastRunStuck: Boolean = false
        private set
    var lastRunTrace: String = ""
        private set

    fun install(context: Context) {
        val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) {
            traceFile = null
            lastRunTrace = ""
            lastRunStuck = false
            return
        }

        val f = File(context.filesDir, FILE_NAME)
        traceFile = f
        val previous = runCatching { f.readText() }.getOrDefault("")
        lastRunTrace = previous
        lastRunStuck = previous.contains("process-start") && !previous.contains("first-frame")
        startedAt = System.currentTimeMillis()
        runCatching { f.writeText("") }
        mark("process-start")
    }

    fun mark(event: String) {
        val f = traceFile ?: return
        val elapsed = if (startedAt == 0L) 0L else System.currentTimeMillis() - startedAt
        runCatching { f.appendText("+${elapsed}ms  $event\n") }
    }

    fun current(): String = runCatching { traceFile?.readText().orEmpty() }.getOrDefault("")
}