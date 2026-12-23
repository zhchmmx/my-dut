package com.zhchmmx.idutmaterial.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.UIKitView
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idutmaterial.compat.platformContext
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.data.WebDiagnostics
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSTimer
import platform.UIKit.UIApplication
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.WebKit.WKWindowFeatures
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val WEISHAO_SUFFIX = " weishao(3.3.12.75026)"
private const val WHISTLE_CONTAINER_VERSION = "3.3.12"
private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
private const val MOBILE_UA =
    "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 " +
        "(KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"

/**
 * iOS 的 WKWebView 控制器。
 *
 * Android 的 WebView 交互都写在 WebActivity / SportsWebActivity 里；iOS 侧把
 * 这些能力收在一个控制器里，页面只负责菜单和状态，不再每个入口写一遍。
 */
class IosWebController {
    internal var webView: WKWebView? = null
        private set
    /** WKWebView 的 delegate 是 weak，必须自己强引用，否则回调对象会被释放。 */
    private var navigationDelegate: WKWebNavigationDelegate? = null
    private var uiDelegate: WKWebUIDelegate? = null
    private var geoHandler: WKGeoHandler? = null
    private var externalHandler: WKExternalHandler? = null
    private var fetchHandler: WKFetchHandler? = null
    private var whistleHandler: WKWhistleHandler? = null
    private var pendingScanCommandId: String? = null
    private var diagStorage = "页面加载中，存储信息将在加载完成后采集"
    private var diagReleased = false
    private val diagOwner = "iosweb:${this.hashCode()}"

    var desktop by mutableStateOf(false)
        private set
    var weishao by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
        private set
    var currentUrl by mutableStateOf<String?>(null)
        private set
    var errorText by mutableStateOf<String?>(null)
        private set

    var onPageFinished: ((String) -> Unit)? = null
    var onPageError: ((String) -> Unit)? = null
    /** 手机没装支付宝/微信等 App 时给页面层一个提示入口。 */
    var onExternalOpenFailed: ((String) -> Unit)? = null
    /** 卡系统首页里没找到带参数的充值/流水入口，不再拿裸地址撞 404。 */
    var onCardTargetMissing: (() -> Unit)? = null

    private var thenUrl: String? = null
    private var thenMatch: String? = null
    private var sportsMode = false
    private var thenAttempts = 0
    private var thenNavigated = false
    private var onCardHost = false
    private var pageTimer: NSTimer? = null
    private var pendingUrl: String? = null

    /** 网页内 fetch 的回包通道：idutFetch 消息 → 这里 → 等待中的调用方。 */
    internal var fetchCallback: ((String?) -> Unit)? = null

    fun configure(
        desktop: Boolean,
        weishao: Boolean,
        thenUrl: String?,
        thenMatch: String?,
        sportsMode: Boolean = false
    ) {
        this.desktop = desktop
        this.weishao = weishao
        this.thenUrl = thenUrl
        this.thenMatch = thenMatch
        this.sportsMode = sportsMode
    }

    internal fun makeConfiguration(): WKWebViewConfiguration {
        val config = WKWebViewConfiguration()
        config.websiteDataStore = WKWebsiteDataStore.defaultDataStore()
        config.defaultWebpagePreferences.allowsContentJavaScript = true
        config.allowsInlineMediaPlayback = true
        config.userContentController.addUserScript(
            WKUserScript(
                source = WHISTLE_BRIDGE_SCRIPT,
                injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                forMainFrameOnly = false
            )
        )
        config.userContentController.addUserScript(
            WKUserScript(
                source = GEO_SCRIPT,
                injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                forMainFrameOnly = false
            )
        )
        config.userContentController.addUserScript(
            WKUserScript(
                source = EXTERNAL_LINK_SCRIPT,
                injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                forMainFrameOnly = false
            )
        )
        if (sportsMode) {
            config.userContentController.addUserScript(
                WKUserScript(
                    source = SPORTS_REWRITE_SCRIPT,
                    injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                    forMainFrameOnly = false
                )
            )
        }
        val handler = WKGeoHandler(this)
        geoHandler = handler
        config.userContentController.addScriptMessageHandler(handler, name = "idutGeo")
        val external = WKExternalHandler(this)
        externalHandler = external
        config.userContentController.addScriptMessageHandler(external, name = "idutOpen")
        val fetch = WKFetchHandler(this)
        fetchHandler = fetch
        config.userContentController.addScriptMessageHandler(fetch, name = "idutFetch")
        val whistle = WKWhistleHandler(this)
        whistleHandler = whistle
        config.userContentController.addScriptMessageHandler(whistle, name = "idutWhistle")
        return config
    }

    internal fun attach(view: WKWebView) {
        webView = view
        WebDiagnostics.setRefresher(diagOwner) { onReady ->
            refreshWebDiagnostics(currentUrl, onReady)
        }
        val nav = WKWebNavigationDelegate(this)
        navigationDelegate = nav
        view.navigationDelegate = nav
        val ui = WKWebUIDelegate(this)
        uiDelegate = ui
        view.UIDelegate = ui
        view.allowsBackForwardNavigationGestures = true
        applyUserAgent()
        pendingUrl?.let { url ->
            pendingUrl = null
            load(url)
        }
    }

    private fun applyUserAgent() {
        val view = webView ?: return
        view.customUserAgent = when {
            desktop && weishao -> DESKTOP_UA + WEISHAO_SUFFIX
            desktop -> DESKTOP_UA
            weishao -> MOBILE_UA + WEISHAO_SUFFIX
            else -> null
        }
    }

