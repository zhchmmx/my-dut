package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.compat.Build
import com.zhchmmx.idutmaterial.compat.Base64
import com.zhchmmx.idutmaterial.compat.Log
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.http.Http
import com.zhchmmx.idut.platform.DeviceInfo
import com.zhchmmx.idut.platform.RsaCipher
import com.zhchmmx.idutmaterial.compat.URLEncoder

/**
 * 账号登录：复刻官方 APK 的 userLoginCas 流程。
 *
 * 官方实现（b/a/a/b/f/i.java）：
 *   GET  service.m.dlut.edu.cn/whistlenew/index.php?m=user&a=userLoginCas
 *        &student_number=&password=<RSA 加密后 Base64>&client_id=&device_type=android
 *        &verfiy_image_code=&identity=
 *   返回 data.my_info.skey（写 whistlekey Cookie）、data.verify（lightapp 接口令牌）、
 *   data.tgtinfo（各业务域 CAS Cookie）。
 *
 * 密码只在本次请求中使用，不落盘；本机只保存 skey、verify 与 TGT。
 */
object WhistleAuth {

    private const val BASE = "https://service.m.dlut.edu.cn/whistlenew/index.php"

    /**
     * 官方用同一个 Apache HttpClient 发登录与验证码请求，服务端靠 PHP 的
     * PHPSESSID 把验证码会话和登录请求绑在一起。HttpURLConnection 默认不保存
     * Cookie，所以这里手动维护会话 Cookie；否则每次提交都被当成新会话，
     * 表现就是输入验证码后不断刷新新图。
     */
    private var sessionCookie: String = ""

    private fun cookieHeader(): Map<String, String> =
        if (sessionCookie.isNotBlank()) mapOf("Cookie" to sessionCookie) else emptyMap()

    private fun rememberCookie(setCookies: List<String>) {
        val pairs = setCookies.mapNotNull { raw ->
            raw.substringBefore(';').trim().takeIf { it.contains('=') }
        }
        if (pairs.isNotEmpty()) {
            sessionCookie = pairs.joinToString("; ")
        }
    }

