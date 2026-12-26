package com.zhchmmx.idutmaterial.compat

internal data class NetworkState(
    val description: String = "检测中",
    val connected: Boolean = true,
    val campusLike: Boolean = false,
    val ipv4: String? = null
)

internal val networkState = kotlinx.coroutines.flow.MutableStateFlow(NetworkState())

actual object NetworkProbe {
    actual fun isCampusLike(context: PlatformContext) = networkState.value.campusLike
    actual fun localIpv4(context: PlatformContext) = networkState.value.ipv4
}
