package com.zhchmmx.idutmaterial.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.zhchmmx.idutmaterial.compat.qrBitmap as platformQr

/** 本地把字符串画成二维码，和官方 MyCardActivity 一样用 ZXing 生成（iOS 走 CoreImage）。 */
fun qrBitmap(content: String, sizePx: Int): ImageBitmap? {
    if (content.isBlank() || sizePx <= 0) return null
    return platformQr(content, sizePx)
}
