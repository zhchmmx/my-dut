package com.zhchmmx.idutmaterial

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.zhchmmx.idutmaterial.compat.SystemCalendar
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.ExamCalendar
import com.zhchmmx.idutmaterial.data.ExamRecord
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.SessionRefresher
import com.zhchmmx.idutmaterial.ui.ExamCalendarUi
import com.zhchmmx.idutmaterial.ui.ExamScreen
import com.zhchmmx.idutmaterial.ui.ExamUiState
import com.zhchmmx.idutmaterial.ui.theme.IdutTheme
import com.zhchmmx.idutmaterial.web.AcademicKind
import com.zhchmmx.idutmaterial.web.AcademicLoadResult
import com.zhchmmx.idutmaterial.web.AcademicWebReader

/**
 * 原生考试安排页：读取官方考试页面，按考试卡片展示时间、考场和座位。
 * 右上角可随时切到网页版。
 */
class ExamActivity : ComponentActivity() {

    private var state by mutableStateOf<ExamUiState>(ExamUiState.Loading)
    private var reader: AcademicWebReader? = null
    private var resumedOnce = false
    private var autoRetried = false

    /** 已经在系统日历里的考试 key，以及是否正在写入。 */
    private var calendarKeys by mutableStateOf<Set<String>>(emptySet())
    private var calendarBusy by mutableStateOf(false)
    private var pendingCalendarAction: (() -> Unit)? = null

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val action = pendingCalendarAction
        pendingCalendarAction = null
        if (grants.values.all { it }) {
            refreshCalendarKeys()
            action?.invoke()
        } else {
            toast(this@ExamActivity, "需要日历权限才能把考试加入日历")
        }
    }

    /** 没权限就先申请，拿到权限后再执行 action。 */
    private fun withCalendarPermission(action: () -> Unit) {
        if (SystemCalendar.hasPermission()) {
            action()
            return
        }
        pendingCalendarAction = action
        calendarPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR
            )
        )
    }

    private fun refreshCalendarKeys() {
        lifecycleScope.launch {
            calendarKeys = withContext(Dispatchers.IO) {
                runCatching { ExamCalendar.existingKeys() }.getOrDefault(emptySet())
            }
        }
    }

    private fun addToCalendar(records: List<ExamRecord>) {
        if (calendarBusy || records.isEmpty()) return
        calendarBusy = true
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { ExamCalendar.add(records) }
                    .getOrElse { ExamCalendar.Outcome(0, 0, records.size, 0) }
            }
            calendarKeys = withContext(Dispatchers.IO) {
                runCatching { ExamCalendar.existingKeys() }.getOrDefault(calendarKeys)
            }
            calendarBusy = false
            val message = when {
                records.size == 1 -> when {
                    outcome.added == 1 -> "已加入日历"
                    outcome.skipped == 1 -> "日历里已经有这场考试了"
                    outcome.unparsed == 1 -> "这场考试的时间识别不了，没法加入日历"
                    else -> "加入失败，请检查日历权限后重试"
                }
                else -> buildString {
                    append("已加入 ${outcome.added} 场")
                    if (outcome.skipped > 0) append("，${outcome.skipped} 场已在日历中")
                    if (outcome.failed > 0) append("，${outcome.failed} 场失败")
                    if (outcome.unparsed > 0) append("，${outcome.unparsed} 场时间识别不了")
                }
            }
            toast(this@ExamActivity, message)
        }
    }

    private fun removeFromCalendar(record: ExamRecord) {
        if (calendarBusy) return
        calendarBusy = true
        lifecycleScope.launch {
            val removed = withContext(Dispatchers.IO) {
                runCatching { ExamCalendar.remove(record) }.getOrDefault(0)
            }
            calendarKeys = withContext(Dispatchers.IO) {
                runCatching { ExamCalendar.existingKeys() }.getOrDefault(emptySet())
            }
            calendarBusy = false
            toast(
                this@ExamActivity,
                if (removed > 0) "已从日历删除" else "日历里没找到这场考试"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IdutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ExamScreen(
                        state = state,
                        onBack = { finish() },
                        onRefresh = { load() },
                        onOpenWeb = {
                            AuthManager.injectSession(this@ExamActivity)
                            openWeb(
                                this@ExamActivity,
                                ModuleCatalog.EXAM_URL,
                                "考试安排（网页版）",
                                true
                            )
                        },
                        onLogin = {
                            startActivity(Intent(this@ExamActivity, LoginActivity::class.java))
                        },
                        calendar = if (SystemCalendar.supported) ExamCalendarUi(
                            addedKeys = calendarKeys,
                            busy = calendarBusy,
                            onAddOne = { record ->
                                withCalendarPermission { addToCalendar(listOf(record)) }
                            },
                            onRemoveOne = { record ->
                                withCalendarPermission { removeFromCalendar(record) }
                            },
                            onAddAll = {
                                val records = (state as? ExamUiState.Content)?.data?.records.orEmpty()
                                withCalendarPermission { addToCalendar(records) }
                            }
                        ) else null
                    )
                }
            }
        }
        load()
        refreshCalendarKeys()
    }

    override fun onResume() {
        super.onResume()
        if (resumedOnce && reader == null) load()
        resumedOnce = true
        refreshCalendarKeys()
    }

    override fun onDestroy() {
        loadJob?.cancel()
        reader?.cancel()
        reader = null
        super.onDestroy()
    }

    private var loadJob: Job? = null

    private fun load() {
        loadJob?.cancel()
        reader?.cancel()
        reader = null
        autoRetried = false
        // 缓存优先：有上次的考试安排就直接展示，网络刷新成功后静默覆盖。
        val cached = com.zhchmmx.idutmaterial.data.ExamCache.load(this)
        state = if (cached != null) ExamUiState.Content(cached) else ExamUiState.Loading
        loadJob = lifecycleScope.launch {
            // 先按官方规则检查票据年龄，该换就换。
            withContext(Dispatchers.IO) { SessionRefresher.ensure(this@ExamActivity) }
            if (isFinishing || isDestroyed) return@launch
            reader = AcademicWebReader(
                activity = this@ExamActivity,
                kind = AcademicKind.EXAM,
            onResult = { result ->
                reader = null
                state = when (result) {
                    is AcademicLoadResult.Exam -> {
                        com.zhchmmx.idutmaterial.data.ExamCache.save(this@ExamActivity, result.data)
                        com.zhchmmx.idutmaterial.notification.ReminderScheduler
                            .updateExam(this@ExamActivity, result.data)
                        ExamUiState.Content(result.data)
                    }
                    is AcademicLoadResult.NeedLogin -> {
                        // 票据过期时先续一次期，成功就不打扰用户。
                        if (!autoRetried) {
                            autoRetried = true
                            lifecycleScope.launch {
                                val renewed = withContext(Dispatchers.IO) {
                                    SessionRefresher.ensure(this@ExamActivity, force = true)
                                }
                                if (renewed) load()
                                else if (cached == null) {
                                    state = ExamUiState.Failure(
                                        title = "需要重新登录",
                                        detail = result.message,
                                        needLogin = true
                                    )
                                }
                            }
                        }
                        if (cached != null) {
                            ExamUiState.Content(cached)
                        } else {
                            ExamUiState.Failure(
                                title = "正在恢复登录态…",
                                detail = "正在重新连接教务系统",
                                needLogin = false
                            )
                        }
                    }
                    is AcademicLoadResult.Error -> {
                        if (cached != null) {
                            ExamUiState.Content(cached)
                        } else {
                            ExamUiState.Failure(
                                title = "考试安排读取失败",
                                detail = result.message,
                                needLogin = false
                            )
                        }
                    }
                    is AcademicLoadResult.Grade -> {
                        if (cached != null) {
                            ExamUiState.Content(cached)
                        } else {
                            ExamUiState.Failure(
                                title = "考试安排读取失败",
                                detail = "页面返回的数据类型不正确，请重试。",
                                needLogin = false
                            )
                        }
                    }
                }
            }
                ).also { it.start() }
        }
    }
}
