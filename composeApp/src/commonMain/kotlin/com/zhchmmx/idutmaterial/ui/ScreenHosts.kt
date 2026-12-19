package com.zhchmmx.idutmaterial.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.zhchmmx.idutmaterial.compat.LocalContext
import com.zhchmmx.idutmaterial.compat.SystemCalendar
import com.zhchmmx.idutmaterial.compat.SystemClock
import com.zhchmmx.idutmaterial.compat.openWebPage
import com.zhchmmx.idutmaterial.compat.toast
import com.zhchmmx.idutmaterial.compat.webHostOrNull
import com.zhchmmx.idutmaterial.data.AppSettings
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.Campus
import com.zhchmmx.idutmaterial.data.CardRepository
import com.zhchmmx.idutmaterial.data.Diagnostics
import com.zhchmmx.idutmaterial.data.ExamCache
import com.zhchmmx.idutmaterial.data.ExamCalendar
import com.zhchmmx.idutmaterial.data.ExamRecord
import com.zhchmmx.idutmaterial.data.HomeShortcutStore
import com.zhchmmx.idutmaterial.data.ModuleCatalog
import com.zhchmmx.idutmaterial.data.NetworkRepository
import com.zhchmmx.idutmaterial.data.OfficialAppRepository
import com.zhchmmx.idutmaterial.data.OfficialAppResult
import com.zhchmmx.idutmaterial.data.OfficialServiceBootstrap
import com.zhchmmx.idutmaterial.data.OfficialServiceStore
import com.zhchmmx.idutmaterial.data.ScheduleCalendar
import com.zhchmmx.idutmaterial.data.ScheduleRepository
import com.zhchmmx.idutmaterial.data.SessionRefresher
import com.zhchmmx.idutmaterial.data.SportsPlatform
import com.zhchmmx.idutmaterial.data.VirtualCardRepository
import com.zhchmmx.idutmaterial.notification.ReminderScheduler
import com.zhchmmx.idutmaterial.web.AcademicKind
import com.zhchmmx.idutmaterial.web.AcademicLoadResult
import com.zhchmmx.idutmaterial.web.AcademicWebReader
import com.zhchmmx.idutmaterial.web.CardBalanceWebReader
import com.zhchmmx.idutmaterial.web.NetworkWebReader
import com.zhchmmx.idutmaterial.web.PanjinLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

/**
 * 原版各 Activity 的加载逻辑原样抽到 common：
 * Android 的 Activity 仍用自己的那份（保持原样），iOS 路由栈用这里的宿主。
 * 缓存优先、票据续期、网页兜底的行为与原版一致。
 */

