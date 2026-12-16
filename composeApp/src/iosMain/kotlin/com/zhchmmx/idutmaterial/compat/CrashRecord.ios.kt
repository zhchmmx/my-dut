@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class
)

package com.zhchmmx.idutmaterial.compat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.zhchmmx.idutmaterial.ui.theme.AppAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.zhchmmx.idutmaterial.ui.theme.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.usePinned
import kotlin.native.setUnhandledExceptionHook
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToURL

/**
 * 未捕获异常记录。
 *
 * iOS 包是 strip 过的，崩溃日志里只有地址，认不出异常类名和消息；Kotlin/Native
 * 在后台队列上没人接的异常会直接 abort。这里挂一个全局钩子，把异常类名、消息和
 * 栈写进 Documents，下次启动弹出来，下次再崩就不用靠反汇编猜了。
 *
 * 钩子只负责记录，运行时之后照样终止进程。
 */
object CrashRecord {

    private const val FILE = "idut_crash_last.txt"

    fun install() {
        setUnhandledExceptionHook { throwable ->
            runCatching { write(describe(throwable)) }
        }
    }

    /** 上次崩溃留下的记录；没有就返回 null。 */
    fun read(): String? {
        val data = runCatching {
            NSData.dataWithContentsOfURL(NSURL.fileURLWithPath(path()))
        }.getOrNull() ?: return null
        val bytes = runCatching { data.toByteArrayCompat() }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val text = runCatching { bytes.decodeToString() }.getOrNull() ?: return null
        return text.takeIf { it.isNotBlank() }
    }

    fun clear() {
        runCatching { NSFileManager.defaultManager.removeItemAtPath(path(), null) }
    }

    private fun describe(throwable: Throwable): String = buildString {
        appendLine("MyDUT 未捕获异常")
        appendLine("时间戳：${NSDate().timeIntervalSince1970}")
        appendLine("异常类：${throwable::class.simpleName ?: throwable::class.toString()}")
        appendLine("toString：$throwable")
        appendLine("消息：${throwable.message ?: "（无）"}")
        appendLine("cause：${throwable.cause?.toString() ?: "（无）"}")
        appendLine("栈：")
        appendLine(runCatching { throwable.stackTraceToString() }.getOrDefault("（取栈失败）"))
    }

    private fun path(): String {
        val base = runCatching {
            NSFileManager.defaultManager.URLsForDirectory(
                NSDocumentDirectory,
                NSUserDomainMask
            ).firstOrNull() as? NSURL
        }.getOrNull()
        val dir = base?.path ?: "/tmp"
        return "$dir/$FILE"
    }

    private fun write(text: String) {
        val data = text.encodeToByteArray().toNSDataCompat()
        data.writeToURL(NSURL.fileURLWithPath(path()), true)
    }

    private fun ByteArray.toNSDataCompat(): NSData = memScoped {
        NSData.create(bytes = allocArrayOf(this@toNSDataCompat), length = size.toULong())
    }

    private fun NSData.toByteArrayCompat(): ByteArray {
        val result = ByteArray(length.toInt())
        if (result.isNotEmpty()) {
            result.usePinned { pinned ->
                platform.posix.memcpy(pinned.addressOf(0), bytes, length)
            }
        }
        return result
    }
}

/**
 * 上次崩溃记录的弹窗。启动时读一次，有记录才弹；点「知道了」删掉记录，
 * 避免每次启动都弹一遍。
 */
@Composable
fun CrashRecordDialog() {
    val context = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { text = CrashRecord.read() }
    val value = text ?: return
    AppAlertDialog(
        onDismissRequest = {},
        title = { Text("上次异常记录") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        },
        confirmButton = {
            AppTextButton(onClick = {
                clipboardSet(context, "MyDUT 异常记录", value)
                toast(context, "已复制")
            }) { Text("复制") }
        },
        dismissButton = {
            AppTextButton(onClick = {
                CrashRecord.clear()
                text = null
            }) { Text("知道了") }
        }
    )
}