    fun setDesktop(value: Boolean) {
        desktop = value
        applyUserAgent()
        webView?.reload()
    }

    fun load(url: String) {
        errorText = null
        loading = true
        progress = 0f
        currentUrl = url
        thenAttempts = 0
        thenNavigated = false
        onCardHost = false
        val nsUrl = NSURL.URLWithString(url)
        if (nsUrl == null) {
            finishWithError("网页地址无效")
            return
        }
        val view = webView
        if (view == null) {
            pendingUrl = url
        } else {
            view.loadRequest(NSURLRequest.requestWithURL(nsUrl))
        }
    }

    fun reload() {
        errorText = null
        loading = true
        progress = 0f
        webView?.reload()
    }

    fun goBack(): Boolean {
        val view = webView ?: return false
        if (view.canGoBack) {
            view.goBack()
            return true
        }
        return false
    }

    fun goForward(): Boolean {
        val view = webView ?: return false
        if (view.canGoForward) {
            view.goForward()
            return true
        }
        return false
    }

    fun evaluate(script: String, completion: ((String?) -> Unit)? = null) {
        webView?.evaluateJavaScript(script) { result, _ ->
            completion?.invoke(result as? String)
        }
    }

    /**
     * 让页面自己发一次 POST。WKWebView 没有 shouldInterceptRequest，原生请求和页面请求
     * 走的不是同一条连接：网关对原生连接回 abnormal=TIMEOUT 时，页面自己的 XHR 却是 200。
     * 这条路和平台前端完全同源、同 Cookie、同 TLS 栈，是最接近「页面能过我就能过」的办法。
     *
     * @param headersJson 已经序列化好的 JSON 对象字面量，不含 Cookie / Host / User-Agent
     *   （浏览器会忽略或自己填）。回包经 idutFetch 消息回来，格式 {code, abnormal, body}。
     */
    fun fetchInPage(
        url: String,
        headersJson: String,
        body: String,
        completion: ((String?) -> Unit)
    ) {
        val view = webView ?: run { completion(null); return }
        fetchCallback?.invoke(null)
        fetchCallback = completion
        val js = """
            (function () {
              try {
                fetch(${jsQuote(url)}, {
                  method: 'POST',
                  headers: $headersJson,
                  body: ${jsQuote(body)},
                  credentials: 'include'
                }).then(function (r) {
                  var ab = '';
                  try { ab = r.headers.get('abnormal') || ''; } catch (e1) {}
                  return r.text().then(function (t) {
                    window.webkit.messageHandlers.idutFetch.postMessage(
                      JSON.stringify({ code: r.status, abnormal: ab, body: t })
                    );
                  });
                }).catch(function (e2) {
                  window.webkit.messageHandlers.idutFetch.postMessage(
                    JSON.stringify({ code: -1, abnormal: '', body: String(e2) })
                  );
                });
              } catch (e3) {
                try {
                  window.webkit.messageHandlers.idutFetch.postMessage(
                    JSON.stringify({ code: -1, abnormal: '', body: String(e3) })
                  );
                } catch (e4) {}
              }
              return 'ok';
            })();
        """.trimIndent()
        view.evaluateJavaScript(js) { _, error ->
            if (error != null) {
                fetchCallback = null
                completion(null)
            }
        }
    }

    /** 跳到中间页时清掉上一轮抓到的 token/前缀，免得拿上一页的地址去探活。 */
    internal fun clearLiveAuth() {
        webView?.evaluateJavaScript(
            "try { window.__idutSportsAuth = { userAgent: navigator.userAgent || '' }; } catch (e) {}",
            completionHandler = null
        )
    }

    internal fun pageStarted(url: String?) {
        loading = true
        progress = 0.05f
        currentUrl = url
        errorText = null
        diagStorage = "页面加载中，存储信息将在加载完成后采集"
        publishWebDiagnostics()
    }

    internal fun pageFinished(url: String?) {
        loading = false
        progress = 1f
        currentUrl = url
        errorText = null
        val value = url.orEmpty()
        if (value.isBlank() || value == "about:blank") return

        markWhistleReady()
        onPageFinished?.invoke(value)
        refreshWebDiagnostics(value)

        val host = runCatching { NSURL.URLWithString(value)?.host }.getOrNull()
        if (thenUrl != null && !thenNavigated && host == "card.m.dlut.edu.cn" &&
            !value.contains("errorPage")
        ) {
            onCardHost = true
            pollCardTarget()
        }
    }

    internal fun pageFailed(message: String) {
        loading = false
        diagStorage = "页面加载失败，未能读取存储：$message"
        publishWebDiagnostics()
        finishWithError(message)
    }

    private fun finishWithError(message: String) {
        errorText = message
        onPageError?.invoke(message)
    }