@Composable
fun ScheduleHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var selectedWeek by rememberSaveable { mutableStateOf<Int?>(null) }
    var state by remember {
        mutableStateOf<ScheduleUiState>(
            ScheduleRepository.cached(context)?.let { ScheduleUiState.Content(it) }
                ?: ScheduleUiState.Loading
        )
    }
    // ---- 系统日历（iOS 走 EventKit；Android 的 Activity 用自己的那套） ----
    val scope = rememberCoroutineScope()
    var calendarBusy by remember { mutableStateOf(false) }
    var calendarAdded by remember { mutableStateOf(false) }
    fun refreshCalendarState() {
        if (!SystemCalendar.supported) return
        scope.launch {
            calendarAdded = withContext(Dispatchers.Default) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
        }
    }
    LaunchedEffect(Unit) { refreshCalendarState() }
    suspend fun ensureCalendarPermission(): Boolean {
        if (SystemCalendar.hasPermission()) return true
        val granted = withContext(Dispatchers.Default) {
            runCatching { SystemCalendar.requestAccessBlocking() }.getOrDefault(false)
        }
        if (!granted) toast(context, "需要日历权限才能操作日历")
        return granted
    }
    fun addScheduleToCalendar() {
        val schedule = (state as? ScheduleUiState.Content)?.schedule ?: return
        if (calendarBusy) return
        calendarBusy = true
        scope.launch {
            if (!ensureCalendarPermission()) {
                calendarBusy = false
                return@launch
            }
            val outcome = withContext(Dispatchers.Default) {
                runCatching { ScheduleCalendar.add(schedule) }.getOrNull()
            }
            calendarAdded = withContext(Dispatchers.Default) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
            calendarBusy = false
            val message = when {
                outcome == null -> "加入失败，请检查日历权限后重试"
                outcome.added == 0 && outcome.skipped == 0 && outcome.failed == 0 ->
                    "课表里没有可写入的课程"
                else -> buildString {
                    append("已加入 ${outcome.added} 条日程")
                    if (outcome.skipped > 0) append("，${outcome.skipped} 条已在日历中")
                    if (outcome.failed > 0) append("，${outcome.failed} 条失败")
                }
            }
            toast(context, message)
        }
    }
    fun removeScheduleFromCalendar() {
        if (calendarBusy) return
        calendarBusy = true
        scope.launch {
            if (!ensureCalendarPermission()) {
                calendarBusy = false
                return@launch
            }
            val removed = withContext(Dispatchers.Default) {
                runCatching { ScheduleCalendar.removeAll() }.getOrDefault(0)
            }
            calendarAdded = withContext(Dispatchers.Default) {
                runCatching { ScheduleCalendar.hasAdded() }.getOrDefault(false)
            }
            calendarBusy = false
            toast(
                context,
                if (removed > 0) "已从日历删除 $removed 条课表日程"
                else "日历里没有本 App 写入的课表日程"
            )
        }
    }
    LaunchedEffect(refreshKey) {
        val cached = ScheduleRepository.cached(context)
        withContext(Dispatchers.Default) { SessionRefresher.ensure(context) }
        var result = withContext(Dispatchers.Default) { ScheduleRepository.load() }
        if (result is ScheduleRepository.Result.NeedLogin) {
            val renewed = withContext(Dispatchers.Default) { SessionRefresher.ensure(context, force = true) }
            if (renewed) result = withContext(Dispatchers.Default) { ScheduleRepository.load() }
        }
        state = when (result) {
            is ScheduleRepository.Result.Ok -> {
                ScheduleRepository.cache(context, result.schedule)
                ReminderScheduler.updateSchedule(context, result.schedule)
                ScheduleUiState.Content(result.schedule)
            }
            is ScheduleRepository.Result.NeedLogin ->
                cached?.let { ScheduleUiState.Content(it) }
                    ?: ScheduleUiState.Failure("需要重新登录", result.message, needLogin = true)
            is ScheduleRepository.Result.Error ->
                cached?.let { ScheduleUiState.Content(it) }
                    ?: ScheduleUiState.Failure("课表读取失败", result.message, needLogin = false)
        }
    }
    ScheduleScreen(
        state = state,
        selectedWeek = selectedWeek,
        onBack = onBack,
        onRetry = { refreshKey += 1 },
        onSelectWeek = { selectedWeek = it },
        onOpenWeb = {
            openWebPage(context, ModuleCatalog.JXGL_COURSE, "我的课表（网页版）", true)
        },
        onLogin = { navigator.openLogin() },
        onAddToCalendar = if (SystemCalendar.supported) {
            { addScheduleToCalendar() }
        } else {
            null
        },
        onRemoveFromCalendar = if (SystemCalendar.supported) {
            { removeScheduleFromCalendar() }
        } else {
            null
        },
        calendarAdded = calendarAdded,
        calendarBusy = calendarBusy
    )
}

