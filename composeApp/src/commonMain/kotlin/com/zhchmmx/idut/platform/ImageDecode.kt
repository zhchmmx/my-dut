package com.zhchmmx.idut.platform

import androidx.compose.ui.graphics.ImageBitmap

/** 解码图片字节（验证码等）。Android=BitmapFactory，iOS=UIImage。 */
expect fun decodeImageBytes(bytes: ByteArray): ImageBitmap?