package com.zhchmmx.idut.data

import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.platform.DeviceInfo
import com.zhchmmx.idut.platform.RsaCipher
import com.zhchmmx.idut.util.Prefs
import com.zhchmmx.idut.util.formEncode
import com.zhchmmx.idut.util.randomHex
import com.zhchmmx.idut.util.whistleEncode
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 账号登录：复刻官方 APK 的 userLoginCas 流程（自 Android 版 WhistleAuth 移植）。
 *
 *   GET service.m.dlut.edu.cn/whistlenew/index.php?m=user&a=userLoginCas
 *       &student_number=&password=<RSA 加密后 Base64>&client_id=&device_type=android...
 *   返回 data.my_info.skey（whistlekey Cookie）、data.verify（lightapp 令牌）、
 *   data.tgtinfo（各业务域 CAS Cookie）。
 *
 * 密码只在本次请求中使用，不落盘；本机只保存 skey、verify 与 TGT。
 */
object WhistleAuth {

    private const val BASE = WhistleHttp.BASE

    private val devicePrefs = Prefs("device")

    /**
     * 官方用同一个 HttpClient 发登录与验证码请求，服务端靠 PHPSESSID 把
     * 验证码会话和登录请求绑在一起。这里手动维护会话 Cookie。
     */
    private var sessionCookie: String = ""

    private fun rememberCookies(cookies: List<String>) {
        val pairs = cookies.mapNotNull { raw ->
            raw.substringBefore(';').trim().takeIf { it.contains('=') }
        }
        if (pairs.isNotEmpty()) {
            sessionCookie = pairs.joinToString("; ")
        }
    }

    /** 持久化设备标识（替代 Android 的 ANDROID_ID，官方仅用作 client_id）。 */
    fun clientId(): String {
        devicePrefs.getString("client_id")?.takeIf { it.isNotBlank() }?.let { return it }
        val id = randomHex(16)
        devicePrefs.edit().putString("client_id", id).apply()
        return id
    }

    data class LoginResult(
        val skey: String,
        val name: String?,
        val studentNumber: String?,
        val tgtJson: String?,
        val verify: String?,
        val identity: String?,
        val userId: String?,
        val pword: String?,
        /** 登录响应 expires_skey，单位小时。 */
        val skeyExpiresHours: Int?
    )

    class LoginException(message: String) : Exception(message)

    /** 学校要求图片验证码；imageBase64 是服务端直接下发的验证码图片。 */
    class CaptchaRequiredException(val imageBase64: String) : Exception("需要图片验证码")

    /** 官方「换一张」接口：m=user&a=checkVerifyImageCode。 */
    suspend fun fetchCaptcha(studentNumber: String): String {
        val body = listOf(
            "verfiy_image_code" to "",
            "type" to "1",
            "student_number" to studentNumber,
            "school" to "dlut",
            "device_type" to "android",
            "platform" to "android",
            "uid" to "0",
            "city_id" to "10"
        ).joinToString("&") { "${it.first}=${formEncode(it.second)}" }

        val headers = LinkedHashMap<String, String>()
        headers["Content-Type"] = "application/x-www-form-urlencoded; charset=UTF-8"
        headers["User-Agent"] = "okhttp/4.12.0"
        headers["Accept"] = "application/json"
        if (sessionCookie.isNotBlank()) headers["Cookie"] = sessionCookie
        headers.putAll(WhistleSigner.headers(body))

        val result = Http.request(
            url = "$BASE?m=user&a=checkVerifyImageCode",
            method = "POST",
            headers = headers,
            body = body,
            onSetCookies = { _, cookies -> rememberCookies(cookies) }
        )
        return try {
            JSONObject(result.body).optJSONObject("data")?.optString("image").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun encryptPassword(password: String): String {
        val encrypted = RsaCipher.encryptPkcs1(password.encodeToByteArray())
        return Base64.encode(encrypted)
    }

    suspend fun login(
        studentNumber: String,
        password: String,
        captchaCode: String = ""
    ): LoginResult {
        val params = linkedMapOf(
            "m" to "user",
            "a" to "userLoginCas",
            // 学校代码是必须参数：缺了会报 60080「获取学校信息错误」
            "school" to "dlut",
            "student_number" to studentNumber,
            "password" to encryptPassword(password),
            "client_id" to clientId(),
            "device_type" to "android",
            // 网关要求官方签名 Header；app_version 与签名配套使用。
            "app_version" to "3.3.12",
            "uid" to "0",
            "platform" to "android",
            "city_id" to "10",
            "equipment_type" to "phone",
            "os_version" to DeviceInfo.osVersion,
            "phone_type" to DeviceInfo.model,
            "stu_identity" to "",
            "verfiy_image_code" to captchaCode,
            "identity" to ""
        )
        val query = params.entries.joinToString("&") { "${it.key}=${whistleEncode(it.value)}" }

        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = "Android/${DeviceInfo.osVersion}"
        headers["Accept"] = "application/json"
        if (sessionCookie.isNotBlank()) headers["Cookie"] = sessionCookie
        headers.putAll(WhistleSigner.headers(query))

        val result = Http.request(
            url = "$BASE?$query",
            method = "GET",
            headers = headers,
            onSetCookies = { _, cookies -> rememberCookies(cookies) }
        )
        if (result.code !in 200..299 && result.body.isBlank()) {
            throw LoginException("连接学校服务器失败，请检查网络后重试")
        }

        val json = try {
            JSONObject(result.body)
        } catch (_: Exception) {
            throw LoginException("服务器返回异常：${result.body.take(120)}")
        }
        WhistleSigner.updateServerTime(json)

        val code = json.optInt("errcode", json.optInt("status", -1))
        if (code != 0) {
            val image = json.optJSONObject("data")?.optString("image").orEmpty()
            // 官方只在 60061 且带 image 时弹验证码；94003 等也会顺手返回一张图。
            if (code == 60061) {
                throw CaptchaRequiredException(image)
            }
            val message = json.optString("errmsg").takeIf { it.isNotBlank() }
                ?: when (code) {
                    94003 -> "用户名或密码有误，请重新输入"
                    60080 -> "学校代码识别失败（dlut），请稍后重试"
                    401 -> "账号或密码不正确"
                    404 -> "学校服务器暂时不可用，请稍后再试"
                    else -> "登录失败（错误码 $code）"
                }
            throw LoginException(message)
        }

        val data = json.optJSONObject("data") ?: throw LoginException("登录失败：返回数据为空")
        val info = data.optJSONObject("my_info") ?: data
        val skey = info.optString("skey")
        if (skey.isBlank()) throw LoginException("登录失败：没有拿到 skey")

        val verify = data.optString("verify").takeIf { it.isNotBlank() }
            ?: info.optString("verify").takeIf { it.isNotBlank() }

        return LoginResult(
            skey = skey,
            name = info.optString("name").takeIf { it.isNotBlank() },
            studentNumber = info.optString("student_number").takeIf { it.isNotBlank() }
                ?: studentNumber,
            tgtJson = data.optJSONArray("tgtinfo")?.toString(),
            verify = verify,
            identity = info.optString("identity").takeIf { it.isNotBlank() },
            userId = info.optString("user_id").takeIf { it.isNotBlank() },
            pword = data.optString("pword").takeIf { it.isNotBlank() }
                ?: info.optString("pword").takeIf { it.isNotBlank() },
            skeyExpiresHours = data.optString("expires_skey").trim().toIntOrNull()
                ?: info.optString("expires_skey").trim().toIntOrNull()
        )
    }
}