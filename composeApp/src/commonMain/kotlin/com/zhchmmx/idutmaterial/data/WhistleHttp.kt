package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.Build
import com.zhchmmx.idutmaterial.compat.CookieManager
import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.URLEncoder

/**
 * whistlenew 接口的公共请求层。
 *
 * 官方 APK 的所有业务请求都会带上 6 个签名 Header（[WhistleSigner]）以及一组
 * 公共参数（b3.a）：school / device_type / platform / uid / city_id /
 * app_version / identity / verify 等。少任何一个都会被学校网关拒绝：
 *   - 缺 verify  -> 10000「verify no」
 *   - verify 错  -> 10001「verify failed」
 *   - 缺签名     -> 401「a is empty」
 * 这里把公共参数和请求逻辑收敛到一处，虚拟卡和网页桥（httpRequestData）共用。
 */
object WhistleHttp {

    const val BASE = "https://service.m.dlut.edu.cn/whistlenew/index.php"

    data class Response(val code: Int, val body: String)

    /** URL 编码：空格用 %20，和官方 URLEncodedUtils 的输出保持一致。 */
    fun encode(params: Map<String, String>): String =
        params.entries.joinToString("&") { (key, value) ->
            "$key=" + URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        }

    fun commonParams(context: Context): LinkedHashMap<String, String> {
        val params = linkedMapOf(
            "school" to "dlut",
            "device_type" to "android",
            "platform" to "android",
            "uid" to (AuthManager.userId(context) ?: "0"),
            "city_id" to "10",
            "app_version" to "3.3.12",
            "equipment_type" to "phone",
            "os_version" to Build.VERSION.RELEASE.orEmpty(),
            "phone_type" to Build.MODEL.orEmpty(),
            "stu_identity" to ""
        )
        AuthManager.studentNumber(context)?.takeIf { it.isNotBlank() }
            ?.let { params["student_number"] = it }
        AuthManager.identity(context)?.takeIf { it.isNotBlank() }
            ?.let { params["identity"] = it }
        AuthManager.verify(context)?.takeIf { it.isNotBlank() }
            ?.let { params["verify"] = it }
        return params
    }

    /**
     * 发一个带学校签名的请求。
     *
     * @param url 完整地址；[params] 会拼成 query（POST 时放进表单）
     * @param rawParams 为 true 时不追加 [commonParams]，完全按调用方给的参数发
     */
    suspend fun call(
        context: Context,
        url: String,
        params: Map<String, String>,
        method: String = "GET",
        headers: Map<String, String> = emptyMap()
    ): Response {
        val headers0 = headers
        val query = encode(params)
        val target = when {
            query.isBlank() -> url
            url.contains("?") -> "$url&$query"
            else -> "$url?$query"
        }
        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = "Android/${Build.VERSION.RELEASE}"
        headers["Accept"] = "application/json, text/plain, */*"
        CookieManager.getInstance().getCookie(url)
            ?.takeIf { it.isNotBlank() }
            ?.let { headers["Cookie"] = it }
        headers.putAll(headers0)
        headers.putAll(WhistleSigner.headers(query))
        if (method.equals("POST", true)) {
            headers["Content-Type"] = "application/x-www-form-urlencoded; charset=UTF-8"
        }
        val result = Http.request(
            url = if (method.equals("POST", true)) url else target,
            method = method.uppercase(),
            headers = headers,
            body = if (method.equals("POST", true)) query else null
        )
        if (result.code < 0) return Response(-1, result.error.orEmpty())
        WhistleSigner.updateServerTime(
            try {
                JSONObject(result.body)
            } catch (_: Exception) {
                null
            }
        )
        return Response(result.code, result.body)
    }
}
