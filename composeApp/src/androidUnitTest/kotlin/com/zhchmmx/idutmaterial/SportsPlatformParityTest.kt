package com.zhchmmx.idutmaterial

import com.zhchmmx.idutmaterial.data.SportsPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 体育平台签名与 WebVPN 地址的逐字节对拍。
 *
 * 这两处一旦有一个字节不对，体测测评/校园跑打开就是白屏或 403，
 * 而单元测试里看不出来——所以拿 JVM 原生的 MessageDigest / javax.crypto
 * 算出期望值，和纯 Kotlin 实现比对。
 */
class SportsPlatformParityTest {

    private val signKey = "8d6c5b73a50d4707bd71c93882ddbc8b"
    private val vpnKey = "Wxzxvpn2023key@\$"

    private fun ByteArray.hex(): String =
        joinToString("") { "%02x".format(it) }

    private fun jvmMd5Upper(value: String): String =
        MessageDigest.getInstance("MD5").digest(value.toByteArray(Charsets.UTF_8))
            .hex().uppercase()

    private fun jvmAesCfbHex(plain: String): String {
        val keyBytes = vpnKey.toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CFB/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            IvParameterSpec(keyBytes)
        )
        return cipher.doFinal(plain.toByteArray(Charsets.UTF_8)).hex()
    }

    @Test
    fun sign_matchesJvmMd5() {
        val params = linkedMapOf(
            "sign" to "ignored",
            "empty" to null,
            "b" to "2",
            "a" to "1",
            "c" to "3"
        )
        val raw = "a=1&b=2&c=3&key=$signKey"
        assertEquals(jvmMd5Upper(raw), SportsPlatform.sign(params))
    }

    @Test
    fun wrap_matchesJvmAesCfb() {
        val target = "http://202.118.65.138:8081/"
        val host = "202.118.65.138"
        val padded = host + "0".repeat((16 - host.length % 16) % 16)
        val expected = SportsPlatform.WEBVPN_ORIGIN + "/http-8081/" +
            vpnKey.toByteArray(Charsets.UTF_8).hex() +
            jvmAesCfbHex(padded).take(host.length * 2) +
            "/"
        assertEquals(expected, SportsPlatform.wrap(target))
    }

    @Test
    fun wrap_outputHasNoMinusSign() {
        // 负数 hex 的典型症状：地址里出现 '-'，WebVPN 直接 404。
        val wrapped = SportsPlatform.wrap("http://202.118.65.138:8081/mobile/#/physica")
        assertTrue(wrapped, !wrapped.substringAfter("/http-8081/").contains('-'))
    }

    @Test
    fun physiqueUrlShape() {
        assertEquals(
            "http://202.118.65.138:8081/mobile/#/physica",
            SportsPlatform.directUrl(SportsPlatform.PATH_PHYSIQUE)
        )
    }
}
