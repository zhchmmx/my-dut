package com.zhchmmx.idutmaterial.web

import com.zhchmmx.idut.data.AcademicReader
import com.zhchmmx.idutmaterial.data.ExamData
import com.zhchmmx.idutmaterial.data.GradeData
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.json.JSONTokener
import com.zhchmmx.idut.platform.HiddenWebEngine
import com.zhchmmx.idut.platform.createHiddenWebEngine
import com.zhchmmx.idutmaterial.compat.WebHost
import com.zhchmmx.idutmaterial.compat.webHostOrNull
import com.zhchmmx.idutmaterial.compat.PlatformContext as Context
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.NetworkRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AcademicKind {
    GRADE,
    EXAM
}

sealed interface AcademicLoadResult {
    data class Grade(val data: GradeData) : AcademicLoadResult
    data class Exam(val data: ExamData) : AcademicLoadResult
    data class NeedLogin(val message: String) : AcademicLoadResult
    data class Error(val message: String) : AcademicLoadResult
}

/** 与原版 WebActivity 一致的微哨 UA 后缀。 */
object WebUa {
    const val WEISHAO_UA_SUFFIX = " weishao(3.3.12.75026)"
    const val DEFAULT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
}

private val readerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * 成绩/考试隐藏 WebView 读取器：接口与原版一致，
 * 内部走跨平台 HiddenWebEngine（Android WebView / iOS WKWebView）。
 */
class AcademicWebReader(
    private val activity: WebHost?,
    private val kind: AcademicKind,
    private val onResult: (AcademicLoadResult) -> Unit
) {
    private var job: Job? = null
    private var finished = false

    fun start() {
        if (finished) return
        job = readerScope.launch {
            val result = runCatching { AcademicReader.read(kind) }
                .getOrElse { AcademicLoadResult.Error(it.message ?: "读取失败") }
            if (!finished) onResult(result)
        }
    }

    fun cancel() {
        finished = true
        job?.cancel()
        job = null
    }
}

/** 玉兰卡余额网页兜底（原版 CardBalanceWebReader 的跨平台版，JS 原样保留）。 */
class CardBalanceWebReader(
    private val activity: WebHost?,
    private val onBalance: (String) -> Unit,
    private val onFailure: () -> Unit
) {
    private var engine: HiddenWebEngine? = null
    private var job: Job? = null
    private var finished = false

    fun start() {
        if (finished) return
        job = readerScope.launch {
            val eng = runCatching { createHiddenWebEngine(activity, WebUa.DEFAULT + WebUa.WEISHAO_UA_SUFFIX) }
                .getOrNull()
            if (eng == null || finished) {
                if (!finished) { finished = true; onFailure() }
                return@launch
            }
            engine = eng
            runCatching {
                AuthManager.injectSession(com.zhchmmx.idutmaterial.compat.platformContext())
                eng.load(ModuleCatalog.ECARD_HOME)
                delay(800)
                var attempts = 0
                while (!finished && attempts < MAX_ATTEMPTS) {
                    attempts += 1
                    val raw = eng.evalJs(SCRIPT)
                    val value = raw?.trim()?.trim('"')?.trim().orEmpty()
                    if (value.matches(Regex("""-?\d+(\.\d{1,2})?"""))) {
                        finish(value)
                        return@launch
                    }
                    delay(INTERVAL_MS)
                }
                if (!finished) fail()
            }.onFailure { if (!finished) fail() }
        }
    }

    private fun finish(value: String) {
        if (finished) return
        finished = true
        onBalance(value)
        destroy()
    }

    private fun fail() {
        if (finished) return
        finished = true
        onFailure()
        destroy()
    }

    fun cancel() {
        finished = true
        job?.cancel()
        destroy()
    }

    private fun destroy() {
        val eng = engine ?: return
        engine = null
        readerScope.launch { runCatching { eng.destroy() } }
    }

    companion object {
        private const val MAX_ATTEMPTS = 24
        private const val INTERVAL_MS = 700L

        private val SCRIPT = """
            (function() {
              try {
                var text = document.body ? document.body.innerText : '';
                for (var i = 0; i < window.frames.length; i++) {
                  try { text += '\n' + window.frames[i].document.body.innerText; } catch (e) {}
                }
                var m = text.match(/余额\s*(?:（元）)?\s*[：:]?\s*(?:[¥￥]\s*)?([0-9,]+(?:\.[0-9]{1,2})?)/);
                return m ? m[1].replace(/,/g, '') : '';
              } catch (e) {
                return '';
              }
            })();
        """.trimIndent()
    }
}

