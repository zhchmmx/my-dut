package com.zhchmmx.idutmaterial.compat

/**
 * iOS 校园网判定 / 本机 IPv4。
 *
 * 不依赖 NWPathMonitor / getifaddrs 这类易碎 cinterop：
 * - isCampusLike 返回 false，让 iOS 统一走 WebVPN 入口（校内外均可达）；
 * - localIpv4 返回 null（诊断信息缺省）。
 */
actual object NetworkProbe {
    actual fun isCampusLike(context: PlatformContext): Boolean = false
    actual fun localIpv4(context: PlatformContext): String? = null
}