    private fun pollCardTarget() {
        if (thenUrl == null || thenNavigated) return
        val host = runCatching { NSURL.URLWithString(currentUrl.orEmpty())?.host }.getOrNull()
        if (host != null && host != "card.m.dlut.edu.cn") {
            thenNavigated = true
            return
        }
        if (thenAttempts >= 8) {
            thenNavigated = true
            // 没找到带 id/openid 的真实入口时，裸地址只会跳到 errorPage 404。
            // 留在卡系统首页，让用户自己点页面里的入口，比直接报 404 好。
            onCardTargetMissing?.invoke()
            return
        }
        thenAttempts += 1
        val match = (thenMatch ?: "").replace("\"", "")
        val script = """
            (function(){
              function hit(root) {
                try {
                  if (!root || !root.querySelectorAll) return "";
                  var nodes = root.querySelectorAll('a[href], [data-url], [data-href], [onclick]');
                  for (var i = 0; i < nodes.length; i++) {
                    var n = nodes[i];
                    var raw = n.href || n.getAttribute('data-url') || n.getAttribute('data-href') || n.getAttribute('onclick') || '';
                    if (raw.indexOf('$match') >= 0) {
                      var m = raw.match(/[^"'\s<>]*$match[^"'\s<>]*/);
                      if (m && m[0]) return new URL(m[0], location.href).href;
                    }
                  }
                  var html = (root.documentElement || root).innerHTML || '';
                  html = html.replace(/&amp;/g, '&');
                  var found = html.match(/[^"'\s<>]*$match[^"'\s<>]*/);
                  if (found && found[0]) return new URL(found[0], location.href).href;
                } catch (e) {}
                return "";
              }
              var direct = hit(document);
              if (direct) return direct;
              var frames = document.querySelectorAll('iframe');
              for (var j = 0; j < frames.length; j++) {
                try {
                  var nested = hit(frames[j].contentDocument);
                  if (nested) return nested;
                } catch (e2) {}
              }
              return "";
            })();
        """.trimIndent()
        evaluate(script) { raw ->
            if (thenNavigated) return@evaluate
            val value = raw?.trim()?.trim('"').orEmpty()
            if (value.startsWith("http")) {
                thenNavigated = true
                load(value)
            } else {
                pageTimer?.invalidate()
                pageTimer = NSTimer.scheduledTimerWithTimeInterval(0.7, false) {
                    pollCardTarget()
                }
            }
        }
    }

    fun openInBrowser() {
        val url = currentUrl ?: return
        val nsUrl = NSURL.URLWithString(url) ?: return
        UIApplication.sharedApplication.openURL(
            nsUrl,
            options = emptyMap<Any?, Any?>(),
            completionHandler = null
        )
    }

    /**
     * alipays:// / weixin:// / mqq:// 这类自定义 scheme 不能交给 WKWebView，
     * 否则它会当成未知协议直接吞掉。交给系统打开，失败时告诉页面没装 App。
     */
    internal fun openExternal(url: NSURL) {
        UIApplication.sharedApplication.openURL(
            url,
            options = emptyMap<Any?, Any?>(),
            completionHandler = { ok ->
                if (!ok) onExternalOpenFailed?.invoke(url.scheme ?: "链接")
            }
        )
    }

    /** 把当前页面交给 WebVPN。和 Android 的菜单项一致。 */
    fun openWithWebVpn() {
        val url = currentUrl ?: return
        load(SportsPlatform.wrap(url))
    }

    private fun refreshWebDiagnostics(url: String? = currentUrl, onReady: (() -> Unit)? = null) {
        if (diagReleased || !Diagnostics.enabled(platformContext())) {
            onReady?.invoke()
            return
        }
        diagStorage = "正在读取 localStorage / sessionStorage / document.cookie…"
        publishWebDiagnostics(url)
        val view = webView
        if (view == null) {
            onReady?.invoke()
            return
        }
        view.evaluateJavaScript(WebDiagnostics.PAGE_STORAGE_SCRIPT) { result, _ ->
            if (!diagReleased) {
                val text = result as? String
                diagStorage = text?.takeIf { it.isNotBlank() }
                    ?: "读取失败（页面可能禁止脚本访问）"
                publishWebDiagnostics(url)
            }
            onReady?.invoke()
        }
    }

    private fun publishWebDiagnostics(url: String? = currentUrl) {
        if (diagReleased || !Diagnostics.enabled(platformContext())) return
        val view = webView
        val block = WebDiagnostics.buildBlock(
            url = url,
            title = view?.title,
            referrer = null,
            userAgent = view?.customUserAgent ?: "WKWebView 默认",
            cookieHeader = null,
            settings = "JS=开，DOM存储=开，Cookie=由 WebKit 管理",
            storage = diagStorage
        )
        WebDiagnostics.publish(diagOwner, block)
    }

    internal fun release() {
        diagReleased = true
        WebDiagnostics.clear(diagOwner)
        pageTimer?.invalidate()
        pageTimer = null
        webView?.stopLoading()
        webView?.navigationDelegate = null
        webView?.UIDelegate = null
        navigationDelegate = null
        uiDelegate = null
        geoHandler = null
        externalHandler = null
        fetchHandler = null
        whistleHandler = null
        fetchCallback = null
        pendingScanCommandId = null
    }

    internal fun handleWhistleCommand(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val commandId = json.optString("commandId")
        val apiName = json.optString("apiName")
        val paras = json.optString("paras")
        if (commandId.isBlank() || apiName.isBlank()) return
        when (apiName) {
            "scanQRCode" -> launchScan(commandId)

            "getVersion" -> dispatchWhistleSuccess(
                commandId,
                JSONObject()
                    .put("whistle_version", WHISTLE_CONTAINER_VERSION)
                    .put("version", WHISTLE_CONTAINER_VERSION)
            )

            "checkJsApi" -> {
                val params = runCatching { JSONObject(paras) }.getOrNull()
                val names = mutableListOf<String>()
                val list = params?.optJSONArray("jsApiList")
                if (list != null) {
                    for (i in 0 until list.length()) {
                        names.add(list.optString(i))
                    }
                } else {
                    params?.optString("jsApiList").orEmpty()
                        .split(',')
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .forEach { names.add(it) }
                }
                val supported = setOf("scanQRCode", "checkJsApi", "getVersion", "notifyUser")
                val result = JSONObject()
                names.forEach { name -> result.put(name, name in supported) }
                dispatchWhistleSuccess(commandId, JSONObject().put("checkResult", result))
            }

            "notifyUser" -> {
                val params = runCatching { JSONObject(paras) }.getOrNull()
                val message = params?.optString("toast").orEmpty()
                if (message.isNotBlank()) toast(platformContext(), message)
                dispatchWhistleSuccess(commandId, JSONObject())
            }

            else -> dispatchWhistleFail(commandId, "当前版本暂不支持这个网页能力")
        }
    }