/** 校园网流量网页兜底（原版 NetworkWebReader 的跨平台版，JS 原样保留）。 */
class NetworkWebReader(
    private val activity: WebHost?,
    private val onResult: (NetworkRepository.Status) -> Unit,
    private val onFailure: (String) -> Unit
) {
    private var engine: HiddenWebEngine? = null
    private var job: Job? = null
    private var finished = false

    fun start() {
        if (finished) return
        val ctx = runCatching { com.zhchmmx.idutmaterial.compat.platformContext() }.getOrNull()
        job = readerScope.launch {
            if (ctx != null) Diagnostics.log(ctx, "网页兜底：开始加载")
            val eng = runCatching { createHiddenWebEngine(activity, WebUa.DEFAULT + WebUa.WEISHAO_UA_SUFFIX) }
                .getOrNull()
            if (eng == null || finished) {
                if (ctx != null) Diagnostics.log(ctx, "网页兜底：创建 WebView 失败")
                if (!finished) { finished = true; onFailure("网页加载失败") }
                return@launch
            }
            engine = eng
            try {
                AuthManager.injectSession(com.zhchmmx.idutmaterial.compat.platformContext())
                eng.load(ModuleCatalog.NETWORK_SELF)
                delay(1000)
                if (ctx != null) Diagnostics.log(ctx, "网页兜底：页面已加载，开始读取")
                var attempts = 0
                while (!finished && attempts < MAX_ATTEMPTS) {
                    attempts += 1
                    val raw = eng.evalJs(SCRIPT)
                    val payload = parse(raw)
                    val status = payload?.let { buildStatus(it) }
                    if (status != null) {
                        if (ctx != null) Diagnostics.log(ctx, "网页兜底：读取成功（第${attempts}次）")
                        finish(status)
                        return@launch
                    }
                    delay(INTERVAL_MS)
                }
                if (!finished) {
                    if (ctx != null) Diagnostics.log(ctx, "网页兜底：读取超时（${attempts}次）")
                    fail("网页数据读取超时")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (ctx != null) Diagnostics.log(ctx, "网页兜底：加载异常(${e.message?.take(48) ?: e::class.simpleName})")
                if (!finished) fail("网页加载失败")
            }
        }
    }

    private fun parse(raw: String?): JSONObject? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is String -> JSONObject(value)
                is JSONObject -> value
                else -> null
            }
        }.getOrNull()
    }

    private fun buildStatus(payload: JSONObject): NetworkRepository.Status? {
        val used = number(payload.optString("used"))
            ?.let { bytes(it, payload.optString("usedUnit")) }
        val remaining = number(payload.optString("remaining"))
            ?.let { bytes(it, payload.optString("remainingUnit")) }
        val usedBytes = used ?: remaining?.let {
            (NetworkRepository.TOTAL_BYTES - it).coerceAtLeast(0)
        } ?: return null
        if (usedBytes < 0L || usedBytes > NetworkRepository.TOTAL_BYTES * 10) return null
        val feeYuan = number(payload.optString("fee"))
        if (feeYuan != null && (feeYuan < 0.0 || feeYuan > 100_000.0)) return null
        return NetworkRepository.Status(
            usedBytes = usedBytes,
            feeUnits = feeYuan?.let { (it * 10000).roundToInt() },
            ip = null,
            onlineSeconds = null,
            updatedAt = com.zhchmmx.idut.util.nowMillis(),
            source = "web"
        )
    }

    private fun number(value: String): Double? =
        value.replace(",", "").trim().toDoubleOrNull()

    private fun bytes(value: Double, unit: String): Long {
        val factor = when (unit.uppercase()) {
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "GB", "G" -> 1024.0 * 1024.0 * 1024.0
            "MB", "M" -> 1024.0 * 1024.0
            "KB", "K" -> 1024.0
            else -> 1.0
        }
        return (value * factor).toLong()
    }

    private fun finish(status: NetworkRepository.Status) {
        if (finished) return
        finished = true
        onResult(status)
        destroy()
    }

    private fun fail(message: String) {
        if (finished) return
        finished = true
        onFailure(message)
        destroy()
    }

    fun cancel() {
        finished = true
        job?.cancel()
        destroy()
    }

    private fun destroy() {
        val eng = engine ?: return
        engine = null
        readerScope.launch { runCatching { eng.destroy() } }
    }

    companion object {
        private const val MAX_ATTEMPTS = 65
        private const val INTERVAL_MS = 900L

        private val SCRIPT = """
            (function() {
              try {
                var text = document.body ? document.body.innerText : '';
                for (var i = 0; i < window.frames.length; i++) {
                  try { text += '\n' + window.frames[i].document.body.innerText; } catch (e) {}
                }
                text = text.replace(/\u00a0/g, ' ');
                function grab(re) {
                  var m = text.match(re);
                  return m ? m[1] : '';
                }
                var number = '[0-9]+(?:,[0-9]{3})*(?:\\.[0-9]+)?';
                // 按标签从具体到宽泛依次试。正则的 | 是按文本位置取最左匹配，
                // 页面上如果先出现“上月已用流量”，旧的写法会直接把上月那条当成已用流量。
                function grab(labels, withUnit) {
                  for (var i = 0; i < labels.length; i++) {
                    var tail = withUnit
                      ? '[^0-9]*(' + number + ')\\s*(TB|GB|G|MB|M|KB|K)'
                      : '[^0-9]*[¥￥]?\\s*(' + number + ')';
                    var m = text.match(new RegExp(labels[i] + tail, 'i'));
                    if (m) return m;
                  }
                  return null;
                }
                var genericUsed = '(?<!上月)(?<!上周)(?<!昨日)(?:已用流量|已使用流量|使用流量|已用)';
                var usedMatch = grab(['本月已用流量', '本月已用', '本月流量', '套餐内已用', genericUsed], true);
                var remainingMatch = grab(['本月剩余流量', '本月剩余', '套餐剩余', '(?<!上月)(?<!上周)剩余流量', '(?<!上月)(?<!上周)可用流量', '(?<!上月)(?<!上周)剩余'], true);
                var feeMatch = grab(['网费余额', '剩余网费', '账户余额', '余额'], false);
                function val(m, idx) { return m ? m[idx] : ''; }
                var used = val(usedMatch, 1).replace(/,/g, '');
                var usedUnit = val(usedMatch, 2);
                var remaining = val(remainingMatch, 1).replace(/,/g, '');
                var remainingUnit = val(remainingMatch, 2);
                var fee = val(feeMatch, 1).replace(/,/g, '');
                return JSON.stringify({
                  used: used.replace(/,/g, ''),
                  usedUnit: usedUnit,
                  remaining: remaining.replace(/,/g, ''),
                  remainingUnit: remainingUnit,
                  fee: fee.replace(/,/g, '')
                });
              } catch (e) {
                return '';
              }
            })();
        """.trimIndent()
    }
}