@Composable
fun ExamHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember {
        mutableStateOf<ExamUiState>(
            ExamCache.load(context)?.let { ExamUiState.Content(it) } ?: ExamUiState.Loading
        )
    }
    // ---- 系统日历 ----
    val scope = rememberCoroutineScope()
    var calendarKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var calendarBusy by remember { mutableStateOf(false) }
    fun refreshCalendarKeys() {
        if (!SystemCalendar.supported) return
        scope.launch {
            calendarKeys = withContext(Dispatchers.Default) {
                runCatching { ExamCalendar.existingKeys() }.getOrDefault(emptySet())
            }
        }
    }
    LaunchedEffect(Unit) { refreshCalendarKeys() }
    suspend fun ensureCalendarPermission(): Boolean {
        if (SystemCalendar.hasPermission()) return true
        val granted = withContext(Dispatchers.Default) {
            runCatching { SystemCalendar.requestAccessBlocking() }.getOrDefault(false)
        }
        if (!granted) toast(context, "需要日历权限才能把考试加入日历")
        return granted
    }
    fun addExamsToCalendar(records: List<ExamRecord>) {
        if (calendarBusy || records.isEmpty()) return
        calendarBusy = true
        scope.launch {
            if (!ensureCalendarPermission()) {
                calendarBusy = false
                return@launch
            }
            val outcome = withContext(Dispatchers.Default) {
                runCatching { ExamCalendar.add(records) }
                    .getOrElse { ExamCalendar.Outcome(0, 0, records.size, 0) }
            }
            calendarKeys = withContext(Dispatchers.Default) {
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
            toast(context, message)
        }
    }
    fun removeExamFromCalendar(record: ExamRecord) {
        if (calendarBusy) return
        calendarBusy = true
        scope.launch {
            if (!ensureCalendarPermission()) {
                calendarBusy = false
                return@launch
            }
            val removed = withContext(Dispatchers.Default) {
                runCatching { ExamCalendar.remove(record) }.getOrDefault(0)
            }
            calendarKeys = withContext(Dispatchers.Default) {
                runCatching { ExamCalendar.existingKeys() }.getOrDefault(emptySet())
            }
            calendarBusy = false
            toast(context, if (removed > 0) "已从日历删除" else "日历里没找到这场考试")
        }
    }
    LaunchedEffect(refreshKey) {
        val cached = ExamCache.load(context)
        withContext(Dispatchers.Default) { SessionRefresher.ensure(context) }
        val reader = AcademicWebReader(
            activity = webHostOrNull(context),
            kind = AcademicKind.EXAM,
            onResult = {}
        )
        // 用同步读取接口（与原版 AcademicReader 相同），失败再续票重试一次。
        var result = withContext(Dispatchers.Default) {
            runCatching { com.zhchmmx.idut.data.AcademicReader.read(AcademicKind.EXAM) }
                .getOrElse { AcademicLoadResult.Error(it.message ?: "读取失败") }
        }
        if (result is AcademicLoadResult.NeedLogin) {
            val renewed = withContext(Dispatchers.Default) { SessionRefresher.ensure(context, force = true) }
            if (renewed) {
                result = withContext(Dispatchers.Default) {
                    runCatching { com.zhchmmx.idut.data.AcademicReader.read(AcademicKind.EXAM) }
                        .getOrElse { AcademicLoadResult.Error(it.message ?: "读取失败") }
                }
            }
        }
        reader.cancel()
        state = when (result) {
            is AcademicLoadResult.Exam -> {
                ExamCache.save(context, result.data)
                ReminderScheduler.updateExam(context, result.data)
                ExamUiState.Content(result.data)
            }
            is AcademicLoadResult.NeedLogin ->
                cached?.let { ExamUiState.Content(it) }
                    ?: ExamUiState.Failure("需要重新登录", result.message, needLogin = true)
            is AcademicLoadResult.Error ->
                cached?.let { ExamUiState.Content(it) }
                    ?: ExamUiState.Failure("考试安排读取失败", result.message, needLogin = false)
            else -> state
        }
    }
    ExamScreen(
        state = state,
        onBack = onBack,
        onRefresh = { refreshKey += 1 },
        onOpenWeb = {
            AuthManager.injectSession(context)
            openWebPage(context, ModuleCatalog.EXAM_URL, "考试安排（网页版）", true)
        },
        onLogin = { navigator.openLogin() },
        calendar = if (SystemCalendar.supported) ExamCalendarUi(
            addedKeys = calendarKeys,
            busy = calendarBusy,
            onAddOne = { record -> addExamsToCalendar(listOf(record)) },
            onRemoveOne = { record -> removeExamFromCalendar(record) },
            onAddAll = {
                val records = (state as? ExamUiState.Content)?.data?.records.orEmpty()
                addExamsToCalendar(records)
            }
        ) else null
    )
}

