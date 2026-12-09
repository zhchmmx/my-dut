package com.zhchmmx.idutmaterial

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * 仅 debug 包生效的崩溃捕获：把未捕获异常堆栈写盘并拉起 CrashActivity 展示，
 * 便于真机闪退时直接截图定位（release 不安装，保持 Fail Fast）。
 */
object CrashReporter {

    fun install(app: Application) {
        val debuggable = (app.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, ex ->
            runCatching {
                val sw = StringWriter()
                ex.printStackTrace(PrintWriter(sw))
                val trace = "thread=${thread.name}\n${sw}"
                crashFile(app).writeText(trace)
                val intent = Intent(app, CrashActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                app.startActivity(intent)
            }
            runCatching { previous?.uncaughtException(thread, ex) }
            Process.killProcess(Process.myPid())
        }
    }

    fun crashFile(context: Context): File = File(context.filesDir, "crash-last.txt")
}