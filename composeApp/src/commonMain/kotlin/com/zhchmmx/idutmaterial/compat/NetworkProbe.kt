package com.zhchmmx.idutmaterial.compat

/** 校园网判定与本机 IPv4（Android=ConnectivityManager，iOS=NWPathMonitor/getifaddrs）。 */
expect object NetworkProbe {
    fun isCampusLike(context: PlatformContext): Boolean
    fun localIpv4(context: PlatformContext): String?
}
