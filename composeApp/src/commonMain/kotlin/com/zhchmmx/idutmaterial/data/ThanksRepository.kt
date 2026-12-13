package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.getSharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 感谢名单：内容不写死在客户端，源文件是仓库根目录的 thanks.json，
 * 改名单只要改那个文件再推上去，不用发版。
 */
data class ThanksEntry(
    val name: String,
    /** GitHub 用户名；留空表示没有账号，名字就只是普通文字，不跳转。 */
    val id: String,
    val contribution: String
)

data class ThanksList(
    val footer: String,
    val entries: List<ThanksEntry>
)

sealed interface ThanksResult {
    data class Ok(val list: ThanksList, val fromCache: Boolean) : ThanksResult
    data class Failure(val message: String) : ThanksResult
}

object ThanksRepository {

    private const val PREFS = "thanks_cache"
    private const val KEY_RAW = "raw_json"
    private const val RAW_URL =
        "https://raw.githubusercontent.com/zhchmmx/my-dut/main/thanks.json"

    private val MIRRORS = listOf(
        "",
        "https://gh-proxy.com/",
        "https://gh-proxy.org/"
    )

    /** 填了 id 才有点击跳转，指向这个人的 GitHub 主页。 */
    fun profileUrl(id: String): String? =
        id.trim().takeIf { it.isNotBlank() }?.let { "https://github.com/$it" }

    suspend fun load(context: Context): ThanksResult = withContext(Dispatchers.Default) {
        for (prefix in MIRRORS) {
            val text = try {
                val r = Http.request(
                    url = prefix + RAW_URL,
                    headers = mapOf(
                        "Accept" to "application/json",
                        "User-Agent" to "MyDUT"
                    ),
                    manualRedirects = true
                )
                if (r.code in 200..299) r.body else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val parsed = text?.let { parse(it) }
            if (parsed != null) {
                cache(context, text)
                return@withContext ThanksResult.Ok(parsed, fromCache = false)
            }
        }

        // 拉不到就用上次成功的那份，免得校园网里直接空着。
        val cached = prefs(context).getString(KEY_RAW, null)?.let { parse(it) }
        if (cached != null) {
            return@withContext ThanksResult.Ok(cached, fromCache = true)
        }
        ThanksResult.Failure("名单加载失败，点这里重试。")
    }

    private fun parse(text: String): ThanksList? = try {
        val root = JSONObject(text)
        val array = root.optJSONArray("entries")
        val entries = mutableListOf<ThanksEntry>()
        if (array != null) {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val name = item.optString("name").trim()
                if (name.isBlank()) continue
                entries += ThanksEntry(
                    name = name,
                    id = item.optString("id").trim(),
                    contribution = item.optString("contribution").trim()
                )
            }
        }
        if (entries.isEmpty()) {
            null
        } else {
            ThanksList(footer = root.optString("footer").trim(), entries = entries)
        }
    } catch (_: Exception) {
        null
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, 0)

    private fun cache(context: Context, text: String) {
        prefs(context).edit().putString(KEY_RAW, text).apply()
    }
}
