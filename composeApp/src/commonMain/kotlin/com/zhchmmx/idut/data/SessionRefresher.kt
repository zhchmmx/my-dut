package com.zhchmmx.idut.data

import com.zhchmmx.idut.json.JSONObject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 教务登录态的按需续期（自 Android 版 SessionRefresher 移植）。
 *
 * 打开教务网页/课表前检查票据年龄：超过第一张票 expires / 2 就调
 * m=user&a=checkCasService，带上 tgtinfo 和 pword 换一张新票，不需要学号密码。
 */
object SessionRefresher {

    private val mutex = Mutex()

    /**
     * @param force 页面已经报 NeedLogin 时传 true，跳过年龄判断直接换票。
     * @return true 表示登录态可用，可以继续读数据。
     */
    suspend fun ensure(force: Boolean = false): Boolean = mutex.withLock {
        if (AuthManager.skey().isNullOrBlank()) return@withLock false
        AuthManager.injectSession()
        if (!force && !AuthManager.casRefreshDue()) return@withLock true
        if (refreshCas()) return@withLock true
        // 换票失败时，旧票可能还在服务端活着，最后试一次真实业务请求。
        Diagnostics.log("换票失败，回退真实请求")
        ScheduleRepository.touchSession()
    }

    /** 官方 e.p() 规则续 skey：超过 expires_skey / 2 就调 getSkeyInfo。 */
    suspend fun ensureSkey() {
        if (!AuthManager.skeyRefreshDue()) return
        val params = linkedMapOf("m" to "statistics", "a" to "getSkeyInfo")
        WhistleHttp.commonParams().forEach { (key, value) ->
            if (!params.containsKey(key)) params[key] = value
        }
        val response = WhistleHttp.call(WhistleHttp.BASE, params)
        val root = runCatching { JSONObject(response.body) }.getOrNull()
        val data = root?.optJSONObject("data")
        val skey = data?.optString("skey")?.trim().orEmpty()
        if (response.code !in 200..299 || root == null || root.optInt("ret", -1) != 0 || skey.isBlank()) {
            AuthManager.markSkeyStatus(
                "失败 http=${response.code} ret=${root?.optInt("ret", -1)} " +
                    "errcode=${root?.optInt("errcode", 0)}"
            )
            Diagnostics.log("skey续期失败 ${AuthManager.skeyRefreshStatus()}")
            return
        }
        val expires = data?.optString("expires_skey")?.trim()?.toIntOrNull()
        AuthManager.updateSkey(skey, expires)
        AuthManager.markSkeyStatus("成功 有效期${expires ?: "未知"}h")
        Diagnostics.log("skey续期成功 有效期${expires ?: "未知"}h")
    }

    /** 调官方 checkCasService 换一张新票。 */
    private suspend fun refreshCas(): Boolean {
        val tgtJson = AuthManager.tgtJson() ?: return false
        val pword = AuthManager.pword() ?: return false
        val student = AuthManager.studentNumber() ?: return false

        val params = linkedMapOf(
            "m" to "user",
            "a" to "checkCasService",
            "tgtinfo" to tgtJson,
            "pword" to pword,
            "student_number" to student
        )
        WhistleHttp.commonParams().forEach { (key, value) ->
            if (!params.containsKey(key)) params[key] = value
        }

        val response = WhistleHttp.call(WhistleHttp.BASE, params)
        val root = runCatching { JSONObject(response.body) }.getOrNull()
        val data = root?.optJSONObject("data")
        // 官方 UserLoginResult.needReLogin(): data.code == 401
        val code = data?.optInt("code", 0) ?: 0
        val tgt = data?.optJSONArray("tgtinfo")
        if (response.code !in 200..299 || root == null || root.optInt("ret", -1) != 0 ||
            code == 401 || tgt == null || tgt.length() == 0
        ) {
            Diagnostics.log(
                "换票失败 http=${response.code} ret=${root?.optInt("ret", -1)} " +
                    "errcode=${root?.optInt("errcode", 0)} code=$code tgt=${tgt?.length() ?: -1}"
            )
            return false
        }
        val newPword = data.optString("pword").takeIf { it.isNotBlank() }
        AuthManager.updateCasSession(tgt.toString(), newPword)
        Diagnostics.log("换票成功 ${tgt.length()} 张")
        return true
    }
}