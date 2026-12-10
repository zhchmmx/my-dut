package com.zhchmmx.idutmaterial.compat

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

actual object NetworkProbe {
    actual fun isCampusLike(context: PlatformContext): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    actual fun localIpv4(context: PlatformContext): String? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        val link = manager.getLinkProperties(network) ?: return null
        return link.linkAddresses.firstOrNull { address ->
            address.address is Inet4Address && !address.address.isLoopbackAddress
        }?.address?.hostAddress
    }
}
