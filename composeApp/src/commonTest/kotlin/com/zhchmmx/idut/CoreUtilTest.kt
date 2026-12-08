package com.zhchmmx.idut

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.json.JSONTokener
import com.zhchmmx.idut.util.Sha256
import com.zhchmmx.idut.util.formDecode
import com.zhchmmx.idut.util.formEncode
import com.zhchmmx.idut.util.hmacSha256Hex
import com.zhchmmx.idut.util.resolveUrl
import com.zhchmmx.idut.util.toHex
import com.zhchmmx.idut.util.whistleEncode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoreUtilTest {

    @Test
    fun sha256Abc() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.digest("abc".encodeToByteArray()).toHex()
        )
    }

    @Test
    fun sha256Empty() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.digest(ByteArray(0)).toHex()
        )
    }

    @Test
    fun sha256Long() {
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Sha256.digest(
                "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()
            ).toHex()
        )
    }

    @Test
    fun hmacRfc4231Case2() {
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            hmacSha256Hex("what do ya want for nothing?", "Jefe")
        )
    }

    @Test
    fun urlEncoderMatchesJava() {
        assertEquals("a+b%2Fc", formEncode("a b/c"))
        assertEquals("a%20b%2Fc", whistleEncode("a b/c"))
        assertEquals("%E5%A4%A7%E5%B7%A5", formEncode("大工"))
        assertEquals("a-b_c.d*e", formEncode("a-b_c.d*e"))
        assertEquals("大 工/x", formDecode("%E5%A4%A7+%E5%B7%A5%2Fx"))
    }

    @Test
    fun resolveRedirects() {
        assertEquals(
            "https://sso.dlut.edu.cn/cas/login?service=x",
            resolveUrl("http://jxgl.dlut.edu.cn/student/for-std/course-table", "https://sso.dlut.edu.cn/cas/login?service=x")
        )
        assertEquals(
            "http://jxgl.dlut.edu.cn/student/login",
            resolveUrl("http://jxgl.dlut.edu.cn/student/for-std/course-table", "/student/login")
        )
        assertEquals(
            "http://jxgl.dlut.edu.cn/a",
            resolveUrl("http://jxgl.dlut.edu.cn/student/", "//jxgl.dlut.edu.cn/a")
        )
        assertEquals(
            "http://jxgl.dlut.edu.cn/student/for-std/info/1",
            resolveUrl("http://jxgl.dlut.edu.cn/student/for-std/course-table", "info/1")
        )
        assertEquals(
            "http://jxgl.dlut.edu.cn/student/info/1",
            resolveUrl("http://jxgl.dlut.edu.cn/student/for-std/course-table", "../info/1")
        )
    }

    @Test
    fun jsonOptSemantics() {
        val obj = JSONObject("""{"a":1,"b":"2","c":true,"d":null,"e":{"x":"y"},"f":[1,2]}""")
        assertEquals("1", obj.optString("a"))
        assertEquals(2, obj.optInt("b"))
        assertTrue(obj.optBoolean("c"))
        assertEquals(JSONObject.NULL, obj.opt("d"))
        assertEquals("y", obj.optJSONObject("e")?.optString("x"))
        assertEquals(2, obj.optJSONArray("f")?.length())
        assertEquals("", obj.optString("missing"))
        assertEquals(7, obj.optInt("missing", 7))
    }

    @Test
    fun jsonRoundTrip() {
        val obj = JSONObject()
            .put("name", "大工")
            .put("weeks", JSONArray(listOf(1, 2, 3)))
            .put("nullish", JSONObject.NULL)
        val parsed = JSONObject(obj.toString())
        assertEquals("大工", parsed.optString("name"))
        assertEquals(3, parsed.getJSONArray("weeks").length())
        assertEquals(JSONObject.NULL, parsed.opt("nullish"))
    }

    @Test
    fun tokenerHandlesEncodedJsResult() {
        // Android evaluateJavascript 返回 JSON 编码后的字符串
        val raw = "\"{\\\"ready\\\":true}\""
        val value = JSONTokener(raw).nextValue()
        assertTrue(value is String)
        assertTrue(JSONObject(value).optBoolean("ready"))
        // iOS 返回原始字符串
        val direct = JSONTokener("""{"ready":true}""").nextValue()
        assertTrue(direct is JSONObject)
    }
}