    private fun launchScan(commandId: String) {
        pendingScanCommandId?.let { old ->
            dispatchWhistleFail(old, "已有扫码任务")
        }
        pendingScanCommandId = commandId
        IosScanner.scan { value, format ->
            val id = pendingScanCommandId ?: return@scan
            pendingScanCommandId = null
            if (id.isBlank()) return@scan
            if (value.isNullOrBlank()) {
                dispatchWhistleCallback(
                    id,
                    "__onCommandCancelCallback",
                    JSONObject().put("errMsg", "scanQRCode:cancel").toString()
                )
            } else {
                val payload = scanResultPayload(value)
                dispatchWhistleCallback(id, "__onCommandSuccessCallback", payload)
                webView?.evaluateJavaScript(
                    "if(window.Whistle&&Whistle.__onScanCallback){" +
                        "Whistle.__onScanCallback(${jsQuote(payload)});}",
                    completionHandler = null
                )
            }
        }
    }

    private fun dispatchWhistleSuccess(commandId: String, payload: JSONObject) {
        dispatchWhistleCallback(commandId, "__onCommandSuccessCallback", payload.toString())
    }

    private fun dispatchWhistleFail(commandId: String, message: String) {
        dispatchWhistleCallback(
            commandId,
            "__onCommandFailCallback",
            JSONObject().put("message", message).toString()
        )
    }

    private fun dispatchWhistleCallback(commandId: String, method: String, payload: String) {
        val script = "if(window.Whistle&&Whistle.$method){" +
            "Whistle.$method(${jsQuote(commandId)},${jsQuote(payload)});" +
            "}"
        webView?.evaluateJavaScript(script, completionHandler = null)
    }

    private fun markWhistleReady() {
        webView?.evaluateJavaScript(
            "if(window.Whistle&&Whistle.__onReady){Whistle.__onReady();}",
            completionHandler = null
        )
    }

