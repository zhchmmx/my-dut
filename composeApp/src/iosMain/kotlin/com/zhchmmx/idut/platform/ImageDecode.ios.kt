package com.zhchmmx.idut.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import platform.UIKit.UIImage

actual fun decodeImageBytes(bytes: ByteArray): ImageBitmap? = runCatching {
    UIImage.imageWithData(bytes.toNSData())?.toComposeImageBitmap()
}.getOrNull()