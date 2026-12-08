package com.zhchmmx.idut.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.platform.CookieBridge
import com.zhchmmx.idut.platform.DeviceInfo
import com.zhchmmx.idut.util.whistleEncode

/**
 * whistlenew 接口的公共请求层（自 Android 版 WhistleHttp 移植）。
 *
 * 所有业务请求都带 6 个签名 Header（WhistleSigner）和一组公共参数（b3.a）：
 * school / device_type / platform / uid / city_id / app_version / identity / verify 等。
 *
 * KMP 说明：device_type / platform / app_version 保持官方 Android 客户端的取值，
 * 学校网关按这套参数校验签名；os_version / phone_type 反映真实设备。
 */
object WhistleHttp {

    const val BASE = "https://service.m.dlut.edu.cn/whistlenew/index.php"

    data class Response(val code: Int, val body: String)

    fun encode(params: Map<String, String>): String =
        params.entries.joinToString("&") { (key, value) -> "$key=${whistleEncode(value)}" }

    fun commonParams(): LinkedHashMap<String, String> {
        val params = linkedMapOf(
            "school" to "dlut",
            "device_type" to "android",
            "platform" to "android",
            "uid" to (AuthManager.userId() ?: "0"),
            "city_id" to "10",
            "app_version" to "3.3.12",
            "equipment_type" to "phone",
            "os_version" to DeviceInfo.osVersion,
            "phone_type" to DeviceInfo.model,
            "stu_identity" to ""
        )
        AuthManager.studentNumber()?.takeIf { it.isNotBlank() }
            ?.let { params["student_number"] = it }
        AuthManager.identity()?.takeIf { it.isNotBlank() }
            ?.let { params["identity"] = it }
        AuthManager.verify()?.takeIf { it.isNotBlank() }
            ?.let { params["verify"] = it }
        return params
    }

    /** 发一个带学校签名的请求；params 拼成 query（POST 时放进表单）。 */
    suspend fun call(
        url: String,
        params: Map<String, String>,
        method: String = "GET",
        headers: Map<String, String> = emptyMap()
    ): Response {
        val query = encode(params)
        val target = when {
            query.isBlank() -> url
            url.contains("?") -> "$url&$query"
            else -> "$url?$query"
        }
        val isPost = method.equals("POST", true)

        val allHeaders = LinkedHashMap<String, String>()
        allHeaders["User-Agent"] = "Android/${DeviceInfo.osVersion}"
        allHeaders["Accept"] = "application/json, text/plain, */*"
        CookieBridge.getCookie(url)?.takeIf { it.isNotBlank() }
            ?.let { allHeaders["Cookie"] = it }
        allHeaders.putAll(headers)
        allHeaders.putAll(WhistleSigner.headers(query))
        if (isPost) {
            allHeaders["Content-Type"] = "application/x-www-form-urlencoded; charset=UTF-8"
        }

        val result = Http.request(
            url = if (isPost) url else target,
            method = if (isPost) "POST" else "GET",
            headers = allHeaders,
            body = if (isPost) query else null
        )
        WhistleSigner.updateServerTime(
            try {
                JSONObject(result.body)
            } catch (_: Exception) {
                null
            }
        )
        return Response(result.code, result.body.ifEmpty { result.error.orEmpty() })
    }
}