    companion object {
        private val WHISTLE_BRIDGE_SCRIPT = """
            (function () {
              if (location.hostname !== 'card.m.dlut.edu.cn') { return; }
              if (window.__idutWhistleHooked) { return; }
              window.__idutWhistleHooked = true;
              var proxy = {
                issueCommand: function (commandId, apiName, paras) {
                  try {
                    var p = paras;
                    if (typeof p !== 'string') {
                      p = JSON.stringify(p == null ? {} : p);
                    }
                    window.webkit.messageHandlers.idutWhistle.postMessage(JSON.stringify({
                      commandId: String(commandId),
                      apiName: String(apiName),
                      paras: p
                    }));
                  } catch (e) {}
                },
                configApp: function (config) { return true; },
                debugOut: function (message) {}
              };
              window.__nativeWhistleProxy = proxy;
              window.JSNativeProxy = proxy;
            })();
        """.trimIndent()

        private val GEO_SCRIPT = """
            (function () {
              if (window.__idutGeoHooked) { return; }
              window.__idutGeoHooked = true;
              var seq = 0;
              var callbacks = {};
              window.__idutGeoCallbacks = callbacks;
              window.__idutGeoResolve = function (id, lat, lng, acc, err) {
                var cb = callbacks[id];
                delete callbacks[id];
                if (!cb) { return; }
                if (lat === null || lat === undefined) { cb(null, err); return; }
                cb({ lat: lat, lng: lng, acc: acc || 30 }, null);
              };
              function ask(success, failure, options) {
                var id = 'geo' + (++seq);
                var timeout = (options && options.timeout) || 9000;
                var done = false;
                var timer = setTimeout(function () {
                  if (done) { return; }
                  done = true;
                  delete callbacks[id];
                  if (failure) { failure({ code: 3, message: 'timeout' }); }
                }, timeout + 1000);
                callbacks[id] = function (pos, err) {
                  if (done) { return; }
                  done = true;
                  clearTimeout(timer);
                  if (!pos) {
                    if (failure) { failure({ code: 2, message: err || 'unavailable' }); }
                    return;
                  }
                  if (success) {
                    success({
                      coords: {
                        latitude: pos.lat,
                        longitude: pos.lng,
                        accuracy: pos.acc,
                        altitude: null,
                        altitudeAccuracy: null,
                        heading: null,
                        speed: null
                      },
                      timestamp: new Date().getTime()
                    });
                  }
                };
                try {
                  window.webkit.messageHandlers.idutGeo.postMessage(id);
                } catch (e) {
                  if (failure) { failure({ code: 2, message: 'bridge' }); }
                }
              }
              var fake = {
                getCurrentPosition: function (success, failure, options) { ask(success, failure, options); },
                watchPosition: function (success, failure, options) { ask(success, failure, options); return ++seq; },
                clearWatch: function () {}
              };
              try {
                Object.defineProperty(Navigator.prototype, 'geolocation', {
                  configurable: true,
                  get: function () { return fake; }
                });
              } catch (e) {
                try { navigator.geolocation.getCurrentPosition = fake.getCurrentPosition; } catch (ignore) {}
              }
              // 校园地图会先查 navigator.permissions；默认返回 prompt 时它可能直接不请求定位。
              try {
                var originalQuery = navigator.permissions.query.bind(navigator.permissions);
                navigator.permissions.query = function (desc) {
                  if (desc && desc.name === 'geolocation') {
                    return Promise.resolve({ state: 'granted', onchange: null });
                  }
                  return originalQuery(desc);
                };
              } catch (e2) {}
            })();
        """.trimIndent()

        private val EXTERNAL_LINK_SCRIPT = """
            (function () {
              if (window.__idutExternalHooked) { return; }
              window.__idutExternalHooked = true;
              document.addEventListener('click', function (event) {
                var node = event.target;
                while (node && node.tagName !== 'A') { node = node.parentElement; }
                if (!node) { return; }
                var href = node.href || '';
                if (!/^(alipays|alipay|weixin|wechat|mqq):/i.test(href)) { return; }
                event.preventDefault();
                event.stopPropagation();
                try { window.webkit.messageHandlers.idutOpen.postMessage(href); } catch (e) {}
              }, true);
            })();
        """.trimIndent()

        private val SPORTS_REWRITE_SCRIPT = """
            (function () {
              if (window.__idutSportsRewrite) { return; }
              window.__idutSportsRewrite = true;

              function vpnBase() {
                var m = (location.pathname || '').match(/^\/([^\/]+)\/([^\/]+)\//);
                if (!m) { return null; }
                if (!/^(https?|https?-[0-9]+)$/.test(m[1])) { return null; }
                return location.origin + '/' + m[1] + '/' + m[2];
              }

              function rewrite(value) {
                if (typeof value !== 'string') { return value; }
                var base = vpnBase();
                if (!base) { return value; }
                var m = value.match(/^https?:\/\/202\.118\.65\.138:8081(\/.*)?$/i);
                if (!m) { return value; }
                return base + (m[1] || '/');
              }

              // 记录页面自己发出去的请求地址和鉴权头。WKWebView 没有
              // shouldInterceptRequest，拿不到平台真实在用的 token，
              // 只能读 localStorage —— 那里面常常是上一轮登录留下的旧值。
              window.__idutSportsAuth = window.__idutSportsAuth || {};
              try { window.__idutSportsAuth.userAgent = navigator.userAgent || ''; } catch (eua) {}

              // 和 Android 的 captureNetworkAuth 一致：接口前缀从页面真实请求的 URL 里取，
              // 不按 /mobile 猜。之前 baseOf 一律拼到 /mobilenew/，但 findExeRule 实际
              // 挂在网关根下，拼错后每次探活都是 404 + abnormal=TIMEOUT。
              // 网关自己的接口（/wengine-vpn/cookie、/cas/、/portal 等）不是平台接口。
              // 之前只要带 Authorization 就记录 base，结果把网关根地址当成平台前缀，
              // 探活全打到 https://webvpn.dlut.edu.cn//extExercise/... 去了。
              function isPlatformApi(url) {
                try {
                  var p = new URL(url, location.href).pathname || '';
                  return p.indexOf('/extExercise') >= 0 || p.indexOf('/mobile') >= 0;
                } catch (e) { return false; }
              }

              // 去掉网关包装前缀，只留平台自己的路径，诊断里直接能读。
              function shortPath(url) {
                try {
                  var p = new URL(url, location.href).pathname || '';
                  var m = p.match(/^\/(https?-[0-9]+)\/([0-9a-f]+)(\/.*)?$/i);
                  if (m) { return (m[3] || '/').substring(0, 120); }
                  return p.substring(0, 120);
                } catch (e) { return String(url || '').substring(0, 120); }
              }

              function baseOf(url) {
                if (!isPlatformApi(url)) { return ''; }
                try {
                  var u = new URL(url, location.href);
                  var p = u.pathname || '/';
                  var ex = p.indexOf('/extExercise');
                  if (ex >= 0) { return u.origin + p.substring(0, ex + 1); }
                  var i = p.indexOf('/mobilenew');
                  if (i >= 0) { return u.origin + p.substring(0, i) + '/mobilenew/'; }
                  i = p.indexOf('/mobile');
                  if (i >= 0) { return u.origin + p.substring(0, i) + '/mobile/'; }
                  return u.origin + '/';
                } catch (e0) { return ''; }
              }

              // 安卓用 shouldInterceptRequest 把 mobile-server-config.js 整个换成
              // 网关地址；iOS 拦不到响应，只能在配置对象上覆盖同名字段。
              // 脚本 atDocumentStart 时页面还没加载配置文件，这里先占好变量名，
              // 等页面脚本赋完值再把 BASE_URL 指到网关上（否则页面 XHR 全打到
              // 202.118.65.138:8081，校外直接连不上，落到 /#/newLogin）。
              var __idutVpnBase = vpnBase();
              if (__idutVpnBase) {
                var __idutConfig = {
                  BASE_URL: __idutVpnBase + '/',
                  BASE_URL2: __idutVpnBase + '/serviceGui/',
                  BASE_URL_FTP: __idutVpnBase + '/image',
                  BASE_URL_IMG: __idutVpnBase + '/image',
                  VER_CODE: true,
                  MOCK: false,
                  COLLEGE: 'DLLG'
                };
                try {
                  var existing = window.serverConfig;
                  if (existing && typeof existing === 'object') {
                    Object.keys(__idutConfig).forEach(function (k) { existing[k] = __idutConfig[k]; });
                  } else {
                    window.serverConfig = __idutConfig;
                  }
                } catch (eC) {}
                // 页面自己那份配置文件稍后才执行，把它的赋值覆盖回去。
                try {
                  var stored = window.serverConfig;
                  Object.defineProperty(window, 'serverConfig', {
                    configurable: true,
                    get: function () { return stored; },
                    set: function (value) {
                      stored = value && typeof value === 'object' ? value : {};
                      Object.keys(__idutConfig).forEach(function (k) {
                        try { stored[k] = __idutConfig[k]; } catch (eS) {}
                      });
                    }
                  });
                } catch (eD) {}
              }

              try {
                var originalOpen = XMLHttpRequest.prototype.open;
                XMLHttpRequest.prototype.open = function (method, url) {
                  var args = Array.prototype.slice.call(arguments);
                  args[1] = rewrite(url);
                  try {
                    this.__idutOpenUrl = args[1];
                    var recordedBase = baseOf(args[1]);
                    if (recordedBase) {
                      window.__idutSportsAuth.url = String(args[1] || '').split('#')[0].substring(0, 220);
                      window.__idutSportsAuth.base = recordedBase;
                    }
                    var uid = String(args[1] || '').match(/[?&]user[iI]d=([^&#]+)/);
                    if (uid && uid[1]) {
                      window.__idutSportsAuth.userId = decodeURIComponent(uid[1]);
                    }
                  } catch (ignore0) {}
                  return originalOpen.apply(this, args);
                };
              } catch (e) {}

              try {
                var originalSetHeader = XMLHttpRequest.prototype.setRequestHeader;
                XMLHttpRequest.prototype.setRequestHeader = function (name, value) {
                  try {
                    var n = String(name || '').toLowerCase();
                    if (n === 'userid' || n === 'user_id' || n === 'studentnumber') {
                      window.__idutSportsAuth.userId = String(value || '').trim();
                    }
                    if (n === 'authorization' || n === 'tokenmobile' || n === 'token') {
                      var v = String(value || '').trim();
                      var u = String(this.__idutOpenUrl || '');
                      var onPlatform = u.indexOf('/mobile') >= 0 || u.indexOf('/extExercise') >= 0;
                      if (v.length >= 8 && onPlatform) {
                        var state = window.__idutSportsAuth;
                        // raw 必须原样保留：Authorization 可能带 "Bearer " 前缀，
                        // 平台按原值校验，去掉前缀就会被判成登录超时。
                        if (n === 'authorization' || !state.raw) {
                          state.raw = v;
                          state.header = n;
                        }
                        state.token = v.replace(/^Bearer\s+/i, '');
                        state.at = Date.now();
                      }
                    }
                  } catch (ignore1) {}
                  return originalSetHeader.apply(this, arguments);
                };
              } catch (e1) {}

              try {
                var originalSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.send = function (body) {
                  var xhr = this;
                  try {
                    // 平台的 userId 可能是内部 id，不是学号；直接用页面请求里那个。
                    if (typeof body === 'string' && body.charAt(0) === '{') {
                      try {
                        var payload = JSON.parse(body);
                        var id = payload.userId || payload.userid || payload.studentNumber;
                        if (id) { window.__idutSportsAuth.userId = String(id); }
                        if (String(xhr.__idutOpenUrl || '').indexOf('/extExercise') >= 0) {
                          window.__idutSportsAuth.bodyKeys = Object.keys(payload).join(',');
                          window.__idutSportsAuth.lastApiUrl =
                            String(xhr.__idutOpenUrl || '').split('?')[0].substring(0, 200);
                        }
                      } catch (ignore4) {}
                    }
                  } catch (ignore5) {}
                  try {
                    xhr.addEventListener('load', function () {
                      try {
                        var state = window.__idutSportsAuth;
                        state.status = xhr.status;
                        // 平台自己的接口调用到底打到哪、回来什么状态，
                        // 这是判断「页面自己有没有登录成功」的唯一证据。
                        try {
                          var ou = String(xhr.__idutOpenUrl || '');
                          if (ou.indexOf('/extExercise') >= 0) {
                            var recent = state.recentApi || (state.recentApi = []);
                            recent.push(shortPath(ou) + '@' + xhr.status);
                            if (recent.length > 4) { recent.shift(); }
                          }
                        } catch (eR2) {}
                        state.abnormal = xhr.getResponseHeader('abnormal') || '';
                        state.responseAt = Date.now();
                        if (xhr.responseURL) {
                          var rb = baseOf(xhr.responseURL);
                          if (rb) { state.base = rb; }
                        }
                      } catch (ignore2) {}
                    });
                  } catch (ignore3) {}
                  return originalSend.apply(this, arguments);
                };
              } catch (e2) {}

              try {
                var originalFetch = window.fetch;
                if (originalFetch) {
                  window.fetch = function (input, init) {
                    var state = window.__idutSportsAuth || {};
                    var url = '';
                    try {
                      url = typeof input === 'string' ? input : ((input && input.url) || '');
                      var onPlatform = url.indexOf('/mobile') >= 0 || url.indexOf('/extExercise') >= 0;
                      // 平台新版本走 fetch/axios-fetch 适配器，只在 XHR 上挂补丁就永远抓不到
                      // Authorization：安卓那边由 shouldInterceptRequest 原生拿，不受影响。
                      if (onPlatform) {
                        var headers = (init && init.headers) ||
                          (input && typeof input === 'object' && input.headers);
                        var pairs = [];
                        try {
                          if (headers instanceof Headers) {
                            headers.forEach(function (v, k) { pairs.push([k, v]); });
                          } else if (Array.isArray(headers)) {
                            pairs = headers;
                          } else if (headers) {
                            pairs = Object.keys(headers).map(function (k) { return [k, headers[k]]; });
                          }
                        } catch (eH) {}
                        for (var hi = 0; hi < pairs.length; hi++) {
                          var hn = String(pairs[hi][0] || '').toLowerCase();
                          var hv = String(pairs[hi][1] == null ? '' : pairs[hi][1]).trim();
                          if (hn === 'userid' || hn === 'user_id' || hn === 'studentnumber') {
                            state.userId = hv;
                          }
                          if ((hn === 'authorization' || hn === 'tokenmobile' || hn === 'token') &&
                              hv.length >= 8) {
                            // raw 原样保留：Authorization 可能带 Bearer 前缀，平台按原值校验。
                            if (hn === 'authorization' || !state.raw) {
                              state.raw = hv;
                              state.header = hn;
                            }
                            state.token = hv.replace(/^Bearer\s+/i, '');
                            state.at = Date.now();
                            state.url = url;
                            var fb = baseOf(url);
                            if (fb) { state.base = fb; }
                          }
                        }
                        var bodyText = (init && init.body) ||
                          (input && typeof input === 'object' && input.body);
                        if (typeof bodyText === 'string' && bodyText.charAt(0) === '{') {
                          try {
                            var payload = JSON.parse(bodyText);
                            var id = payload.userId || payload.userid || payload.studentNumber;
                            if (id) { state.userId = String(id); }
                            if (url.indexOf('/extExercise') >= 0) {
                              state.bodyKeys = Object.keys(payload).join(',');
                            }
                          } catch (eP) {}
                        }
                      }
                    } catch (eF) {}
                    try {
                      if (typeof input === 'string') {
                        input = rewrite(input);
                      } else if (input && input.url) {
                        var next = rewrite(input.url);
                        if (next !== input.url) { input = new Request(next, input); }
                      }
                    } catch (ignore) {}
                    var promise = originalFetch.call(this, input, init);
                    try {
                      promise.then(function (res) {
                        try {
                          if (res && window.__idutSportsAuth) {
                            var st = window.__idutSportsAuth;
                            st.status = res.status;
                            st.abnormal = (res.headers && res.headers.get('abnormal')) || '';
                            st.responseAt = Date.now();
                          }
                        } catch (eR) {}
                        return res;
                      });
                    } catch (eT) {}
                    return promise;
                  };
                }
              } catch (e2) {}

              try {
                var originalBeacon = navigator.sendBeacon;
                if (originalBeacon) {
                  navigator.sendBeacon = function (url, data) {
                    return originalBeacon.call(navigator, rewrite(url), data);
                  };
                }
              } catch (e3) {}
            })();
        """.trimIndent()
    }
}

