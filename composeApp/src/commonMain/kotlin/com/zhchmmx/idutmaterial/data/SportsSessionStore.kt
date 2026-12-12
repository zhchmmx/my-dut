package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.getSharedPreferences

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context

data class SportsSession(
    val token: String,
    val userId: String,
    val apiBase: String,
    /** 网页里实际使用的 UA。平台会把 token 和它绑定，原生请求必须用同一个。 */
    val userAgent: String = ""
)

/**
 * 体育平台登录态。token/userid 来自平台自己的 localStorage，
 * apiBase 记录登录时实际使用的入口（校内直连或 WebVPN），
 * 原生接口只在这个入口下请求。
 */
object SportsSessionStore {

    private const val PREFS = "sports_session"
    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_API_BASE = "api_base"
    private const val KEY_USER_AGENT = "user_agent"
    private const val KEY_MONITORING = "monitoring"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, 0)

    fun get(context: Context): SportsSession? {
        val token = prefs(context).getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
            ?: return null
        // userId 不是所有平台页面都会暴露；先保存 token，原生接口能拿到用户信息时再补。
        val userId = prefs(context).getString(KEY_USER_ID, null).orEmpty()
        val apiBase = prefs(context).getString(KEY_API_BASE, null)?.takeIf { it.isNotBlank() }
            ?: return null
        val ua = prefs(context).getString(KEY_USER_AGENT, null).orEmpty()
        return SportsSession(token, userId, apiBase.trimEnd('/') + "/", ua)
    }

    fun save(
        context: Context,
        token: String,
        userId: String,
        apiBase: String,
        userAgent: String = ""
    ) {
        if (token.isBlank() || apiBase.isBlank()) return
        val editor = prefs(context).edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_API_BASE, apiBase.trimEnd('/') + "/")
        // 空值不覆盖：安卓保存时没有 UA，别把网页登录带过来的那份冲掉。
        if (userAgent.isNotBlank()) editor.putString(KEY_USER_AGENT, userAgent)
        editor.apply()
    }

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_API_BASE)
            .remove(KEY_USER_AGENT)
            .apply()
    }

    fun isMonitoring(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MONITORING, false)

    fun setMonitoring(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MONITORING, enabled).apply()
    }
}
