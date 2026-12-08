package com.zhchmmx.idut.data

import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.nowMillis

/** 轻量诊断日志：设置页可打开开关并查看最近的同步/换票记录。 */
object Diagnostics {

    private val prefs = Prefs("diagnostics")
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LOG = "log"
    private const val MAX_LINES = 120

    fun enabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun log(message: String) {
        if (!enabled()) return
        val lines = (prefs.getString(KEY_LOG).orEmpty().lines() + "${nowMillis()} $message")
            .takeLast(MAX_LINES)
        prefs.edit().putString(KEY_LOG, lines.joinToString("\n")).apply()
    }

    fun text(): String = prefs.getString(KEY_LOG).orEmpty()

    fun clear() {
        prefs.edit().remove(KEY_LOG).apply()
    }
}