@Suppress("CONFLICTING_OVERLOADS")
private class WKWebNavigationDelegate(
    private val controller: IosWebController
) : NSObject(), WKNavigationDelegateProtocol {

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didStartProvisionalNavigation: WKNavigation?) {
        controller.pageStarted(webView.URL?.absoluteString)
    }

    /**
     * WKWebView 默认不会处理 alipays:// / weixin:// 这类自定义 scheme，
     * 支付按钮点下去没有任何反应。这里统一拦截并交给系统 App。
     */
    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit
    ) {
        val url = decidePolicyForNavigationAction.request.URL
        val scheme = url?.scheme?.lowercase()
        val keepInside = scheme == null ||
            scheme == "http" ||
            scheme == "https" ||
            scheme == "about" ||
            scheme == "file" ||
            scheme == "data" ||
            scheme == "javascript" ||
            scheme == "blob"
        if (keepInside) {
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
            return
        }
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
        if (url != null) controller.openExternal(url)
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        controller.pageFinished(webView.URL?.absoluteString)
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        didFailNavigation: WKNavigation?,
        withError: NSError
    ) {
        val message = withError.localizedDescription
        if (withError.code != -999L) {
            controller.pageFailed(message)
        }
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        didFailProvisionalNavigation: WKNavigation?,
        withError: NSError
    ) {
        val message = withError.localizedDescription
        if (withError.code != -999L) {
            controller.pageFailed(message)
        }
    }
}

