package com.zhchmmx.idutmaterial.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.zhchmmx.idutmaterial.compat.LruCache
import com.zhchmmx.idutmaterial.compat.decodeBytes
import com.zhchmmx.idut.http.Http
import com.zhchmmx.idutmaterial.compat.CookieManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.zhchmmx.idutmaterial.data.GalleryBanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 消息页 banner：直接用 Material 3 的 HorizontalCenteredHeroCarousel 本体。
 *
 * 数据来自学校 getGallery 接口；翻页、吸附全部用控件默认行为，
 * 不做自动轮播、不额外加指示器。点击打开学校配的链接。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolBanner(
    banners: List<GalleryBanner>,
    onBannerClick: (GalleryBanner) -> Unit
) {
    if (banners.isEmpty()) return

    // CMP 的 material3 暂无 Carousel：用 HorizontalPager 复刻居中英雄卡观感
    // （两侧露边 + 圆角裁切 + 吸附翻页），交互与原版一致。
    val state = rememberPagerState { banners.size }
    HorizontalPager(
        state = state,
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        pageSpacing = 10.dp,
        pageSize = PageSize.Fill
    ) { index ->
        val banner = banners[index]
        BannerItem(banner = banner, onClick = { onBannerClick(banner) })
    }
}

@Composable
private fun BannerItem(
    banner: GalleryBanner,
    onClick: () -> Unit
) {
    // maskClip 是 Carousel 自带的裁切 API，让圆角跟着卡片尺寸变化走。
    BannerImage(
        url = banner.picUri,
        contentDescription = banner.title,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .clickable(enabled = banner.url.isNotBlank(), onClick = onClick)
    )
}

/** banner 图片内存缓存：翻页来回滑不重复下载。 */
private val bannerImageCache = LruCache<String, ImageBitmap>(24)

@Composable
private fun BannerImage(url: String, contentDescription: String?, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf(bannerImageCache.get(url)) }
    LaunchedEffect(url) {
        if (bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.Default) {
            runCatching {
                val headers = CookieManager.getInstance().getCookie(url)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { mapOf("Cookie" to it) } ?: emptyMap()
                val result = Http.bytes(url, headers)
                if (result.code !in 200..299) return@runCatching null
                decodeBytes(result.data)?.also { bannerImageCache.put(url, it) }
            }.getOrNull()
        }
        bitmap = loaded
    }
    val image = bitmap ?: return
    Image(
        bitmap = image,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
