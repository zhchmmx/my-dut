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
import com.zhchmmx.idutmaterial.data.SportsPlatform
import kotlinx.cinterop.ExperimentalForeignApi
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
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSObject
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSTimer
import platform.UIKit.UIApplication
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKNavigationResponse
import platform.WebKit.WKNavigationResponsePolicy
import platform.WebKit.WKNavigationResponsePolicyAllow
import platform.WebKit.WKNavigationResponsePolicyCancel
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTimeAtDocumentStart
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val WEISHAO_SUFFIX = " weishao(3.3.12.75026)"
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
    internal var geoHandler: WKGeoHandler? = null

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

    private var thenUrl: String? = null
    private var thenMatch: String? = null
    private var thenAttempts = 0
    private var thenNavigated = false
    private var onCardHost = false
    private var pageTimer: NSTimer? = null
    private var pendingUrl: String? = null

    fun configure(desktop: Boolean, weishao: Boolean, thenUrl: String?, thenMatch: String?) {
        this.desktop = desktop
        this.weishao = weishao
        this.thenUrl = thenUrl
        this.thenMatch = thenMatch
    }

    internal fun makeConfiguration(): WKWebViewConfiguration {
        val config = WKWebViewConfiguration()
        config.websiteDataStore = WKWebsiteDataStore.defaultDataStore()
        config.preferences.javaScriptEnabled = true
        config.allowsInlineMediaPlayback = true
        config.userContentController.addUserScript(
            WKUserScript(
                source = GEO_SCRIPT,
                injectionTime = WKUserScriptInjectionTimeAtDocumentStart,
                forMainFrameOnly = false
            )
        )
        val handler = WKGeoHandler(this)
        geoHandler = handler
        config.userContentController.addScriptMessageHandler(handler, name = "idutGeo")
        return config
    }

    internal fun attach(view: WKWebView) {
        webView = view
        view.navigationDelegate = WKWebNavigationDelegate(this)
        view.uiDelegate = WKWebUIDelegate(this)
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

    internal fun pageStarted(url: String?) {
        loading = true
        progress = 0.05f
        currentUrl = url
        errorText = null
    }

    internal fun pageFinished(url: String?) {
        loading = false
        progress = 1f
        currentUrl = url
        errorText = null
        val value = url.orEmpty()
        if (value.isBlank() || value == "about:blank") return

        onPageFinished?.invoke(value)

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
        finishWithError(message)
    }

    private fun finishWithError(message: String) {
        errorText = message
        onPageError?.invoke(message)
    }

    private fun pollCardTarget() {
        val target = thenUrl ?: return
        if (thenNavigated) return
        val host = runCatching { NSURL.URLWithString(currentUrl.orEmpty())?.host }.getOrNull()
        if (host != null && host != "card.m.dlut.edu.cn") {
            thenNavigated = true
            return
        }
        if (thenAttempts >= 8) {
            thenNavigated = true
            load(target)
            return
        }
        thenAttempts += 1
        val match = (thenMatch ?: "").replace("\"", "")
        val script = """
            (function(){
              try {
                var a = document.querySelector('a[href*="$match"]');
                if (a && a.href) return a.href;
                var html = document.documentElement.innerHTML.replace(/&amp;/g, '&');
                var m = html.match(/[^"'\s<>]*$match[^"'\s<>]*/);
                if (m && m[0]) return new URL(m[0], location.href).href;
              } catch (e) {}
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

    /** 把当前页面交给 WebVPN。和 Android 的菜单项一致。 */
    fun openWithWebVpn() {
        val url = currentUrl ?: return
        load(SportsPlatform.wrap(url))
    }

    internal fun release() {
        pageTimer?.invalidate()
        pageTimer = null
        webView?.stopLoading()
        webView?.navigationDelegate = null
        webView?.uiDelegate = null
    }

    companion object {
        private const val GEO_SCRIPT = """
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
            })();
        """.trimIndent()
    }
}

@Suppress("CONFLICTING_OVERLOADS")
private class WKWebNavigationDelegate(
    private val controller: IosWebController
) : NSObject(), WKNavigationDelegateProtocol {

    override fun webView(webView: WKWebView, didStartProvisionalNavigation: WKNavigation?) {
        controller.pageStarted(webView.URL?.absoluteString)
    }

    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        controller.pageFinished(webView.URL?.absoluteString)
    }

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

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationResponse: WKNavigationResponse,
        decisionHandler: (WKNavigationResponsePolicy) -> Unit
    ) {
        val response = decidePolicyForNavigationResponse.response as? NSHTTPURLResponse
        val code = response?.statusCode?.toInt() ?: 0
        if (decidePolicyForNavigationResponse.isForMainFrame && (code == 404 || code >= 500)) {
            controller.pageFailed("网页返回 HTTP $code")
            decisionHandler(WKNavigationResponsePolicyCancel)
            return
        }
        decisionHandler(WKNavigationResponsePolicyAllow)
    }
}

@Suppress("CONFLICTING_OVERLOADS")
private class WKWebUIDelegate(
    private val controller: IosWebController
) : NSObject(), WKUIDelegateProtocol {
    // WKWebView 的定位由页面里的 navigator.geolocation 桥接管，不需要在这里弹系统框。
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
        IosLocationProvider.shared.request { point, error ->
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
private class IosLocationProvider : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager()
    private var callback: ((Triple<Double, Double, Float>?, String?) -> Unit)? = null
    private var resolved = false
    private var timer: NSTimer? = null

    init {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest
    }

    fun request(callback: (Triple<Double, Double, Float>?, String?) -> Unit) {
        if (resolved) return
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
        if (resolved) return
        resolved = true
        timer?.invalidate()
        timer = null
        manager.stopUpdatingLocation()
        val cb = callback
        callback = null
        cb?.invoke(point, error)
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> start()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> finish(null, "denied")
        }
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        location.coordinate.useContents {
            finish(
                Triple(latitude, longitude, location.horizontalAccuracy.toFloat().coerceAtLeast(10f)),
                null
            )
        }
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        finish(null, didFailWithError.localizedDescription)
    }

    companion object {
        val shared = IosLocationProvider()
    }
}

/** WGS84 → GCJ-02，和 Android 的地图定位使用同一套转换。 */
private object GeoCoord {
    private const val A = 6378245.0
    private const val EE = 0.00669342162296594323

    fun wgs84ToGcj02(lat: Double, lng: Double): Pair<Double, Double> {
        if (outOfChina(lat, lng)) return lat to lng
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * Math.PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((A * (1 - EE)) / (magic * sqrtMagic) * Math.PI)
        dLng = (dLng * 180.0) / (A / sqrtMagic * cos(radLat) * Math.PI)
        return (lat + dLat) to (lng + dLng)
    }

    private fun outOfChina(lat: Double, lng: Double): Boolean =
        lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * Math.PI) + 40.0 * sin(y / 3.0 * Math.PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * Math.PI) + 320 * sin(y * Math.PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * Math.PI) + 20.0 * sin(2.0 * x * Math.PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * Math.PI) + 40.0 * sin(x / 3.0 * Math.PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * Math.PI) + 300.0 * sin(x / 30.0 * Math.PI)) * 2.0 / 3.0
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