@Suppress("CONFLICTING_OVERLOADS")
private class WKWebUIDelegate(
    private val controller: IosWebController
) : NSObject(), WKUIDelegateProtocol {
    // WKWebView 的定位由页面里的 navigator.geolocation 桥接管，不需要在这里弹系统框。

    /** target="_blank" / window.open 的链接直接在当前 WebView 打开，否则支付页会点了没反应。 */
    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        createWebViewWithConfiguration: WKWebViewConfiguration,
        forNavigationAction: WKNavigationAction,
        windowFeatures: WKWindowFeatures
    ): WKWebView? {
        if (forNavigationAction.targetFrame == null) {
            webView.loadRequest(forNavigationAction.request)
        }
        return null
    }
}

private fun scanResultPayload(contents: String): String {
    // 与 Android 的官方 ScanQRCodeCommand 保持一致：先转义换行/制表符/反斜杠，
    // 再整体做一次表单 URL 编码，网页侧按原样解码一次。
    val escaped = contents
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
        .replace("\\", "%5c")
    return JSONObject()
        .put("resultStr", formUrlEncode(escaped))
        .put("type", "raw")
        .put("scanType", "qrCode")
        .put("errMsg", "scanQRCode:ok")
        .toString()
}

private fun formUrlEncode(value: String): String {
    val bytes = value.encodeToByteArray()
    val hex = "0123456789ABCDEF"
    val sb = StringBuilder(bytes.size)
    for (b in bytes) {
        val code = b.toInt() and 0xFF
        val ch = code.toChar()
        when {
            ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' ||
                ch == '-' || ch == '_' || ch == '.' || ch == '*' -> sb.append(ch)
            ch == ' ' -> sb.append('+')
            else -> {
                sb.append('%')
                sb.append(hex[code shr 4])
                sb.append(hex[code and 0x0F])
            }
        }
    }
    return sb.toString()
}