    /** 与 APK 内硬编码的 RSA 公钥一致（PKCS#1 / X.509 SubjectPublicKeyInfo）。 */
    private const val RSA_PUBLIC_KEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQC56WdUBaNlw4hSWqmccMHk/1u1L4KGch60ewyB0TdLD80hNfuoP8ddXv" +
            "+Ql5de5fmMrlHoX9+fSlCsO7J0/fcDl2GjpgpgBT1wdEPBis4sGmAGzAJ+prIJxjXVmpJFl3ldzqzqA2LGGS/nASPZP" +
            "/z9zhKDv1Z2BFj62RjNSgXIkQIDAQAB"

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
        val skeyExpiresHours: Int?,
        /** 官方 my_info.id_photo：Base64 的校园卡证件照。 */
        val avatarPhoto: String? = null,
        /** 官方 my_info.head：个人头像地址（可能为空或 "NULL"）。 */
        val avatarUrl: String? = null
    )

    class LoginException(message: String) : Exception(message)

    /** 学校要求图片验证码；imageBase64 是服务端直接下发的验证码图片。 */
    class CaptchaRequiredException(val imageBase64: String) : Exception("需要图片验证码")

    /**
     * 官方「换一张」接口：m=user&a=checkVerifyImageCode。
     * 登录响应本身通常已带 image；只有 image 为空时才需要再拉一次。
     */
    suspend fun fetchCaptcha(context: Context, studentNumber: String): String {
        val body = listOf(
            "verfiy_image_code" to "",
            "type" to "1",
            "student_number" to studentNumber,
            "school" to "dlut",
            "device_type" to "android",
            "platform" to "android",
            "uid" to "0",
            "city_id" to "10"
        ).joinToString("&") {
            "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}"
        }
        val headers = LinkedHashMap<String, String>()
        headers["Content-Type"] = "application/x-www-form-urlencoded; charset=UTF-8"
        headers["User-Agent"] = "okhttp/4.12.0"
        headers["Accept"] = "application/json"
        headers.putAll(cookieHeader())
        headers.putAll(WhistleSigner.headers(body))
        val text = try {
            val r = Http.request(
                url = "$BASE?m=user&a=checkVerifyImageCode",
                method = "POST", headers = headers, body = body,
                onSetCookies = { _, cookies -> rememberCookie(cookies) }
            )
            r.body
        } catch (e: Exception) {
            ""
        }
        return try {
            JSONObject(text).optJSONObject("data")?.optString("image").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun encryptPassword(password: String): String =
        Base64.encodeToString(
            RsaCipher.encryptPkcs1(password.encodeToByteArray()),
            Base64.NO_WRAP
        )

    suspend fun login(
        context: Context,
        studentNumber: String,
        password: String,
        captchaCode: String = ""
    ): LoginResult {
        val clientId = com.zhchmmx.idutmaterial.compat.stableDeviceId(context)

        val params = linkedMapOf(
            "m" to "user",
            "a" to "userLoginCas",
            // 学校代码是必须参数：缺了会报 60080「获取学校信息错误」
            "school" to "dlut",
            "student_number" to studentNumber,
            "password" to encryptPassword(password),
            "client_id" to clientId,
            "device_type" to "android",
            // 官方 b3.a 会在每个请求上补这些公共参数；登录接口也走同一套。
            // app_version 只有在补齐官方签名 Header 后才可用；1.3.6 没有签名，
            // 网关看到 >=10 的版本号会直接返回 401「a is empty」。
            "app_version" to "3.3.12",
            "uid" to "0",
            "platform" to "android",
            "city_id" to "10",
            "equipment_type" to "phone",
            "os_version" to Build.VERSION.RELEASE.orEmpty(),
            "phone_type" to Build.MODEL.orEmpty(),
            "stu_identity" to "",
            "verfiy_image_code" to captchaCode,
            "identity" to ""
        )
        val query = params.entries.joinToString("&") {
            "${it.key}=${URLEncoder.encode(it.value, "UTF-8").replace("+", "%20")}"
        }

        val headers = LinkedHashMap<String, String>()
        headers["User-Agent"] = "Android/${Build.VERSION.RELEASE}"
        headers["Accept"] = "application/json"
        headers.putAll(cookieHeader())
        headers.putAll(WhistleSigner.headers(query))
        val r = Http.request(
            url = "$BASE?$query", method = "GET", headers = headers,
            onSetCookies = { _, cookies -> rememberCookie(cookies) }
        )
        if (r.code < 0) {
            Log.e("WhistleAuth", "login failed: ${r.error}")
            throw LoginException("连接学校服务器失败，请检查网络后重试")
        }
        val body = r.body

        val json = try {
            JSONObject(body)
        } catch (_: Exception) {
            throw LoginException("服务器返回异常：${body.take(120)}")
        }
        WhistleSigner.updateServerTime(json)

        val code = json.optInt("errcode", json.optInt("status", -1))
        if (code != 0) {
            val image = json.optJSONObject("data")?.optString("image").orEmpty()
            // 官方只在 60061 且带 image 时弹验证码；94003 等服务端
            // 也会顺手返回一张图，不能因此把“密码错误”误判成验证码。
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
            // 官方 checkCasService 换票用的令牌，登录时随 tgtinfo 一起下发。
            pword = data.optString("pword").takeIf { it.isNotBlank() }
                ?: info.optString("pword").takeIf { it.isNotBlank() },
            skeyExpiresHours = data.optString("expires_skey").trim().toIntOrNull()
                ?: info.optString("expires_skey").trim().toIntOrNull(),
            avatarPhoto = info.optString("id_photo").takeIf { it.isNotBlank() },
            avatarUrl = info.optString("head").takeIf {
                it.isNotBlank() && !it.equals("NULL", ignoreCase = true)
            }
        )
    }
}
