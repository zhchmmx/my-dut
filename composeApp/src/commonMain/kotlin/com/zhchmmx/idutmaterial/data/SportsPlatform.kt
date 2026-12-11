package com.zhchmmx.idutmaterial.data

import com.zhchmmx.idutmaterial.compat.Locale
import com.zhchmmx.idutmaterial.compat.PlatformContext
import com.zhchmmx.idutmaterial.compat.formatString

import com.zhchmmx.idutmaterial.compat.URLEncoder
import com.zhchmmx.idut.util.AesCfb
import com.zhchmmx.idut.util.Md5
import com.zhchmmx.idut.util.parseUrlParts

/**
 * 体育与健康校园智慧体育平台（iSCP）的地址与签名工具。
 *
 * 平台前端把 DLUT 的部署地址写死成内网 202.118.65.138:8081；
 * 校内可直接访问，校外则通过学校 WebVPN（网瑞达 wengine）访问。
 */
object SportsPlatform {

    const val DIRECT_ORIGIN = "http://202.118.65.138:8081"
    const val WEBVPN_ORIGIN = "https://webvpn.dlut.edu.cn"
    const val WEBVPN_LOGIN = "$WEBVPN_ORIGIN/login?cas_login=true"

    const val PATH_PHYSIQUE = "/mobile/#/physica"
    const val PATH_RUN = "/mobile/#/extExercise"

    private const val SIGN_KEY = "8d6c5b73a50d4707bd71c93882ddbc8b"
    private const val VPN_KEY = "Wxzxvpn2023key@\$"

    fun directUrl(path: String): String = DIRECT_ORIGIN + path

    fun webVpnUrl(path: String): String = wrap(DIRECT_ORIGIN + path)

    /**
     * 官方 iDUT 的模块点击链路：
     * - websso：在 URL 后追加 ip=service.m.dlut.edu.cn&verify=<verify>；
     * - proxy：在 URL 后追加 token=<verify>；
     * - lightapp/native：原样打开。
     * 这些参数是官方 WhistleUtils.o / b.a.a.b.f.d 里的真实行为。
     */
    fun officialUrl(raw: String, type: String?, verify: String?): String {
        if (verify.isNullOrBlank()) return raw
        return when (type?.lowercase()) {
            "websso" -> appendQuery(
                raw,
                listOf(
                    "ip" to "service.m.dlut.edu.cn",
                    "verify" to verify
                )
            )

            "proxy" -> appendQuery(raw, listOf("token" to verify))
            else -> raw
        }
    }

    fun isWebVpn(url: String): Boolean = url.startsWith(WEBVPN_ORIGIN)

    /**
     * 体育平台的入口地址。Android 和 iOS 都先问学校服务端下发的原版入口，
     * 没有再退回写死的 /mobile 地址；这样平台换域名/加 verify 时两端一起生效。
     */
    suspend fun entryUrl(
        context: PlatformContext,
        path: String,
        force: Boolean = false
    ): String {
        val app = runCatching {
            SchoolAppRepository.resolve(context, force = force)
        }.getOrNull()
        val raw = app?.url?.takeIf { it.startsWith("http") } ?: directUrl(path)
        return officialUrl(raw, app?.type, AuthManager.verify(context))
    }

    /**
     * WebVPN 下平台页面的 mobile-server-config.js 会被代理回来，但里面仍写着
     * 内网 202.118.65.138:8081。Android 直接在 shouldInterceptRequest 里换掉这个文件；
     * iOS 没有等价能力，所以把同一份配置放在 common，至少保证两个平台地址一致。
     */
    fun mobileConfigScript(): String {
        val base = wrap("$DIRECT_ORIGIN/")
        val base2 = wrap("$DIRECT_ORIGIN/serviceGui/")
        val ftp = wrap("http://202.118.65.138:8000/image")
        return """
            const serverConfig = {
              BASE_URL: "$base",
              BASE_URL2: "$base2",
              BASE_URL_FTP: "$ftp",
              BASE_URL_IMG: "$ftp",
              VER_CODE: true,
              MOCK: false,
              COLLEGE: "DLLG"
            };
        """.trimIndent()
    }

    private fun appendQuery(raw: String, params: List<Pair<String, String>>): String {
        if (params.isEmpty()) return raw
        val fragmentIndex = raw.indexOf('#')
        val base = if (fragmentIndex >= 0) raw.substring(0, fragmentIndex) else raw
        val fragment = if (fragmentIndex >= 0) raw.substring(fragmentIndex) else ""
        val separator = when {
            !base.contains('?') -> "?"
            base.endsWith('?') || base.endsWith('&') -> ""
            else -> "&"
        }
        val query = params.joinToString("&") { (key, value) ->
            URLEncoder.encode(key, "UTF-8") + "=" + URLEncoder.encode(value, "UTF-8")
        }
        return base + separator + query + fragment
    }

    /**
     * 把内网地址转成 WebVPN 地址。格式与 wengine 前端一致：
     * /http-8081/<hex(iv) + hex(cipher).take(host.length * 2)><path>
     */
    fun wrap(target: String): String {
        return try {
            val uri = parseUrlParts(target)
            val scheme = uri.scheme.lowercase()
            val host = uri.host.ifBlank { return target }
            val port = uri.port
            val path = buildString {
                append(uri.rawPath.ifBlank { "/" })
                uri.rawQuery?.let { append("?").append(it) }
                uri.rawFragment?.let { append("#").append(it) }
            }
            val paddedHost = host + "0".repeat((16 - host.length % 16) % 16)
            val keyBytes = VPN_KEY.encodeToByteArray()
            val cipherHex = AesCfb.encrypt(keyBytes, keyBytes, paddedHost.encodeToByteArray()).toHex()
            val encryptedHost = keyBytes.toHex() + cipherHex.take(host.length * 2)
            val portPart = if (port > 0 && port != defaultPort(scheme)) "-$port" else ""
            "$WEBVPN_ORIGIN/$scheme$portPart/$encryptedHost$path"
        } catch (_: Exception) {
            target
        }
    }

    /**
     * 平台前端的签名规则：参数 key 排序后拼成 key=value&...，末尾追加 &key=...，
     * 取 MD5 并转大写。空值、sign 自身不参与签名。
     */
    fun sign(params: Map<String, String?>): String {
        val filtered = params
            .filter { (key, value) -> key != "sign" && !value.isNullOrBlank() }
            .entries.sortedBy { it.key }
        val raw = buildString {
            filtered.forEach { (key, value) ->
                append(key).append('=').append(value).append('&')
            }
            append("key=").append(SIGN_KEY)
        }
        return md5(raw).uppercase()
    }

    private fun defaultPort(scheme: String): Int = if (scheme == "https") 443 else 80

    private fun md5(value: String): String {
        val digest = Md5.digest(value.encodeToByteArray())
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String {
        // 必须按无符号输出：byte.toLong() 对负数字节会得到 "-1"，
        // 拼出来的 hex 整体错位，体育平台验签直接失败。
        val digits = "0123456789abcdef"
        val out = StringBuilder(size * 2)
        for (byte in this) {
            val v = byte.toInt() and 0xff
            out.append(digits[v ushr 4]).append(digits[v and 0x0f])
        }
        return out.toString()
    }
}