/** 把字符串包成 JS 字面量，给 evaluateJavaScript 拼脚本用。 */
internal fun jsQuote(value: String): String {
    val sb = StringBuilder(value.length + 2)
    sb.append('"')
    for (ch in value) {
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> if (ch.code < 0x20) sb.append("\\u").append(ch.code.toString(16).padStart(4, '0')) else sb.append(ch)
        }
    }
    sb.append('"')
    return sb.toString()
}

private class WKWhistleHandler(
    private val controller: IosWebController
) : NSObject(), WKScriptMessageHandlerProtocol {

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage
    ) {
        if (didReceiveScriptMessage.name != "idutWhistle") return
        val raw = didReceiveScriptMessage.body as? String ?: return
        controller.handleWhistleCommand(raw)
    }
}

private class WKFetchHandler(
    private val controller: IosWebController
) : NSObject(), WKScriptMessageHandlerProtocol {

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage
    ) {
        if (didReceiveScriptMessage.name != "idutFetch") return
        val raw = didReceiveScriptMessage.body as? String ?: return
        val callback = controller.fetchCallback ?: return
        controller.fetchCallback = null
        callback(raw)
    }
}

private class WKExternalHandler(
    private val controller: IosWebController
) : NSObject(), WKScriptMessageHandlerProtocol {

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage
    ) {
        if (didReceiveScriptMessage.name != "idutOpen") return
        val raw = didReceiveScriptMessage.body as? String ?: return
        val url = NSURL.URLWithString(raw) ?: return
        controller.openExternal(url)
    }
}

private class WKGeoHandler(
    private val controller: IosWebController
) : NSObject(), WKScriptMessageHandlerProtocol {

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage
    ) {
        if (didReceiveScriptMessage.name != "idutGeo") return
        val raw = didReceiveScriptMessage.body as? String ?: return
        val id = raw.filter { it.isLetterOrDigit() }.take(32)
        iosLocationProvider.request { point, error ->
            val js = if (point == null) {
                "window.__idutGeoResolve && window.__idutGeoResolve('$id',null,null,0,'${error ?: "unavailable"}')"
            } else {
                val gcj = GeoCoord.wgs84ToGcj02(point.first, point.second)
                "window.__idutGeoResolve && window.__idutGeoResolve('$id',${gcj.first},${gcj.second},${point.third},null)"
            }
            controller.webView?.evaluateJavaScript(js, completionHandler = null)
        }
    }
}

/**
 * 系统定位。只在地图页面第一次请求时申请权限，不在启动时打扰用户。
 */
@Suppress("CONFLICTING_OVERLOADS")
@OptIn(ExperimentalForeignApi::class)
private class IosLocationProvider : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager()
    private var callback: ((Triple<Double, Double, Float>?, String?) -> Unit)? = null
    private var active = false
    private var timer: NSTimer? = null

    init {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest
    }

    fun request(callback: (Triple<Double, Double, Float>?, String?) -> Unit) {
        if (active) return
        active = true
        this.callback = callback
        val status = manager.authorizationStatus
        when (status) {
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> {
                finish(null, "denied")
            }
            kCLAuthorizationStatusNotDetermined -> {
                manager.requestWhenInUseAuthorization()
                startTimeout()
            }
            else -> start()
        }
    }

    private fun start() {
        if (CLLocationManager.locationServicesEnabled()) {
            startTimeout()
            manager.startUpdatingLocation()
        } else {
            finish(null, "location services off")
        }
    }

    private fun startTimeout() {
        timer?.invalidate()
        timer = NSTimer.scheduledTimerWithTimeInterval(9.0, false) {
            finish(null, "timeout")
        }
    }

    private fun finish(point: Triple<Double, Double, Float>?, error: String?) {
        if (!active) return
        active = false
        timer?.invalidate()
        timer = null
        manager.stopUpdatingLocation()
        val cb = callback
        callback = null
        cb?.invoke(point, error)
    }

    @ObjCSignatureOverride
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> start()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> finish(null, "denied")
        }
    }

    @ObjCSignatureOverride
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        location.coordinate.useContents {
            finish(
                Triple(latitude, longitude, location.horizontalAccuracy.toFloat().coerceAtLeast(10f)),
                null
            )
        }
    }

    @ObjCSignatureOverride
    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        finish(null, didFailWithError.localizedDescription)
    }

}

private val iosLocationProvider = IosLocationProvider()

/** WGS84 → GCJ-02，和 Android 的地图定位使用同一套转换。 */
private object GeoCoord {
    private const val A = 6378245.0
    private const val EE = 0.00669342162296594323

    fun wgs84ToGcj02(lat: Double, lng: Double): Pair<Double, Double> {
        if (outOfChina(lat, lng)) return lat to lng
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((A * (1 - EE)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (A / sqrtMagic * cos(radLat) * PI)
        return (lat + dLat) to (lng + dLng)
    }

    private fun outOfChina(lat: Double, lng: Double): Boolean =
        lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
fun IosWebView(
    url: String,
    controller: IosWebController,
    modifier: Modifier = Modifier
) {
    UIKitView(
        modifier = modifier,
        factory = {
            val view = WKWebView(
                frame = CGRectMake(0.0, 0.0, 0.0, 0.0),
                configuration = controller.makeConfiguration()
            )
            controller.attach(view)
            view
        },
        update = { view ->
            if (controller.webView !== view) {
                controller.attach(view)
            }
        }
    )
}