@Composable
fun CardHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<CardUiState>(CardUiState.Loading()) }
    LaunchedEffect(refreshKey) {
        state = CardUiState.Loading()
        val result = withContext(Dispatchers.Default) { CardRepository.load(context) }
        when (result) {
            is CardRepository.Result.Ok -> state = CardUiState.Content(
                info = result.info,
                name = AuthManager.displayName(context),
                studentNumber = AuthManager.studentNumber(context)
            )
            is CardRepository.Result.NeedLogin -> {
                // 与原版一致：隐藏 WebView 走官方玉兰卡网页兜底。
                state = CardUiState.Loading("正在同步余额，请稍候…")
                val reader = CardBalanceWebReader(
                    activity = webHostOrNull(context),
                    onBalance = { balance ->
                        CardRepository.cache(context, balance)
                        state = CardUiState.Content(
                            info = CardRepository.CardInfo(balance, null, "官方玉兰卡网页"),
                            name = AuthManager.displayName(context),
                            studentNumber = AuthManager.studentNumber(context)
                        )
                    },
                    onFailure = {
                        state = CardUiState.Failure(
                            title = "玉兰卡余额读取失败",
                            detail = "余额暂时没有读到，请重试，或打开官方网页版查看。",
                            needLogin = true
                        )
                    }
                )
                reader.start()
            }
            is CardRepository.Result.Error -> state = CardUiState.Failure(
                title = "玉兰卡余额读取失败",
                detail = result.message,
                needLogin = false
            )
        }
    }
    CardScreen(
        state = state,
        onBack = onBack,
        onRefresh = { refreshKey += 1 },
        onOpenWeb = {
            AuthManager.injectSession(context)
            openWebPage(context, ModuleCatalog.ECARD_HOME, "玉兰卡（网页版）", weishao = true)
        },
        onRecharge = {
            AuthManager.injectSession(context)
            openWebPage(
                context, ModuleCatalog.ECARD_HOME, "玉兰卡充值", weishao = true,
                thenUrl = ModuleCatalog.ECARD_RECHARGE, thenMatch = "openCardPayNew"
            )
        },
        onTransactions = {
            AuthManager.injectSession(context)
            openWebPage(
                context, ModuleCatalog.ECARD_HOME, "交易流水", weishao = true,
                thenUrl = ModuleCatalog.ECARD_TRANSACTIONS, thenMatch = "openQueryCardSelfTrade"
            )
        },
        onLogin = { navigator.openLogin() },
        onVirtualCard = {
            AuthManager.injectSession(context)
            openWebPage(
                context, ModuleCatalog.ECARD_HOME, "出示虚拟卡", weishao = true,
                thenUrl = ModuleCatalog.ECARD_VIRTUAL_CARD, thenMatch = "openVirtualcard"
            )
        }
    )
}

