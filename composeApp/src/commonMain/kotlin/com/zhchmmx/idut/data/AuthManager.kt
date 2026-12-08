package com.zhchmmx.idut.data

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.nowMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 登录状态与登录态注入（自 Android 版 AuthManager 移植）。
 *
 * i大工的原版逻辑：
 *   1. 用学号 + 密码向 service.m.dlut.edu.cn 的 userLoginCas 接口换一个 skey；
 *   2. 把 skey 写成 .dlut.edu.cn 域下的 whistlekey Cookie；
 *   3. 接口同时返回每个业务域名的 CAS TGT Cookie（tgtinfo），逐个写进 WebView Cookie；
 *   4. 之后再打开 H5 应用 / 业务网页，就是已登录状态。
 */
object AuthManager {

    private val prefs = Prefs("idut_auth")

    private const val KEY_LOGGED = "logged_in"
    private const val KEY_SKEY = "skey"
    private const val KEY_NAME = "display_name"
    private const val KEY_STUDENT = "student_number"
    private const val KEY_TGT = "tgt_json"
    private const val KEY_TGT_AT = "tgt_saved_at"
    private const val KEY_PWORD = "pword"
    private const val KEY_VERIFY = "verify"
    private const val KEY_IDENTITY = "identity"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_SKEY_AT = "skey_saved_at"
    private const val KEY_SKEY_EXPIRES = "skey_expires_hours"
    private const val KEY_SKEY_STATUS = "skey_refresh_status"

    /** CASTGC 的 Path 通常是 /cas，必须按真实路径逐个探测。 */
    private val CAS_PROBE_URLS = listOf(
        "https://sso.dlut.edu.cn/cas/login",
        "https://sso.dlut.edu.cn/cas/",
        "https://sso.dlut.edu.cn/",
        "https://portal.dlut.edu.cn/tp/",
        "https://ehall.dlut.edu.cn/",
        "http://jxgl.dlut.edu.cn/student/"
    )

    private val WHISTLE_HOSTS = listOf(
        "service.m.dlut.edu.cn",
        "apps-xiaoyuan.m.dlut.edu.cn",
        "api.m.dlut.edu.cn",
        "card.m.dlut.edu.cn",
        "lightapp.m.dlut.edu.cn",
        "portal.dlut.edu.cn",
        "ehall.dlut.edu.cn",
        "jxgl.dlut.edu.cn",
        "ecard.dlut.edu.cn",
        "lib.dlut.edu.cn"
    )

    fun isLoggedIn(): Boolean {
        if (prefs.getBoolean(KEY_LOGGED, false)) return true
        if (!prefs.getString(KEY_SKEY, null).isNullOrEmpty()) return true
        return hasCasCookie()
    }

    fun hasCasCookie(): Boolean {
        return CAS_PROBE_URLS.any { url ->
            val cookie = CookieBridge.getCookie(url) ?: return@any false
            Regex("(^|;)\\s*(CASTGC|TGC)=").containsMatchIn(cookie)
        }
    }

    fun hasWhistleKey(): Boolean {
        val cookie = CookieBridge.getCookie("https://service.m.dlut.edu.cn/") ?: return false
        return cookie.contains("whistlekey=")
    }

    fun markLoggedIn() {
        prefs.edit().putBoolean(KEY_LOGGED, true).apply()
        LoginBus.refresh()
    }

    fun skey(): String? = prefs.getString(KEY_SKEY, null)

    fun skeySavedAt(): Long = prefs.getLong(KEY_SKEY_AT, 0L)

    /** 登录/续期响应里的 expires_skey，单位小时；缺失按官方默认 7 小时。 */
    fun skeyExpiresHours(): Int =
        prefs.getString(KEY_SKEY_EXPIRES, null)?.toIntOrNull()?.takeIf { it > 0 } ?: 7

    fun skeyRefreshStatus(): String =
        prefs.getString(KEY_SKEY_STATUS, null) ?: "尚未续期过"

    /** 官方 e.p()：距上次拿到 skey 超过 expires_skey / 2 就调 getSkeyInfo。 */
    fun skeyRefreshDue(): Boolean {
        if (skey().isNullOrBlank()) return false
        val savedAt = skeySavedAt()
        if (savedAt <= 0L) return true
        val halfLife = skeyExpiresHours() * 3600_000L / 2
        return nowMillis() - savedAt >= halfLife
    }

    suspend fun updateSkey(skey: String, expiresHours: Int?) {
        prefs.edit()
            .putString(KEY_SKEY, skey)
            .putLong(KEY_SKEY_AT, nowMillis())
            .apply()
        if (expiresHours != null && expiresHours > 0) {
            prefs.edit().putString(KEY_SKEY_EXPIRES, expiresHours.toString()).apply()
        }
        injectSession()
    }

    fun markSkeyStatus(status: String) {
        prefs.edit().putString(KEY_SKEY_STATUS, status).apply()
    }

