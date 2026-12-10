package com.zhchmmx.idutmaterial

import com.zhchmmx.idut.util.AesCfb
import com.zhchmmx.idut.util.Md5
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** 纯 Kotlin MD5 / AES-CFB 与 JVM javax 实现逐字节对齐（体育签名 / WebVPN 依赖）。 */
class CryptoParityTest {

    @Test
    fun md5MatchesJvm() {
        val samples = listOf(
            "",
            "abc",
            "key=8d6c5b73a50d4707bd71c93882ddbc8b",
            "a=1&b=2&key=8d6c5b73a50d4707bd71c93882ddbc8b",
            "中文混合 mixed 123 !@#",
            Random.nextBytes(200).joinToString("") { (it.toInt() and 0xff).toString(16) }
        )
        for (s in samples) {
            val expect = MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
            assertArrayEquals("md5 mismatch for: $s", expect, Md5.digest(s.encodeToByteArray()))
        }
    }

    @Test
    fun aesCfbMatchesJvm() {
        val key = "Wxzxvpn2023key@\$".toByteArray(Charsets.UTF_8)
        val hosts = listOf("202.118.65.138", "service.m.dlut.edu.cn", "a", "abcdefghijklmnopqrst")
        for (host in hosts) {
            val padded = host + "0".repeat((16 - host.length % 16) % 16)
            val data = padded.toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance("AES/CFB/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key))
            val expect = cipher.doFinal(data)
            assertArrayEquals("aes-cfb mismatch for: $host", expect, AesCfb.encrypt(key, key, data))
        }
    }
}