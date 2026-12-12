package com.zhchmmx.idut.http

import com.zhchmmx.idut.util.resolveUrl
import com.zhchmmx.idut.util.urlHost
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent

/** Android=OkHttp，iOS=Darwin。 */
expect fun httpEngine(): HttpClientEngineFactory<HttpClientEngineConfig>

/**
 * 原工程用 HttpURLConnection + instanceFollowRedirects=false 手动跟跳转，
 * 并在每一跳收集 Set-Cookie（CAS 换票的关键）。这里用 Ktor 复刻同样的行为。
 */
object Http {

    val client: HttpClient by lazy {
        HttpClient(httpEngine()) {
            followRedirects = false
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                requestTimeoutMillis = 35_000
                socketTimeoutMillis = 30_000
            }
        }
    }

    data class Result(
        val code: Int,
        val body: String,
        val finalUrl: String,
        val error: String? = null,
        val headers: Map<String, String> = emptyMap()
    )

    /**
     * @param onSetCookies 每一跳（含重定向）的 Set-Cookie 回调：host -> 原始 cookie 串列表
     * @param dynamicHeaders 非空时每一跳重新计算请求头（CAS 多跳需要带上沿途新收的 Cookie）
     */
    suspend fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        manualRedirects: Boolean = false,
        maxRedirects: Int = 8,
        onSetCookies: (host: String, cookies: List<String>) -> Unit = { _, _ -> },
        dynamicHeaders: ((url: String, method: String, body: String?) -> Map<String, String>)? = null
    ): Result {
        var currentUrl = url
        var currentMethod = method.uppercase()
        var currentBody = body

        repeat(if (manualRedirects) maxRedirects else 1) {
            val hopHeaders = dynamicHeaders?.invoke(currentUrl, currentMethod, currentBody) ?: headers
            val response: HttpResponse = try {
                client.request(currentUrl) {
                    this.method = HttpMethod.parse(currentMethod)
                    var contentType = "text/plain; charset=UTF-8"
                    hopHeaders.forEach { (key, value) ->
                        if (key.equals("Content-Type", ignoreCase = true)) {
                            contentType = value
                        } else {
                            header(key, value)
                        }
                    }
                    val payload = currentBody
                    if (payload != null) {
                        setBody(TextContent(payload, ContentType.parse(contentType)))
                    }
                }
            } catch (e: CancellationException) {
                // 协程取消不是网络故障，必须原样抛出去；
                // 吞掉会把「Standalone coroutine was cancelled」当成请求失败报给用户。
                throw e
            } catch (e: Exception) {
                return Result(-1, "", currentUrl, e.message ?: e::class.simpleName.orEmpty())
            }

            val code = response.status.value
            val setCookies = response.headers.entries()
                .firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }
                ?.value
                .orEmpty()
            if (setCookies.isNotEmpty()) {
                onSetCookies(urlHost(currentUrl), setCookies)
            }

            if (manualRedirects && code in 300..399) {
                val location = response.headers["Location"]
                if (location.isNullOrBlank()) {
                    return Result(code, "", currentUrl)
                }
                currentUrl = resolveUrl(currentUrl, location)
                currentMethod = "GET"
                currentBody = null
                return@repeat
            }

            val text = try {
                response.bodyAsText()
            } catch (e: Exception) {
                ""
            }
            val headerMap = response.headers.entries()
                .associate { it.key.lowercase() to it.value.firstOrNull().orEmpty() }
            return Result(code, text, currentUrl, headers = headerMap)
        }

        return Result(508, "", currentUrl, "too many redirects")
    }

    data class BytesResult(val code: Int, val data: ByteArray, val error: String? = null)

    /** 二进制下载（图标/横幅图片）。 */
    suspend fun bytes(url: String, headers: Map<String, String> = emptyMap()): BytesResult {
        return try {
            val response: HttpResponse = client.request(url) {
                method = HttpMethod.Get
                headers.forEach { (k, v) -> header(k, v) }
            }
            BytesResult(response.status.value, response.readBytes())
        } catch (t: Throwable) {
            BytesResult(0, ByteArray(0), t.message)
        }
    }
}
