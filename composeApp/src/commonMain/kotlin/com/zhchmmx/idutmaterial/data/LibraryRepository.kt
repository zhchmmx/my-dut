package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.CookieManager
import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.URLEncoder
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import com.zhchmmx.idut.util.urlHost
import kotlinx.coroutines.CancellationException

/**
 * 图书借阅数据。
 *
 * 借书数量来自 i大工接口（参考 Better-iDUT 的抓取结果）：
 *   POST https://apim.dlut.edu.cn/sems-tp-nup/weChat/getBookNumber
 *   Authorization: Bearer {accessToken}
 *   返回 {"code":200,"data":{"books":在借数量,"pregs":预约数量,"flag":"正常"}}
 *
 * accessToken 用当前 CAS 登录态走 OAuth2 换取：
 *   GET https://sso.dlut.edu.cn/cas/oauth2.0/authorize?client_id=nup&response_type=code&redirect_uri=...
 *   GET https://apim.dlut.edu.cn/sems-authc/oauth2/casToken/{code}/nup?casDelegate=null
 *
 * 应还日期不在这个接口里，只能尝试从图书馆 OPAC 页面解析，解析不到就返回 null。
 */
object LibraryRepository {

    private const val API = "https://apim.dlut.edu.cn/sems-tp-nup/weChat/getBookNumber"
    private const val TOKEN_URL = "https://apim.dlut.edu.cn/sems-authc/oauth2/casToken/"
    private const val OPAC_URL = "https://opac.lib.dlut.edu.cn/meta-local/opac/cas/rosetta"
    private const val PREFS = "library_widget"
    private const val KEY_TOKEN = "access_token"
    private const val KEY_BOOKS = "books"
    private const val KEY_PREGS = "pregs"
    private const val KEY_FLAG = "flag"
    private const val KEY_DUE = "due"
    private const val KEY_TIME = "time"

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; PJU110) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.6099.144 Mobile Safari/537.36 iDaGong/5.1.0"

    data class Status(
        val books: Int,
        val pregs: Int,
        val flag: String,
        val dueDate: String?,
        val updatedAt: Long
    )

    sealed class Result {
        data class Ok(val status: Status) : Result()
        data class NeedLogin(val message: String) : Result()
        data class Error(val message: String) : Result()
    }

    fun cached(context: Context): Status? {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val time = prefs.getLong(KEY_TIME, 0L)
        if (time <= 0L) return null
        return Status(
            books = prefs.getInt(KEY_BOOKS, 0),
            pregs = prefs.getInt(KEY_PREGS, 0),
            flag = prefs.getString(KEY_FLAG, "正常") ?: "正常",
            dueDate = prefs.getString(KEY_DUE, null),
            updatedAt = time
        )
    }

    private fun remember(context: Context, status: Status) {
        context.getSharedPreferences(PREFS, 0).edit()
            .putInt(KEY_BOOKS, status.books)
            .putInt(KEY_PREGS, status.pregs)
            .putString(KEY_FLAG, status.flag)
            .putString(KEY_DUE, status.dueDate)
            .putLong(KEY_TIME, status.updatedAt)
            .apply()
    }

    suspend fun load(context: Context): Result {
        if (!AuthManager.isLoggedIn(context)) {
            return Result.NeedLogin("登录后查看借阅")
        }
        return try {
            val token = ensureToken(context)
            if (token.isNullOrBlank()) {
                return Result.NeedLogin("登录状态已失效")
            }
            val data = fetchCount(context, token) ?: run {
                // token 可能过期：重新换一次再试
                val fresh = exchangeToken() ?: return Result.Error("换取接口令牌失败")
                saveToken(context, fresh)
                fetchCount(context, fresh)
            } ?: return Result.Error("接口暂时没有返回数据")

            val due = runCatching { fetchOpacDueDate() }.getOrNull()
            val status = Status(
                books = data.optInt("books", 0),
                pregs = data.optInt("pregs", 0),
                flag = data.optString("flag", "正常").ifBlank { "正常" },
                dueDate = due,
                updatedAt = com.zhchmmx.idut.util.nowMillis()
            )
            remember(context, status)
            Result.Ok(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.Error(e.message ?: "借阅数据读取失败")
        }
    }

    private fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS, 0).edit().putString(KEY_TOKEN, token).apply()
    }

    private suspend fun ensureToken(context: Context): String? = accessToken(context)

    /** 供其他 i大工接口（如校园网流量）复用的 accessToken。 */
    suspend fun accessToken(context: Context, forceRefresh: Boolean = false): String? {
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (!forceRefresh) {
            val cachedToken = prefs.getString(KEY_TOKEN, null)
            if (!cachedToken.isNullOrBlank() && cachedToken.length > 100) return cachedToken
        }
        val fresh = exchangeToken() ?: return null
        prefs.edit().putString(KEY_TOKEN, fresh).apply()
        return fresh
    }

    /** 用 CAS Cookie 走 OAuth2 换 accessToken。 */
    private suspend fun exchangeToken(): String? {
        val authorize =
            "https://sso.dlut.edu.cn/cas/oauth2.0/authorize?client_id=nup&response_type=code" +
                "&redirect_uri=" + URLEncoder.encode("https://portal.dlut.edu.cn/tp/cas.html", "UTF-8") +
                "&scope=all"
        val jar = mutableMapOf<String, String>()
        val res = Http.request(
            url = authorize,
            manualRedirects = true,
            maxRedirects = 8,
            dynamicHeaders = { url, _, _ ->
                val headers = LinkedHashMap<String, String>()
                headers["User-Agent"] = UA
                headers["Accept"] = "text/html,application/json,*/*"
                val cookie = cookieHeader(url, jar)
                if (cookie.isNotBlank()) headers["Cookie"] = cookie
                headers
            },
            onSetCookies = { host, cookies -> collectCookies(cookies, host, jar) }
        )
        val code = Regex("[?&]code=([^&#]+)").find(res.finalUrl)?.groupValues?.getOrNull(1)
            ?: Regex("code=([^&\"'\\s]+)").find(res.body)?.groupValues?.getOrNull(1)
            ?: return null
        val tokenRes = Http.request(
            url = TOKEN_URL + URLEncoder.encode(code, "UTF-8") + "/nup?casDelegate=null",
            headers = mapOf(
                "User-Agent" to UA,
                "Origin" to "https://portal.dlut.edu.cn",
                "Referer" to "https://portal.dlut.edu.cn/tp/cas.html"
            )
        )
        val json = runCatching { JSONObject(tokenRes.body) }.getOrNull() ?: return null
        if (json.optInt("code") != 200) return null
        val token = json.optJSONObject("data")?.optString("accessToken").orEmpty()
        return token.takeIf { it.length > 100 }
    }

    private suspend fun fetchCount(context: Context, token: String): JSONObject? {
        val res = Http.request(
            url = API,
            method = "POST",
            headers = mapOf(
                "Content-Type" to "application/json;charset=utf-8",
                "Authorization" to "Bearer $token",
                "Origin" to "https://portal.dlut.edu.cn",
                "Referer" to "https://portal.dlut.edu.cn/",
                "User-Agent" to UA
            ),
            body = "{}"
        )
        if (res.code !in 200..299) return null
        val json = runCatching { JSONObject(res.body) }.getOrNull() ?: return null
        if (json.optInt("code") != 200) return null
        return json.optJSONObject("data")
    }

    /**
     * 用 CAS 登录态访问图书馆 OPAC，尝试从页面文本里找应还日期。
     * 找不到（页面是前后端分离加载、或需要单独授权）就返回 null。
     */
    private suspend fun fetchOpacDueDate(): String? {
        val jar = mutableMapOf<String, String>()
        val res = Http.request(
            url = OPAC_URL,
            manualRedirects = true,
            maxRedirects = 8,
            dynamicHeaders = { url, _, _ ->
                val headers = LinkedHashMap<String, String>()
                headers["User-Agent"] = UA
                headers["Accept"] = "text/html,application/xhtml+xml,*/*"
                val cookie = cookieHeader(url, jar)
                if (cookie.isNotBlank()) headers["Cookie"] = cookie
                headers
            },
            onSetCookies = { host, cookies -> collectCookies(cookies, host, jar) }
        )
        if (res.code != 200) return null
        if (res.finalUrl.contains("sso.dlut.edu.cn") || res.body.contains("统一身份认证")) return null
        return parseDueDate(res.body)
    }

    private fun parseDueDate(html: String): String? {
        val text = html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
        val dateRegex = Regex("(20\\d{2})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?")
        val keywordRegex = Regex("(应还|到期|归还日期|还书日期)")
        keywordRegex.findAll(text).forEach { match ->
            val window = text.substring(match.range.first, (match.range.first + 40).coerceAtMost(text.length))
            dateRegex.find(window)?.let { d ->
                val y = d.groupValues[1]
                val m = d.groupValues[2].padStart(2, '0')
                val day = d.groupValues[3].padStart(2, '0')
                return "$y-$m-$day"
            }
        }
        return null
    }

    private fun cookieHeader(url: String, jar: Map<String, String>): String {
        val merged = linkedMapOf<String, String>()
        runCatching { CookieManager.getCookie(url) }.getOrNull()
            ?.split(";")?.forEach { part ->
                val pair = part.trim().split("=", limit = 2)
                if (pair.size == 2 && pair[0].isNotBlank()) merged[pair[0]] = pair[1]
            }
        jar.forEach { (k, v) -> merged[k] = v }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun collectCookies(cookies: List<String>, host: String, jar: MutableMap<String, String>) {
        for (raw in cookies) {
            val first = raw.substringBefore(";")
            val index = first.indexOf('=')
            if (index > 0) {
                jar[first.substring(0, index).trim()] = first.substring(index + 1).trim()
            }
            if (host == "sso.dlut.edu.cn" && !raw.contains("Max-Age=0", ignoreCase = true)) {
                val name = first.substringBefore("=").trim()
                if (name == "CASTGC" || name == "TGC") {
                    runCatching {
                        CookieManager.setCookie(
                            "https://sso.dlut.edu.cn/cas/",
                            "$first; Path=/cas; Max-Age=1209600"
                        )
                    }
                }
            }
        }
    }
}