@Composable
fun NetworkHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    val campus by remember(context) { AppSettings.campusFlow(context) }.collectAsState()
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember {
        mutableStateOf<NetworkUiState>(
            NetworkRepository.cached(context, campus)?.let { NetworkUiState.Content(it, fromCache = true) }
                ?: NetworkUiState.Loading
        )
    }
    LaunchedEffect(refreshKey, campus) {
        NetworkRepository.cached(context, campus)?.let {
            state = NetworkUiState.Content(it, fromCache = true, refreshing = true)
        } ?: run {
            state = NetworkUiState.Loading
        }

        if (campus == Campus.PANJIN) {
            val result = PanjinLogin.fetch(context, webHostOrNull(context))
            when (result) {
                is NetworkRepository.Result.Ok -> {
                    NetworkRepository.cache(context, result.status)
                    state = NetworkUiState.Content(result.status)
                }

                is NetworkRepository.Result.NeedLogin -> {
                    val cache = NetworkRepository.cached(context, campus)
                    state = if (cache != null) {
                        NetworkUiState.Content(cache, fromCache = true, needLogin = true, notice = result.message)
                    } else {
                        NetworkUiState.Failure(result.message, needLogin = true)
                    }
                }

                is NetworkRepository.Result.Error -> {
                    val cache = NetworkRepository.cached(context, campus)
                    state = if (cache != null) {
                        NetworkUiState.Content(cache, fromCache = true, notice = result.message)
                    } else {
                        NetworkUiState.Failure(result.message)
                    }
                }
            }
            return@LaunchedEffect
        }

        val result = withContext(Dispatchers.Default) { NetworkRepository.load(context) }
        when (result) {
            is NetworkRepository.Result.Ok -> {
                val stable = NetworkRepository.stabilize(context, result.status)
                NetworkRepository.cache(context, stable)
                state = NetworkUiState.Content(stable, fromCache = stable !== result.status)
            }
            is NetworkRepository.Result.NeedLogin -> {
                NetworkRepository.cached(context, campus)?.let {
                    state = NetworkUiState.Content(it, fromCache = true, needLogin = true, notice = result.message)
                } ?: run {
                    state = NetworkUiState.Failure(result.message, needLogin = true)
                }
            }
            is NetworkRepository.Result.Error -> {
                NetworkRepository.cached(context, campus)?.let {
                    state = NetworkUiState.Content(it, fromCache = true, refreshing = true)
                } ?: run {
                    state = NetworkUiState.Loading
                }
                val reader = NetworkWebReader(
                    activity = webHostOrNull(context),
                    onResult = { status ->
                        val stable = NetworkRepository.stabilize(context, status)
                        NetworkRepository.cache(context, stable)
                        state = NetworkUiState.Content(stable, fromCache = false)
                    },
                    onFailure = { message ->
                        val cache = NetworkRepository.cached(context, campus)
                        state = if (cache != null) {
                            NetworkUiState.Content(cache, fromCache = true, notice = message)
                        } else {
                            NetworkUiState.Failure(message)
                        }
                    }
                )
                reader.start()
            }
        }
    }
    NetworkScreen(
        campus = campus,
        state = state,
        showNetPay = campus != Campus.PANJIN,
        onBack = onBack,
        onRefresh = { refreshKey += 1 },
        onLogin = { navigator.openLogin() },
        onOpenWeb = {
            AuthManager.injectSession(context)
            openWebPage(
                context,
                if (campus == Campus.PANJIN) ModuleCatalog.PANJIN_NETWORK_SELF else ModuleCatalog.NETWORK_SELF,
                "网络自助（网页版）",
                false
            )
        },
        onNetPay = {
            AuthManager.injectSession(context)
            openWebPage(
                context, ModuleCatalog.ECARD_HOME, "网费充值", weishao = true,
                thenUrl = ModuleCatalog.ECARD_NETPAY, thenMatch = "openNetPay"
            )
        }
    )
}

