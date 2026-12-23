package com.zhchmmx.idutmaterial.data

/** 调试模式里当前 WebView 页面的补充诊断，随「诊断」按钮一起复制。 */
object WebDiagnostics {

    private var owner: String? = null
    private var block: String? = null
    private var refresher: ((() -> Unit) -> Unit)? = null

    fun publish(owner: String, text: String) {
        this.owner = owner
        this.block = text
    }

    fun setRefresher(owner: String, refresher: (() -> Unit) -> Unit) {
        this.owner = owner
        this.refresher = refresher
    }

    fun clear(owner: String) {
        if (this.owner == owner) {
            this.owner = null
            this.block = null
            this.refresher = null
        }
    }

    fun current(): String? = block?.takeIf { it.isNotBlank() }

    /** 点击诊断时先让当前 WebView 重新读一次存储，再生成快照。 */
    fun refreshThen(onReady: () -> Unit) {
        val current = refresher
        if (current == null) onReady() else current(onReady)
    }

    /** 在页面上下文里采集 localStorage / sessionStorage / document.cookie 的键名和长度。 */
    const val PAGE_STORAGE_SCRIPT = """
(function(){
  function listStorage(name, store){
    var items = [];
    try {
      if (!store) return name + '：无法访问';
      var total = store.length;
      for (var i = 0; i < total && i < 200; i++) {
        var k = store.key(i);
        if (k === null) continue;
        var v = '';
        try { v = store.getItem(k) || ''; } catch (e) { v = ''; }
        items.push(k + '(' + v.length + ')');
      }
      return name + '（' + total + ' 项，值为空时显示 0）：' + (items.length ? items.join(', ') : '无');
    } catch (e) {
      return name + '：读取失败 ' + String(e);
    }
  }
  var lines = [];
  try {
    lines.push('文档状态：' + document.readyState + '，字符集：' + (document.characterSet || '未知'));
  } catch (e) {}
  try {
    lines.push('安全上下文：' + (window.isSecureContext ? '是' : '否') +
      '，Cookie 开关：' + (navigator.cookieEnabled ? '开' : '关'));
  } catch (e) {}
  try {
    var cookie = document.cookie || '';
    var arr = [];
    if (cookie) {
      cookie.split(';').forEach(function(part){
        part = part.trim();
        if (!part) return;
        var idx = part.indexOf('=');
        var k = idx < 0 ? part : part.slice(0, idx);
        var v = idx < 0 ? '' : part.slice(idx + 1);
        arr.push(k + '(' + v.length + ')');
      });
    }
    lines.push('document.cookie（' + arr.length + ' 项，JS 不可见的 HttpOnly 项需看上面的 WebView Cookie）：' +
      (arr.length ? arr.join(', ') : '无'));
  } catch (e) {
    lines.push('document.cookie：读取失败 ' + String(e));
  }
  try {
    lines.push(listStorage('localStorage', window.localStorage));
  } catch (e) {
    lines.push('localStorage：读取失败 ' + String(e));
  }
  try {
    lines.push(listStorage('sessionStorage', window.sessionStorage));
  } catch (e) {
    lines.push('sessionStorage：读取失败 ' + String(e));
  }
  return lines.join('\n');
})()
"""

    fun buildBlock(
        url: String?,
        title: String?,
        referrer: String?,
        userAgent: String?,
        cookieHeader: String?,
        settings: String?,
        storage: String?
    ): String = buildString {
        appendLine("当前地址：${Diagnostics.detailedUrl(url)}")
        appendLine("页面标题：${title?.take(160)?.ifBlank { "无" } ?: "无"}")
        appendLine("来源页：${Diagnostics.safeUrl(referrer)}")
        appendLine("User-Agent：${userAgent?.take(300)?.ifBlank { "未知" } ?: "未知"}")
        if (!cookieHeader.isNullOrBlank()) {
            appendLine("Cookie（WebView 当前 URL）：${cookieSummary(cookieHeader)}")
        }
        if (!settings.isNullOrBlank()) {
            appendLine("WebView 设置：$settings")
        }
        if (storage.isNullOrBlank()) {
            append("网页存储：等待页面加载完成")
        } else {
            appendLine("网页存储：")
            append(storage.trim())
        }
    }

    private fun cookieSummary(cookieHeader: String): String {
        val items = cookieHeader.split(';').mapNotNull { raw ->
            val part = raw.trim()
            if (part.isEmpty()) return@mapNotNull null
            val name = part.substringBefore('=')
            val value = part.substringAfter('=', "")
            "$name(${value.length})"
        }
        if (items.isEmpty()) return "无"
        val shown = items.take(80).joinToString(", ")
        return "${items.size} 项（值为空时显示 0）：$shown" + if (items.size > 80) " …" else ""
    }
}
