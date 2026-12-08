package com.zhchmmx.idut.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.formEncode

/**
 * 玉兰卡余额读取（自 Android 版 CardRepository 移植）。
 *
 * 优先走官方 lightapp 接口：
 *   GET https://lightapp.m.dlut.edu.cn/api/library/library/ecard?verify={verify}
 *   返回 data: [{ title, value }]，第一项的 value 就是余额。
 * verify 来自账号登录响应；没有 verify 时由界面引导打开官方玉兰卡 H5。
 * 只读余额；充值、流水、挂失仍由官方玉兰卡 H5 处理。
 */
object CardRepository {

    private const val LIGHTAPP_URL =
        "https://lightapp.m.dlut.edu.cn/api/library/library/ecard"

    private val prefs = Prefs("card_balance_cache")
    private const val CACHE_BALANCE = "balance"

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    data class CardInfo(
        val balance: String,
        val lastTime: String?,
        val source: String
    )

    sealed class Result {
        data class Ok(val info: CardInfo) : Result()
        data class NeedLogin(val message: String) : Result()
        data class Error(
            val message: String,
            val debug: String,
            val needLogin: Boolean = false
        ) : Result()
    }

    fun cached(): CardInfo? {
        val balance = prefs.getString(CACHE_BALANCE, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return CardInfo(balance = balance, lastTime = null, source = "上次同步")
    }

    suspend fun load(): Result {
        val debug = StringBuilder()
        val verify = AuthManager.verify()

        // 有 verify 时走官方签名接口；没有时也先试一次仅带 whistlekey Cookie 的请求。
        val lightappUrl = if (verify.isNullOrBlank()) {
            debug.appendLine("本机没有 verify：先尝试仅带 whistlekey Cookie 的 lightapp 请求")
            LIGHTAPP_URL
        } else {
            "$LIGHTAPP_URL?verify=${formEncode(verify)}"
        }
        val response = request(lightappUrl, debug)
        if (response.code in 200..299) {
            parseLightapp(response.body)?.let {
                cache(it.balance)
                return Result.Ok(it)
            }
            debug.appendLine("lightapp 返回了，但没有解析到余额")
            debug.appendLine(response.body.take(180))
        } else {
            debug.appendLine("lightapp HTTP ${response.code}")
        }

        if (verify.isNullOrBlank()) {
            return Result.NeedLogin(
                "当前是网页登录态，原生接口需要 verify。可打开官方玉兰卡网页查看余额。"
            )
        }

        return Result.Error(
            message = "没有读到余额。可能是学校接口临时不可用，请稍后重试。",
            debug = debug.toString()
        )
    }

    fun cache(balance: String) {
        if (balance.isBlank()) return
        prefs.edit().putString(CACHE_BALANCE, balance).apply()
    }

    private fun parseLightapp(body: String): CardInfo? {
        val json = try {
            JSONObject(body)
        } catch (_: Exception) {
            return null
        }
        if (json.optInt("errcode", 0) != 0) return null

        val data = json.opt("data") ?: return null
        val items: List<JSONObject> = when (data) {
            is JSONArray -> (0 until data.length()).mapNotNull { data.optJSONObject(it) }
            is JSONObject -> listOf(data)
            else -> emptyList()
        }
        if (items.isEmpty()) return null

        val chosen = items.firstOrNull {
            it.optString("title").contains("余额") || it.optString("title").contains("玉兰")
        } ?: items.first()

        val balance = cleanMoney(chosen.optString("value"))
        if (balance.isBlank()) return null

        val lastTime = listOf("last_time", "lastTime", "update_time", "time")
            .map { chosen.optString(it) }
            .firstOrNull { it.isNotBlank() }

        return CardInfo(
            balance = balance,
            lastTime = lastTime,
            source = "玉兰卡接口"
        )
    }

    private fun cleanMoney(raw: String): String {
        val cleaned = raw
            .replace("\"", "")
            .replace("'", "")
            .replace("¥", "")
            .replace("￥", "")
            .replace("元", "")
            .replace(",", "")
            .trim()
        return Regex("""-?\d+(?:\.\d{1,2})?""").find(cleaned)?.value.orEmpty()
    }

    private suspend fun request(url: String, debug: StringBuilder): Http.Result {
        val result = Http.request(
            url = url,
            method = "GET",
            manualRedirects = true,
            maxRedirects = 6,
            dynamicHeaders = { hopUrl, _, _ ->
                val headers = LinkedHashMap<String, String>()
                headers["User-Agent"] = UA
                headers["Accept"] = "application/json, text/html;q=0.9,*/*;q=0.8"
                headers["Accept-Language"] = "zh-CN,zh;q=0.9"
                headers["Referer"] = "https://card.m.dlut.edu.cn/"
                CookieBridge.getCookie(hopUrl)?.takeIf { it.isNotBlank() }
                    ?.let { headers["Cookie"] = it }
                headers
            }
        )
        debug.appendLine("GET ${redact(url)} -> ${result.code}")
        return result
    }

    private fun redact(url: String): String =
        if (url.contains("verify=")) url.substringBefore("?") + "?verify=***" else url
}