@Composable
fun AllServicesHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var force by remember { mutableStateOf(false) }
    var addedIds by remember { mutableStateOf(OfficialServiceStore.addedIds(context)) }
    var state by remember { mutableStateOf<AllServicesUiState>(AllServicesUiState.Loading) }
    LaunchedEffect(refreshKey) {
        state = AllServicesUiState.Loading
        SessionRefresher.ensureSkey(context)
        AuthManager.injectSession(context)
        state = when (val result = OfficialAppRepository.load(context, force)) {
            is OfficialAppResult.Ok -> {
                OfficialServiceBootstrap.seed(context, result.entries, markDone = !result.fromCache)
                addedIds = OfficialServiceStore.addedIds(context)
                AllServicesUiState.Content(
                    entries = result.entries,
                    fromCache = result.fromCache,
                    savedAt = result.savedAt
                )
            }
            is OfficialAppResult.Failure -> AllServicesUiState.Failure(
                message = result.message,
                needLogin = result.needLogin
            )
        }
    }
    AllServicesScreen(
        state = state,
        addedIds = addedIds,
        onBack = onBack,
        onRefresh = { force = true; refreshKey += 1 },
        onOpenEntry = { entry ->
            val raw = entry.url.trim()
            if (!raw.startsWith("http")) {
                toast(context, "这个原版服务没有提供网页地址，当前版本暂不支持打开。")
            } else {
                AuthManager.injectSession(context)
                val url = SportsPlatform.officialUrl(raw, entry.type, AuthManager.verify(context))
                Diagnostics.recordEntry(context, entry.name, entry.type, url, entry.openWith)
                openWebPage(context, url, entry.name, weishao = true)
            }
        },
        onAddEntry = { entry ->
            val raw = entry.url.trim()
            if (!raw.startsWith("http")) {
                toast(context, "这个原版服务没有提供网页地址，不能加入服务列表。")
            } else {
                val added = OfficialServiceStore.add(context, entry)
                addedIds = OfficialServiceStore.addedIds(context)
                toast(
                    context,
                    if (added) "已加入服务列表，可在首页的常用服务编辑里添加到首页。"
                    else "这个服务已经在服务列表里了。"
                )
            }
        },
        onRemoveEntry = { entry ->
            val id = OfficialServiceStore.idFor(entry)
            val removed = OfficialServiceStore.remove(context, id)
            if (removed) {
                HomeShortcutStore.save(context, HomeShortcutStore.load(context) - id)
                addedIds = OfficialServiceStore.addedIds(context)
            }
        },
        onLogin = { navigator.openLogin() }
    )
}

@Composable
fun VirtualCardHost(navigator: Navigator, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<VirtualCardUiState>(VirtualCardUiState.Loading) }
    LaunchedEffect(refreshKey) {
        state = VirtualCardUiState.Loading
        AuthManager.injectSession(context)
        when (val result = VirtualCardRepository.generate(context)) {
            is VirtualCardRepository.Result.Ok -> {
                val deadline = SystemClock.elapsedRealtime() +
                    VirtualCardRepository.QR_VALID_SECONDS * 1000L
                state = VirtualCardUiState.Ready(
                    card = result.card,
                    remainingSeconds = VirtualCardRepository.QR_VALID_SECONDS,
                    name = AuthManager.displayName(context),
                    studentNumber = AuthManager.studentNumber(context)
                )
                scope.launch {
                    while (isActive) {
                        val ready = state as? VirtualCardUiState.Ready ?: break
                        val remaining = ((deadline - SystemClock.elapsedRealtime()) / 1000L)
                            .coerceAtLeast(0L).toInt()
                        if (remaining != ready.remainingSeconds) {
                            state = ready.copy(remainingSeconds = remaining)
                        }
                        if (remaining <= 0) {
                            refreshKey += 1
                            break
                        }
                        delay(1000L)
                    }
                }
                scope.launch {
                    while (isActive) {
                        delay(5_000L)
                        if (state !is VirtualCardUiState.Ready) break
                        val paid = VirtualCardRepository.poll(context, result.card)
                        if (paid != null) {
                            state = VirtualCardUiState.Paid(paid.title, paid.description)
                            break
                        }
                    }
                }
            }
            is VirtualCardRepository.Result.NeedLogin ->
                state = VirtualCardUiState.NeedLogin(result.message)
            is VirtualCardRepository.Result.Error ->
                state = VirtualCardUiState.Failure(result.message)
        }
    }
    VirtualCardScreen(
        state = state,
        onBack = onBack,
        onRefresh = { refreshKey += 1 },
        onLogin = { navigator.openLogin() },
        onOpenWeb = {
            AuthManager.injectSession(context)
            openWebPage(context, ModuleCatalog.ECARD_HOME, "玉兰卡（网页版）", weishao = true)
        },
        onDismissPaid = { refreshKey += 1 }
    )
}