    fun displayName(): String? =
        prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() }

    fun studentNumber(): String? =
        prefs.getString(KEY_STUDENT, null)?.takeIf { it.isNotBlank() }

    fun verify(): String? =
        prefs.getString(KEY_VERIFY, null)?.takeIf { it.isNotBlank() }

    fun tgtJson(): String? =
        prefs.getString(KEY_TGT, null)?.takeIf { it.isNotBlank() }

    fun pword(): String? =
        prefs.getString(KEY_PWORD, null)?.takeIf { it.isNotBlank() }

    fun tgtSavedAt(): Long = prefs.getLong(KEY_TGT_AT, 0L)

    fun identity(): String? =
        prefs.getString(KEY_IDENTITY, null)?.takeIf { it.isNotBlank() }

    fun userId(): String? =
        prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }

    suspend fun saveWhistleSession(
        skey: String,
        name: String?,
        studentNumber: String?,
        tgtJson: String?,
        verify: String? = null,
        identity: String? = null,
        userId: String? = null,
        pword: String? = null,
        skeyExpiresHours: Int? = null
    ) {
        prefs.edit()
            .putString(KEY_SKEY, skey)
            .putLong(KEY_SKEY_AT, nowMillis())
            .putString(
                KEY_SKEY_EXPIRES,
                skeyExpiresHours?.takeIf { it > 0 }?.toString() ?: "7"
            )
            .putString(KEY_SKEY_STATUS, "登录时下发")
            .putString(KEY_NAME, name)
            .putString(KEY_STUDENT, studentNumber)
            .putString(KEY_TGT, tgtJson)
            .putString(KEY_PWORD, pword)
            .putLong(KEY_TGT_AT, if (tgtJson.isNullOrBlank()) 0L else nowMillis())
            .putString(KEY_VERIFY, verify)
            .putString(KEY_IDENTITY, identity)
            .putString(KEY_USER_ID, userId)
            .putBoolean(KEY_LOGGED, true)
            .apply()
        injectSession()
        LoginBus.refresh()
    }

    /**
     * 把 whistlekey 和所有业务域名的 TGT Cookie 注入 WebView。
     * 每次打开网页前都会调用一次，避免进程被杀后只剩本地存储。
     */
    suspend fun injectSession() {
        CookieBridge.setAcceptCookie()

        skey()?.takeIf { it.isNotBlank() }?.let { key ->
            CookieBridge.setCookie(
                "https://dlut.edu.cn/",
                "whistlekey=$key; Domain=.dlut.edu.cn; Path=/; Max-Age=1209600"
            )
            // 再按域名逐个写一遍：有些 WebView 版本对上级域 Cookie 的处理不一致
            for (host in WHISTLE_HOSTS) {
                CookieBridge.setCookie("https://$host/", "whistlekey=$key; Max-Age=1209600")
            }
        }

        val tgt = prefs.getString(KEY_TGT, null)
        if (!tgt.isNullOrEmpty()) {
            try {
                val array = JSONArray(tgt)
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name")
                    val value = item.optString("value")
                    if (name.isBlank() || value.isBlank()) continue
                    var domain = item.optString("domain")
                    if (domain.isBlank()) domain = ".dlut.edu.cn"
                    val host = domain.removePrefix(".")
                    val cookieHost = if (host == "dlut.edu.cn") "sso.dlut.edu.cn" else host
                    clearTgtCookie(name, cookieHost, domain)
                    // 官方 InnerBrowser.synCookies：只写 name=value; Max-Age=expires/2
                    var maxAge = 7200
                    item.optString("expires").trim().toLongOrNull()?.let { maxAge = (it / 2).toInt() }
                    val domainAttr = if (domain.startsWith(".")) "; Domain=$domain" else ""
                    CookieBridge.setCookie(
                        "https://$cookieHost/",
                        "$name=$value$domainAttr; Path=/; Max-Age=$maxAge"
                    )
                }
            } catch (_: Exception) {
                // TGT Cookie 格式异常时忽略，CAS 仍可在网页里手动登录
            }
        }
        CookieBridge.flush()
    }

    /** 清掉同名旧票，避免「同名、不同 Domain / Path」的新旧票同时发给 CAS。 */
    private fun clearTgtCookie(name: String, host: String, domain: String) {
        val domains = listOf("", "Domain=.dlut.edu.cn", "Domain=dlut.edu.cn", "Domain=$domain")
            .distinct()
        for (attr in domains) {
            for (path in listOf("/", "/cas", "/cas/")) {
                CookieBridge.setCookie("https://$host/", "$name=;$attr; Path=$path; Max-Age=0")
            }
        }
        for (other in WHISTLE_HOSTS) {
            if (other == host) continue
            for (attr in listOf("", "Domain=.dlut.edu.cn")) {
                CookieBridge.setCookie("https://$other/", "$name=;$attr; Path=/; Max-Age=0")
            }
        }
    }

    /** 官方规则：距上次拿到 tgtinfo 超过第一张票 expires / 2 就换票。 */
    fun casRefreshDue(): Boolean {
        val savedAt = tgtSavedAt()
        if (savedAt <= 0L) return true
        if (!hasCasCookie()) return true
        val expires = try {
            val array = JSONArray(tgtJson().orEmpty())
            array.optJSONObject(0)?.optString("expires")?.toLongOrNull() ?: 28800L
        } catch (_: Exception) {
            28800L
        }
        val ageSeconds = (nowMillis() - savedAt) / 1000L
        return ageSeconds > expires / 2
    }

    suspend fun updateCasSession(tgtJson: String, pword: String?) {
        prefs.edit()
            .putString(KEY_TGT, tgtJson)
            .putLong(KEY_TGT_AT, nowMillis())
            .apply()
        if (!pword.isNullOrBlank()) {
            prefs.edit().putString(KEY_PWORD, pword).apply()
        }
        injectSession()
    }

    suspend fun clear() {
        prefs.edit().clear().apply()
        CookieBridge.clearAll()
        LoginBus.refresh()
    }
}

/**
 * 登录状态总线：登录成功、退出登录、回到前台都会刷新一次，
 * 首页 / 我的页面立即跟着变。
 */
object LoginBus {

    private val _state = MutableStateFlow(false)
    val state: StateFlow<Boolean> = _state

    fun refresh() {
        _state.value = AuthManager.isLoggedIn()
    }
}