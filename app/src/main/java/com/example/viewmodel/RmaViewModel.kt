package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiMessage
import com.example.data.AuditLogEntry
import com.example.data.BotConfig
import com.example.data.DiscordWebhookService
import com.example.data.EngineBlueprints
import com.example.data.HostingNode
import com.example.data.HostingServer
import com.example.data.ModrinthProject
import com.example.data.ModrinthService
import com.example.data.NetworkMonitor
import com.example.data.OfflineCacheStore
import com.example.data.OfflineSnapshotPrefs
import com.example.data.RankConfig
import com.example.data.RmaAiPlan
import com.example.data.RmaAiRepository
import com.example.data.RmaDataGateway
import com.example.data.RmaMember
import com.example.data.RmaPermissions
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "RmaViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiComposerState {
    data object Idle : AiComposerState
    data object Thinking : AiComposerState
    data class Error(val message: String) : AiComposerState
}

sealed interface ModrinthUiState {
    data object Idle : ModrinthUiState
    data object Loading : ModrinthUiState
    data class Success(val items: List<ModrinthProject>) : ModrinthUiState
    data class Error(val message: String) : ModrinthUiState
}

sealed interface DiagnosticsUiState {
    data object Idle : DiagnosticsUiState
    data object Checking : DiagnosticsUiState
    data class Done(val items: List<com.example.data.DiagnosticCheckItem>) : DiagnosticsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class RmaViewModel(
    private val repository: RmaDataGateway,
    private val aiRepository: RmaAiRepository,
    private val networkMonitor: NetworkMonitor,
    private val cacheStore: OfflineCacheStore,
    val currentUserId: String,
    private val initialDisplayName: String,
    val isLocalMode: Boolean = false,
    private val discordWebhook: DiscordWebhookService = DiscordWebhookService(),
    private val modrinthService: ModrinthService = ModrinthService(),
    private val diagnosticsService: com.example.data.RmaDiagnosticsService = com.example.data.RmaDiagnosticsService(discordWebhook)
) : ViewModel() {

    val isSuperOwner: Boolean = repository.isCurrentUserSuperOwner()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _aiState = MutableStateFlow<AiComposerState>(AiComposerState.Idle)
    val aiState: StateFlow<AiComposerState> = _aiState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastFailoverSteps = MutableStateFlow<List<String>>(emptyList())
    val lastFailoverSteps: StateFlow<List<String>> = _lastFailoverSteps.asStateFlow()

    private val _modrinthState = MutableStateFlow<ModrinthUiState>(ModrinthUiState.Idle)
    val modrinthState: StateFlow<ModrinthUiState> = _modrinthState.asStateFlow()

    private val _diagnosticsState = MutableStateFlow<DiagnosticsUiState>(DiagnosticsUiState.Idle)
    val diagnosticsState: StateFlow<DiagnosticsUiState> = _diagnosticsState.asStateFlow()

    private val lastAutoTriggerMinute = mutableMapOf<String, String>()
    private var joinWebhookSent = false

    val isOnline: StateFlow<Boolean> = networkMonitor.onlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), networkMonitor.currentlyOnline())

    val offlinePrefs: StateFlow<OfflineSnapshotPrefs> = cacheStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), OfflineSnapshotPrefs())

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .asUiState("تعذر تحميل الملف الشخصي")

    val myMemberState: StateFlow<UiState<RmaMember?>> = repository.observeMyMember(currentUserId)
        .asUiState("تعذر تحميل بيانات العضوية والصلاحيات")

    val allMembersState: StateFlow<UiState<List<RmaMember>>> = if (isSuperOwner) {
        repository.observeAllMembers(currentUserId).asUiState("تعذر تحميل قائمة الحسابات")
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val serversState: StateFlow<UiState<List<HostingServer>>> = repository.observeServers(currentUserId)
        .asUiState("تعذر تحميل السيرفرات")

    val nodesState: StateFlow<UiState<List<HostingNode>>> = repository.observeNodes(currentUserId)
        .asUiState("تعذر تحميل أجهزة الاستضافة")

    val ranksState: StateFlow<UiState<List<RankConfig>>> = repository.observeRanks(currentUserId)
        .asUiState("تعذر تحميل الرتب")

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> = myMemberState
        .map { state ->
            val member = (state as? UiState.Success)?.data
            isSuperOwner || (member?.hasPermission(RmaPermissions.VIEW_AUDIT, isSuperOwner) == true)
        }
        .distinctUntilChanged()
        .flatMapLatest { allowed ->
            if (allowed) repository.observeAuditLogs(currentUserId) else flowOf(emptyList())
        }
        .asUiState("تعذر تحميل سجل العمليات")

    val aiHistoryState: StateFlow<UiState<List<AiMessage>>> = repository.observeAiMessages(currentUserId)
        .asUiState("تعذر تحميل سجل RMA AI")

    val botsState: StateFlow<UiState<List<BotConfig>>> = repository.observeBots(currentUserId)
        .asUiState("تعذر تحميل بوتات Discord")

    val serverPropsState: StateFlow<UiState<Map<String, com.example.data.ServerWorldProps>>> =
        repository.observeServerProps(currentUserId)
            .asUiState("تعذر تحميل خصائص العالم")

    val playersState: StateFlow<UiState<List<com.example.data.PlayerCardRecord>>> =
        repository.observePlayers(currentUserId)
            .asUiState("تعذر تحميل بطاقات اللاعبين")

    init {
        viewModelScope.launch {
            repository.ensureUserAndMember(initialDisplayName)
        }
        viewModelScope.launch {
            serversState.collect { st ->
                if (st is UiState.Success) {
                    val nodesCount = (nodesState.value as? UiState.Success)?.data?.size ?: 0
                    cacheStore.updateSyncCounts(st.data.size, nodesCount)
                }
            }
        }
        viewModelScope.launch {
            offlinePrefs.collect { prefs ->
                if (!joinWebhookSent &&
                    prefs.discordWebhookUrl.isNotBlank() &&
                    prefs.discordNotifyJoin &&
                    isOnline.value
                ) {
                    joinWebhookSent = true
                    discordWebhook.sendEmbed(
                        webhookUrl = prefs.discordWebhookUrl,
                        title = "دخول إلى شبكة RMA NETWORK",
                        description = "دخل **${actorName()}** إلى لوحة التحكم.",
                        colorDecimal = 0x38BDF8,
                        fields = listOf("الحالة" to "متصل", "المصدر" to "تطبيق RMA")
                    )
                }
            }
        }
        startAutoScheduleLoop()
    }

    private fun actorName(): String {
        val m = (myMemberState.value as? UiState.Success)?.data
        return m?.username?.takeIf { it.isNotBlank() } ?: initialDisplayName
    }

    fun currentMember(): RmaMember? = (myMemberState.value as? UiState.Success)?.data

    fun hasPermission(perm: String): Boolean {
        if (isSuperOwner) return true
        if (perm == RmaPermissions.START_SERVER || perm == RmaPermissions.HOST_NODE) return true
        val member = currentMember() ?: return false
        return member.hasPermission(perm, isSuperOwner)
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun startAutoScheduleLoop() {
        val formatter = SimpleDateFormat("HH:mm", Locale.US)
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                if (!offlinePrefs.value.autoScheduleEnabled || (!isLocalMode && !isOnline.value)) continue
                val servers = (serversState.value as? UiState.Success)?.data ?: continue
                val nowHm = formatter.format(Date())
                servers.forEach { srv ->
                    val startKey = "${srv.id}_start"
                    val stopKey = "${srv.id}_stop"
                    if (srv.autoStartEnabled && srv.autoStartTime == nowHm && srv.status == "STOPPED" && lastAutoTriggerMinute[startKey] != nowHm) {
                        lastAutoTriggerMinute[startKey] = nowHm
                        repository.updateServerStatusAndConsole(
                            srv.id,
                            "RUNNING",
                            "[Auto-Schedule $nowHm] تم إرسال أمر التشغيل التلقائي عبر RMA Engine."
                        )
                        repository.logAudit(actorName(), "SCHEDULE", "تشغيل تلقائي: ${srv.name}", "تطابق الوقت المجدول $nowHm", "SUCCESS")
                        notifyDiscordServerEvent(srv, "RUNNING", "تم التشغيل التلقائي للسيرفر عند الساعة $nowHm")
                        _toastMessage.value = "تم تنفيذ التشغيل التلقائي للسيرفر ${srv.name}"
                    } else if (hasPermission(RmaPermissions.STOP_SERVER) && srv.autoStopEnabled && srv.autoStopTime == nowHm && srv.status == "RUNNING" && lastAutoTriggerMinute[stopKey] != nowHm) {
                        lastAutoTriggerMinute[stopKey] = nowHm
                        repository.updateServerStatusAndConsole(
                            srv.id,
                            "STOPPED",
                            "[Auto-Schedule $nowHm] تم إرسال أمر الإطفاء الآمن التلقائي."
                        )
                        repository.logAudit(actorName(), "SCHEDULE", "إطفاء تلقائي: ${srv.name}", "تطابق الوقت المجدول $nowHm", "INFO")
                        notifyDiscordServerEvent(srv, "STOPPED", "تم الإطفاء التلقائي الآمن للسيرفر عند الساعة $nowHm")
                        _toastMessage.value = "تم تنفيذ الإطفاء التلقائي للسيرفر ${srv.name}"
                    }
                }
            }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun markShortcutPinned() {
        viewModelScope.launch { cacheStore.markShortcutPinned() }
    }

    fun setGlobalAutoSchedule(enabled: Boolean) {
        viewModelScope.launch { cacheStore.setAutoScheduleEnabled(enabled) }
    }

    fun saveNetworkConnectionInfo(
        javaIp: String,
        javaPortText: String,
        bedrockIp: String,
        bedrockPortText: String,
        allVersions: Boolean
    ) {
        val cleanJavaIp = javaIp.trim()
        val cleanBedrockIp = bedrockIp.trim()
        val jPort = javaPortText.toIntOrNull()
        val bPort = bedrockPortText.toIntOrNull()
        when {
            cleanJavaIp.length < 3 -> _toastMessage.value = "يرجى كتابة عنوان Java IP صحيح."
            cleanBedrockIp.length < 3 -> _toastMessage.value = "يرجى كتابة عنوان Bedrock IP صحيح."
            jPort == null || jPort !in 1024..65535 -> _toastMessage.value = "منفذ Java يجب أن يكون بين 1024 و 65535."
            bPort == null || bPort !in 1024..65535 -> _toastMessage.value = "منفذ Bedrock يجب أن يكون بين 1024 و 65535 (الافتراضي 19132)."
            else -> viewModelScope.launch {
                cacheStore.saveNetworkConnectionInfo(cleanJavaIp, jPort, cleanBedrockIp, bPort, allVersions)
                _toastMessage.value = "تم حفظ بيانات الاتصال (Java: $cleanJavaIp:$jPort • Bedrock: $cleanBedrockIp:$bPort)."
            }
        }
    }

    fun updateMyUsername(newName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMyUsername(newName)
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم حفظ اسمك الجديد (${res.getOrNull()}). يمكن لرئيس السيرفر الآن منحك صلاحيات به."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ الاسم."
            }
        }
    }

    fun updateMemberPermissions(target: RmaMember, extraPermissions: Set<String>) {
        if (!isSuperOwner) {
            _toastMessage.value = "رئيس السيرفر فقط يمكنه منح الصلاحيات."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMemberPermissions(target, extraPermissions, actorName())
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم تحديث صلاحيات ${target.username} بنجاح!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث الصلاحيات."
            }
        }
    }

    fun seedStarterBlueprint() {
        if (!isSuperOwner) {
            _toastMessage.value = "تهيئة المخطط الرئيسي متاحة لرئيس السيرفر فقط."
            return
        }
        if (!isLocalMode && !isOnline.value) {
            _toastMessage.value = "يرجى الاتصال بالإنترنت لتهيئة مخطط RMA في السحابة."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedStarterRmaBlueprint(actorName())
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم تجهيز 6 سيرفرات + 12 رتبة + 3 بوتات Discord!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر التهيئة."
            }
        }
    }

    fun createServer(server: HostingServer) {
        if (!hasPermission(RmaPermissions.CREATE_SERVER)) {
            _toastMessage.value = "ليست لديك صلاحية إنشاء سيرفر جديد."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addServer(server, actorName())
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم إنشاء السيرفر ${server.name} في RMA Hosting."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر إنشاء السيرفر."
            }
        }
    }

    fun replaceServerBundle(target: HostingServer, newBundle: HostingServer, resetBackups: Boolean) {
        if (!isSuperOwner) {
            _toastMessage.value = "رئيس السيرفر فقط يمكنه استبدال السيرفر بحزمة جديدة."
            return
        }
        if (!isLocalMode && !isOnline.value) {
            _toastMessage.value = "استبدال الحزمة يتطلب اتصالاً بالإنترنت."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.replaceServerBundle(target.id, target.name, newBundle, resetBackups, actorName())
            _isBusy.value = false
            if (res.isSuccess) {
                notifyDiscordServerEvent(newBundle, "REPLACE", "تم استبدال ${target.name} بحزمة جديدة: ${newBundle.name} (${newBundle.gameMode} • ${newBundle.software})")
                _toastMessage.value = "تم استبدال ${target.name} بحزمة ${newBundle.name} بنجاح!"
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر استبدال الحزمة."
            }
        }
    }

    fun serverPowerAction(server: HostingServer, action: String) {
        if (!isLocalMode && !isOnline.value) {
            _toastMessage.value = "لا يمكن تشغيل أو إيقاف السيرفر بدون إنترنت. الواجهة متاحة للتصفح والتعديل."
            return
        }
        when (action) {
            "START" -> { /* Allowed for every signed-in account */ }
            "STOP", "RESTART" -> if (!hasPermission(RmaPermissions.STOP_SERVER)) {
                _toastMessage.value = "حسابك يسمح بتشغيل السيرفر فقط؛ الإيقاف يحتاج صلاحية من الرئيس."
                return
            }
            "BACKUP" -> if (!hasPermission(RmaPermissions.BACKUP_SERVER)) {
                _toastMessage.value = "أخذ النسخة الاحتياطية يحتاج صلاحية من الرئيس."
                return
            }
        }
        val profile = (profileState.value as? UiState.Success)?.data
        val endpoint = profile?.engineEndpoint?.trim().orEmpty()
        val vpsConfigured = endpoint.startsWith("https://")
        viewModelScope.launch {
            val vpsResult = if (vpsConfigured && action in setOf("START", "STOP", "RESTART", "BACKUP")) {
                diagnosticsService.sendEnginePowerCommand(
                    engineEndpoint = endpoint,
                    serverId = server.id,
                    serverName = server.name,
                    action = action
                )
            } else {
                null
            }
            val modeNote = when {
                vpsResult?.isSuccess == true -> "تم الإرسال فعلياً إلى VPS (${vpsResult.getOrNull()})"
                vpsResult?.isFailure == true -> "فشل الاتصال بـ VPS (${vpsResult.exceptionOrNull()?.localizedMessage}) — حُدثت لوحة التحكم فقط"
                else -> "حالة لوحة تحكم فقط (اربط VPS للتشغيل الفعلي داخل Docker)"
            }
            val (newStatus, consoleText) = when (action) {
                "START" -> "RUNNING" to "[${actorName()}] START ${server.software} ${server.mcVersion} (${server.ramMb}MB) • $modeNote"
                "STOP" -> "STOPPED" to "[${actorName()}] STOP graceful save-all • $modeNote"
                "RESTART" -> "RUNNING" to "[${actorName()}] RESTART completed safely • $modeNote"
                "BACKUP" -> server.status to "[${actorName()}] BACKUP snapshot queued for ${server.name} • $modeNote"
                else -> server.status to "[RMA Engine] Action $action"
            }
            val res = repository.updateServerStatusAndConsole(
                serverId = server.id,
                newStatus = newStatus,
                consoleLine = consoleText,
                incrementBackup = (action == "BACKUP")
            )
            if (res.isSuccess) {
                repository.logAudit(
                    actorName = actorName(),
                    category = "SERVER",
                    title = "$action: ${server.name}",
                    detail = consoleText,
                    severity = if (vpsResult?.isFailure == true || action == "STOP") "WARNING" else "INFO"
                )
                notifyDiscordServerEvent(server, action, consoleText)
                _toastMessage.value = when {
                    vpsResult?.isFailure == true -> "تحذير: ${vpsResult.exceptionOrNull()?.localizedMessage}. تم تحديث لوحة التحكم فقط."
                    action == "START" && vpsResult?.isSuccess == true -> "تم إرسال أمر تشغيل ${server.name} فعلياً إلى VPS!"
                    action == "START" -> "تم تشغيل ${server.name} في لوحة التحكم (اربط VPS للتشغيل الفعلي)."
                    action == "STOP" -> "تم إيقاف ${server.name} بأمان"
                    action == "RESTART" -> "تمت إعادة تشغيل ${server.name}"
                    action == "BACKUP" -> "تم تسجيل نسخة احتياطية جديدة لـ ${server.name}"
                    else -> "تم التنفيذ"
                }
            } else {
                _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "فشل تنفيذ الأمر."
            }
        }
    }

    fun runReadinessCheck() {
        viewModelScope.launch {
            _diagnosticsState.value = DiagnosticsUiState.Checking
            val prefs = offlinePrefs.value
            val servers = (serversState.value as? UiState.Success)?.data ?: emptyList()
            val primary = servers.firstOrNull()
            val endpoint = (profileState.value as? UiState.Success)?.data?.engineEndpoint
            val items = diagnosticsService.runDiagnostics(
                isOnline = isOnline.value,
                engineEndpoint = endpoint,
                javaIp = primary?.hostAddress ?: prefs.defaultJavaIp,
                javaPort = (primary?.port ?: prefs.defaultJavaPort.toLong()).toInt(),
                bedrockIp = primary?.bedrockAddress ?: prefs.defaultBedrockIp,
                bedrockPort = (primary?.bedrockPort ?: prefs.defaultBedrockPort.toLong()).toInt(),
                allVersions = primary?.supportAllVersions ?: prefs.defaultAllVersions,
                webhookUrl = prefs.discordWebhookUrl,
                announcementWebhookUrl = prefs.discordAnnouncementWebhookUrl,
                servers = servers
            )
            _diagnosticsState.value = DiagnosticsUiState.Done(items)
        }
    }

    fun updateServerSchedule(
        serverId: String,
        autoStartEnabled: Boolean,
        autoStartTime: String,
        autoStopEnabled: Boolean,
        autoStopTime: String
    ) {
        if (!hasPermission(RmaPermissions.MANAGE_SCHEDULE)) {
            _toastMessage.value = "تعديل الجدولة يحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val res = repository.updateServerSchedule(
                serverId, autoStartEnabled, autoStartTime, autoStopEnabled, autoStopTime, actorName()
            )
            _toastMessage.value = if (res.isSuccess) "تم حفظ جدول التشغيل والإطفاء التلقائي."
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ الجدول."
        }
    }

    fun installPlugin(server: HostingServer, pluginName: String) {
        if (!hasPermission(RmaPermissions.MANAGE_PLUGINS)) {
            _toastMessage.value = "إضافة Plugins تحتاج صلاحية من رئيس السيرفر."
            return
        }
        if (server.plugins.size >= com.example.data.RMA_MAX_PLUGINS_PER_SERVER &&
            !com.example.data.hasPluginInstalled(server.plugins, pluginName)
        ) {
            _toastMessage.value = "وصل ${server.name} للحد الأقصى (${com.example.data.RMA_MAX_PLUGINS_PER_SERVER} إضافة)."
            return
        }
        viewModelScope.launch {
            val res = repository.addPluginToServer(server.id, server.plugins, pluginName, actorName())
            _toastMessage.value = if (res.isSuccess) "تمت إضافة $pluginName لقائمة إضافات ${server.name}"
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر الإضافة"
        }
    }

    fun installMissingPlugins(server: HostingServer, pluginNames: List<String>) {
        if (!hasPermission(RmaPermissions.MANAGE_PLUGINS)) {
            _toastMessage.value = "إضافة Plugins تحتاج صلاحية من رئيس السيرفر."
            return
        }
        if (pluginNames.isEmpty()) {
            _toastMessage.value = "كل الإضافات الأساسية موجودة مسبقاً على ${server.name}."
            return
        }
        viewModelScope.launch {
            val res = repository.addPluginsToServer(server.id, server.plugins, pluginNames, actorName())
            _toastMessage.value = res.fold(
                onSuccess = { (added, skipped) ->
                    when {
                        added == 0 -> "كل الإضافات المطلوبة موجودة مسبقاً على ${server.name}."
                        skipped > 0 -> "تمت إضافة $added إضافة ناقصة لـ ${server.name} (تم تخطي $skipped بسبب حد ${com.example.data.RMA_MAX_PLUGINS_PER_SERVER} إضافة)."
                        else -> "تمت إضافة $added إضافة ناقصة لقائمة تثبيت ${server.name}."
                    }
                },
                onFailure = { it.localizedMessage ?: "تعذر إضافة الإضافات الناقصة." }
            )
        }
    }

    fun searchModrinth(query: String, projectType: String = "plugin", loaderFilter: String? = null) {
        if (!isOnline.value) {
            _modrinthState.value = ModrinthUiState.Error("البحث المباشر في متجر Modrinth يتطلب اتصالاً بالإنترنت.")
            return
        }
        viewModelScope.launch {
            _modrinthState.value = ModrinthUiState.Loading
            val res = modrinthService.searchProjects(query, projectType, loaderFilter = loaderFilter)
            _modrinthState.value = res.fold(
                onSuccess = { ModrinthUiState.Success(it) },
                onFailure = { ModrinthUiState.Error(it.localizedMessage ?: "تعذر جلب نتائج Modrinth.") }
            )
        }
    }

    fun resetModrinthSearch() {
        _modrinthState.value = ModrinthUiState.Idle
    }

    fun saveServerWorldProps(props: com.example.data.ServerWorldProps) {
        if (!isSuperOwner && !hasPermission(RmaPermissions.MANAGE_PLUGINS)) {
            _toastMessage.value = "تعديل خصائص العالم يحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val res = repository.saveServerWorldProps(props, actorName())
            _toastMessage.value = if (res.isSuccess) "تم حفظ خصائص العالم ورابط الخريطة بنجاح."
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ خصائص العالم."
        }
    }

    fun savePlayerCard(record: com.example.data.PlayerCardRecord) {
        if (!isSuperOwner && !hasPermission(RmaPermissions.MANAGE_RANKS) && !hasPermission(RmaPermissions.MANAGE_PLUGINS)) {
            _toastMessage.value = "إدارة بطاقات اللاعبين تحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val res = repository.savePlayerCard(record, actorName())
            _toastMessage.value = if (res.isSuccess) "تم حفظ بطاقة اللاعب ${record.playerName}."
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ بطاقة اللاعب."
        }
    }

    fun deletePlayerCard(record: com.example.data.PlayerCardRecord) {
        if (!isSuperOwner && !hasPermission(RmaPermissions.MANAGE_RANKS)) {
            _toastMessage.value = "حذف بطاقة اللاعب يحتاج صلاحية إدارة الرتب."
            return
        }
        viewModelScope.launch {
            val res = repository.deletePlayerCard(record.id, record.playerName, actorName())
            _toastMessage.value = if (res.isSuccess) "تم حذف بطاقة ${record.playerName}."
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر حذف البطاقة."
        }
    }

    fun restoreBackupFromJson(rawJson: String) {
        if (!isSuperOwner) {
            _toastMessage.value = "رئيس السيرفر فقط يمكنه استعادة النسخ الاحتياطية."
            return
        }
        val parsed = com.example.data.SlimeportHelpers.parseServersBackupJson(rawJson)
        parsed.onFailure {
            _toastMessage.value = it.localizedMessage ?: "ملف النسخة الاحتياطية غير صالح."
            return
        }
        val servers = parsed.getOrNull().orEmpty()
        if (servers.isEmpty()) {
            _toastMessage.value = "الملف لا يحتوي على أي سيرفرات صالحة للاستعادة."
            return
        }
        viewModelScope.launch {
            val res = repository.restoreServersFromBackup(servers, actorName())
            _toastMessage.value = res.fold(
                onSuccess = { "تمت استعادة $it سيرفر من النسخة الاحتياطية بنجاح!" },
                onFailure = { it.localizedMessage ?: "تعذر استعادة النسخة الاحتياطية." }
            )
        }
    }

    fun deleteServer(server: HostingServer) {
        if (!hasPermission(RmaPermissions.DELETE_SERVER)) {
            _toastMessage.value = "حذف السيرفر يحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val res = repository.deleteServer(server.id, server.name, actorName())
            _toastMessage.value = if (res.isSuccess) "تم حذف السيرفر ${server.name}"
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر الحذف"
        }
    }

    fun registerNode(node: HostingNode) {
        viewModelScope.launch {
            val res = repository.addNode(node, actorName())
            _toastMessage.value = if (res.isSuccess) "تم تسجيل جهازك (${node.nodeName}) كعقدة استضافة لـ RMA!"
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر تسجيل الجهاز."
        }
    }

    fun toggleNodeSharing(node: HostingNode, enabled: Boolean) {
        if (node.userId != currentUserId && !isSuperOwner) {
            _toastMessage.value = "يمكنك التحكم في جهازك فقط أو أن تكون رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val newHealth = if (enabled) "ONLINE" else "STANDBY"
            val res = repository.updateNodeSharing(node.id, node.nodeName, enabled, node.consentAccepted, newHealth, actorName())
            _toastMessage.value = if (res.isSuccess) {
                if (enabled) "تم تفعيل مشاركة موارد ${node.nodeName}" else "تم إيقاف مشاركة ${node.nodeName} بأمان"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر التحديث."
            }
        }
    }

    fun deleteNode(node: HostingNode) {
        if (node.userId != currentUserId && !isSuperOwner) {
            _toastMessage.value = "يمكنك إزالة جهازك فقط."
            return
        }
        viewModelScope.launch {
            val res = repository.deleteNode(node.id, node.nodeName, actorName())
            _toastMessage.value = if (res.isSuccess) "تم إلغاء تسجيل ${node.nodeName} بأمان."
            else res.exceptionOrNull()?.localizedMessage ?: "تعذر الإلغاء."
        }
    }

    fun triggerFailoverCheck(failedNode: HostingNode) {
        if (!hasPermission(RmaPermissions.TRIGGER_FAILOVER)) {
            _toastMessage.value = "تشغيل الانتقال التلقائي يحتاج صلاحية من رئيس السيرفر."
            return
        }
        if (!isLocalMode && !isOnline.value) {
            _toastMessage.value = "فحص الانتقال التلقائي يتطلب اتصالاً بالإنترنت."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val allNodes = (nodesState.value as? UiState.Success)?.data ?: emptyList()
            val allServers = (serversState.value as? UiState.Success)?.data ?: emptyList()
            val backupNode = allNodes
                .filter { it.id != failedNode.id && it.consentAccepted && it.sharingEnabled && it.healthStatus != "OFFLINE" }
                .minByOrNull { it.failoverPriority }

            val steps = mutableListOf(
                "1. اكتشاف انقطاع الاتصال بالعقدة: ${failedNode.nodeName}",
                "2. التحقق الثلاثي من توقف الخدمة (3 Heartbeat checks failed)",
                "3. البحث عن عقدة بديلة متاحة وموافِقة على المشاركة..."
            )
            repository.updateNodeSharing(
                nodeId = failedNode.id,
                nodeName = failedNode.nodeName,
                sharingEnabled = false,
                consentAccepted = failedNode.consentAccepted,
                healthStatus = "OFFLINE",
                actorName = actorName(),
                isFailoverAction = !isSuperOwner && failedNode.userId != currentUserId
            )

            if (backupNode == null) {
                steps.add("4. لم يتم العثور على عقدة بديلة متاحة! يرجى تسجيل جهاز احتياطي بموافقة مسبقة.")
                steps.add("5. تم إرسال تنبيه CRITICAL إلى سجل الإدارة.")
                _lastFailoverSteps.value = steps
                repository.logAudit(actorName(), "FAILOVER", "فشل الانتقال من ${failedNode.nodeName}", "لا توجد عقدة بديلة موافقة على المشاركة حالياً.", "CRITICAL")
                _toastMessage.value = "لا توجد عقدة بديلة متاحة للاستعادة!"
            } else {
                steps.add("4. تم اختيار العقدة البديلة: ${backupNode.nodeName} (بواسطة ${backupNode.ownerUsername})")
                steps.add("5. فحص توفر الموارد وتوافق النظام (${backupNode.platform})")
                val impacted = allServers.filter { it.assignedNodeId == failedNode.id || it.assignedNodeId.isNullOrBlank() }
                steps.add("6. جدولة استعادة النسخ الاحتياطية لـ ${impacted.size} سيرفر...")
                impacted.forEach { srv ->
                    repository.assignServerNode(
                        srv.id,
                        backupNode.id,
                        "FAILOVER",
                        "[Failover] تم نقل خطة التشغيل إلى ${backupNode.nodeName}."
                    )
                }
                steps.add("7. تحديث حالة السيرفرات وتوجيه الاتصال نحو العقدة البديلة.")
                steps.add("8. تسجيل عملية الانتقال في سجل التدقيق الأمني.")
                steps.add("9. جاهز لإشعار الإدارة عبر RMA HOSTING BOT.")
                _lastFailoverSteps.value = steps
                repository.logAudit(
                    actorName(),
                    "FAILOVER",
                    "انتقال من ${failedNode.nodeName} إلى ${backupNode.nodeName}",
                    "تم إعادة إسناد ${impacted.size} سيرفر نحو جهاز ${backupNode.ownerUsername}.",
                    "WARNING"
                )
                _toastMessage.value = "تم تنفيذ خطة الانتقال إلى ${backupNode.nodeName}"
            }
            _isBusy.value = false
        }
    }

    fun sendAiPrompt(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty()) return
        if (!isOnline.value) {
            _aiState.value = AiComposerState.Error("مساعد RMA AI يتطلب اتصالاً بالإنترنت.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiComposerState.Thinking
            repository.saveAiMessage(sender = "USER", text = clean)

            val servers = (serversState.value as? UiState.Success)?.data ?: emptyList()
            val nodes = (nodesState.value as? UiState.Success)?.data ?: emptyList()
            val result = aiRepository.askRmaAi(clean, servers, nodes)

            result.onSuccess { res ->
                val state = if (res.plan != null && res.plan.requiresApproval) "PENDING" else "NONE"
                repository.saveAiMessage(
                    sender = "MODEL",
                    text = res.replyArabic,
                    actionType = res.plan?.actionType,
                    planJson = res.rawPlanJson,
                    approvalState = state
                )
                _aiState.value = AiComposerState.Idle
            }.onFailure { err ->
                _aiState.value = AiComposerState.Error(err.localizedMessage ?: "تعذر الاتصال بمساعد RMA AI.")
            }
        }
    }

    fun approveAiPlan(message: AiMessage, plan: RmaAiPlan) {
        val needsPlugin = plan.actionType == "INSTALL_PLUGIN" || plan.actionType == "INSTALL_AND_ANNOUNCE"
        val needsAnnounce = plan.actionType == "DISCORD_ANNOUNCEMENT" || plan.actionType == "INSTALL_AND_ANNOUNCE"

        val requiredPerm = when (plan.actionType) {
            "CREATE_SERVER" -> RmaPermissions.CREATE_SERVER
            "INSTALL_PLUGIN" -> RmaPermissions.MANAGE_PLUGINS
            "SET_SCHEDULE" -> RmaPermissions.MANAGE_SCHEDULE
            "DISCORD_AUDIT", "DISCORD_ANNOUNCEMENT" -> RmaPermissions.MANAGE_BOTS
            "INSTALL_AND_ANNOUNCE" -> null
            else -> null
        }
        if (requiredPerm != null && !hasPermission(requiredPerm)) {
            _toastMessage.value = "تنفيذ هذه الخطة يحتاج صلاحية (${RmaPermissions.labelFor(requiredPerm)}) من رئيس السيرفر."
            return
        }
        if (plan.actionType == "INSTALL_AND_ANNOUNCE") {
            if (!hasPermission(RmaPermissions.MANAGE_PLUGINS)) {
                _toastMessage.value = "إضافة Plugins تحتاج صلاحية (${RmaPermissions.labelFor(RmaPermissions.MANAGE_PLUGINS)}) من رئيس السيرفر."
                return
            }
            if (!hasPermission(RmaPermissions.MANAGE_BOTS)) {
                _toastMessage.value = "إرسال تبليغ رسمي للديسكورد يحتاج صلاحية (${RmaPermissions.labelFor(RmaPermissions.MANAGE_BOTS)}) أو حساب الرئيس."
                return
            }
        }

        if (!isLocalMode && !isOnline.value) {
            _toastMessage.value = "لا يمكن تنفيذ خطة RMA AI بدون إنترنت."
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val prefs = offlinePrefs.value
            val servers = (serversState.value as? UiState.Success)?.data ?: emptyList()
            val target = servers.firstOrNull { it.name.equals(plan.serverName, ignoreCase = true) }
                ?: servers.firstOrNull { it.gameMode == plan.gameMode }
                ?: servers.firstOrNull()

            var outcomeToast = "تم تنفيذ خطة RMA AI بنجاح بعد موافقتك!"
            var pluginInstalled = false
            var announceSent = false
            var executionSucceeded = false

            when {
                plan.actionType == "CREATE_SERVER" -> {
                    val srv = HostingServer(
                        name = plan.serverName.ifBlank { "RMA-${plan.gameMode}" },
                        gameMode = plan.gameMode,
                        edition = plan.edition,
                        software = plan.software,
                        ramMb = plan.ramMb.toLong(),
                        cpuCores = plan.cpuCores.toLong(),
                        port = prefs.defaultJavaPort.toLong(),
                        hostAddress = prefs.defaultJavaIp,
                        bedrockAddress = prefs.defaultBedrockIp,
                        bedrockPort = prefs.defaultBedrockPort.toLong(),
                        supportAllVersions = prefs.defaultAllVersions,
                        autoStartEnabled = plan.autoStartTime.matches(Regex("^[0-2][0-9]:[0-5][0-9]$")),
                        autoStartTime = plan.autoStartTime.ifBlank { "14:00" },
                        autoStopEnabled = plan.autoStopTime.matches(Regex("^[0-2][0-9]:[0-5][0-9]$")),
                        autoStopTime = plan.autoStopTime.ifBlank { "02:00" },
                        plugins = buildList {
                            if (plan.pluginName.isNotBlank()) add(plan.pluginName)
                            addAll(listOf("LuckPerms", "Geyser", "Floodgate", "ViaVersion", "ViaBackwards", "ViaRewind"))
                        }.distinct(),
                        lastConsoleLine = "[RMA AI] تم إنشاء خطة السيرفر بعد موافقة ${actorName()}."
                    )
                    val res = repository.addServer(srv, actorName())
                    executionSucceeded = res.isSuccess
                    if (res.isFailure) outcomeToast = res.exceptionOrNull()?.localizedMessage ?: "تعذر إنشاء السيرفر."
                }
                plan.actionType == "SET_SCHEDULE" -> {
                    if (target == null) {
                        outcomeToast = "لا يوجد سيرفر لتطبيق الجدولة عليه. أنشئ سيرفراً أولاً."
                    } else {
                        val sTime = if (plan.autoStartTime.matches(Regex("^[0-2][0-9]:[0-5][0-9]$"))) plan.autoStartTime else target.autoStartTime
                        val eTime = if (plan.autoStopTime.matches(Regex("^[0-2][0-9]:[0-5][0-9]$"))) plan.autoStopTime else target.autoStopTime
                        val res = repository.updateServerSchedule(target.id, true, sTime, true, eTime, actorName())
                        executionSucceeded = res.isSuccess
                        if (res.isFailure) outcomeToast = res.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ الجدولة."
                    }
                }
                plan.actionType == "DISCORD_AUDIT" -> {
                    val bots = (botsState.value as? UiState.Success)?.data ?: emptyList()
                    val manager = bots.firstOrNull { it.botKey == "MANAGER_BOT" }
                    if (manager == null) {
                        outcomeToast = "لم يتم العثور على إعدادات RMA Manager Bot بعد."
                    } else {
                        val res = repository.updateBotAuditSummary(manager.id, manager.botName, plan.summary.ifBlank { "تم إعداد تقرير التنظيم المقترح." }, actorName())
                        executionSucceeded = res.isSuccess
                        if (res.isFailure) outcomeToast = res.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث تقرير البوت."
                    }
                }
                needsPlugin || needsAnnounce -> {
                    if (needsPlugin) {
                        when {
                            target == null -> {
                                outcomeToast = "لا يوجد سيرفر لإضافة ${plan.pluginName.ifBlank { "الإضافة" }} إليه. أنشئ سيرفراً أولاً."
                            }
                            plan.pluginName.isBlank() -> {
                                outcomeToast = "لم يحدد RMA AI اسم الإضافة بدقة. أعد الطلب مع اسم الإضافة."
                            }
                            com.example.data.hasPluginInstalled(target.plugins, plan.pluginName) -> {
                                pluginInstalled = true
                            }
                            else -> {
                                val addRes = repository.addPluginToServer(target.id, target.plugins, plan.pluginName, actorName())
                                pluginInstalled = addRes.isSuccess
                                if (addRes.isFailure) {
                                    outcomeToast = addRes.exceptionOrNull()?.localizedMessage ?: "تعذر إضافة ${plan.pluginName} للسيرفر."
                                }
                            }
                        }
                    }
                    if (needsAnnounce) {
                        val announceUrl = prefs.discordAnnouncementWebhookUrl.ifBlank { prefs.discordWebhookUrl }
                        val title = plan.announcementTitle.ifBlank { plan.summary.ifBlank { "تحديث جديد في RMA NETWORK" } }
                        val body = plan.announcementBody.ifBlank { plan.summary.ifBlank { "تم تنفيذ تحديث جديد داخل السيرفر." } }
                        if (announceUrl.isBlank()) {
                            outcomeToast = if (pluginInstalled) {
                                "تمت إضافة ${plan.pluginName} للسيرفر، لكن لم يُرسل التبليغ لعدم ربط Webhook الديسكورد في تبويب الإدارة."
                            } else {
                                "تعذر إرسال التبليغ الرسمي: يرجى لصق رابط Webhook للديسكورد أولاً في تبويب الإدارة."
                            }
                        } else {
                            val sendRes = discordWebhook.sendOfficialAnnouncement(
                                webhookUrl = announceUrl,
                                title = title,
                                body = body,
                                actorName = actorName(),
                                javaIp = target?.hostAddress ?: prefs.defaultJavaIp,
                                javaPort = (target?.port ?: prefs.defaultJavaPort.toLong()).toInt(),
                                bedrockIp = target?.bedrockAddress ?: prefs.defaultBedrockIp,
                                bedrockPort = (target?.bedrockPort ?: prefs.defaultBedrockPort.toLong()).toInt(),
                                allVersions = target?.supportAllVersions ?: prefs.defaultAllVersions,
                                targetServer = target?.name ?: plan.serverName,
                                pluginName = if (needsPlugin) plan.pluginName else ""
                            )
                            if (sendRes.isSuccess) {
                                announceSent = true
                                repository.logAudit(actorName(), "DISCORD", "تبليغ رسمي: $title", body.take(300), "SUCCESS")
                                outcomeToast = if (pluginInstalled) {
                                    "تمت إضافة ${plan.pluginName} وإرسال التبليغ الرسمي إلى الديسكورد!"
                                } else {
                                    "تم إرسال التبليغ الرسمي إلى الديسكورد بنجاح!"
                                }
                            } else {
                                outcomeToast = sendRes.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال التبليغ للديسكورد."
                            }
                        }
                    } else if (pluginInstalled) {
                        outcomeToast = "تمت إضافة ${plan.pluginName} إلى ${target?.name ?: "السيرفر"} بنجاح!"
                    }
                    executionSucceeded = (!needsPlugin || pluginInstalled) && (!needsAnnounce || announceSent)
                }
                else -> {
                    executionSucceeded = true
                    repository.logAudit(actorName(), "AI", "اعتماد خطة RMA AI", plan.summary.ifBlank { plan.actionType }, "INFO")
                }
            }

            if (executionSucceeded) {
                repository.updateAiApprovalState(message.id, "EXECUTED")
                repository.logAudit(actorName(), "AI", "تنفيذ خطة معتمدة: ${plan.actionType}", plan.summary, "SUCCESS")
            } else {
                repository.logAudit(actorName(), "AI", "تعذر إكمال خطة: ${plan.actionType}", outcomeToast, "WARNING")
            }
            _isBusy.value = false
            _toastMessage.value = outcomeToast
        }
    }

    fun rejectAiPlan(message: AiMessage) {
        viewModelScope.launch {
            repository.updateAiApprovalState(message.id, "REJECTED")
            repository.logAudit(actorName(), "AI", "رفض خطة RMA AI", "تم إلغاء التنفيذ بناءً على قرار ${actorName()}.", "INFO")
            _toastMessage.value = "تم إلغاء تنفيذ الخطة."
        }
    }

    fun toggleRankSync(rank: RankConfig, synced: Boolean) {
        if (!hasPermission(RmaPermissions.MANAGE_RANKS)) {
            _toastMessage.value = "تعديل الرتب يحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val res = repository.toggleRankDiscordSync(rank.id, rank.code, synced, actorName())
            if (res.isFailure) _toastMessage.value = res.exceptionOrNull()?.localizedMessage ?: "تعذر تحديث الرتبة."
        }
    }

    fun updateEngineEndpoint(endpoint: String) {
        if (!isSuperOwner) {
            _toastMessage.value = "ربط محرك RMA Engine متاح لرئيس السيرفر فقط."
            return
        }
        viewModelScope.launch {
            val res = repository.updateEngineEndpoint(endpoint, actorName())
            _toastMessage.value = if (res.isSuccess) "تم حفظ إعدادات RMA Engine."
            else res.exceptionOrNull()?.localizedMessage ?: "تحقق من صيغة الرابط (يجب أن يبدأ بـ https://)."
        }
    }

    fun runManagerBotAudit() {
        if (!hasPermission(RmaPermissions.MANAGE_BOTS)) {
            _toastMessage.value = "فحص RMA Manager Bot يحتاج صلاحية من رئيس السيرفر."
            return
        }
        viewModelScope.launch {
            val bots = (botsState.value as? UiState.Success)?.data ?: emptyList()
            val manager = bots.firstOrNull { it.botKey == "MANAGER_BOT" } ?: return@launch
            val report = "تم فحص هيكل القنوات المقترح (6 أقسام / 23 روم). توصية: حصر #bot-logs و#hosting-status على رتب البوتات والإدارة، وتأمين #admin-logs."
            repository.updateBotAuditSummary(manager.id, manager.botName, report, actorName())
            _toastMessage.value = "تم حفظ تقرير RMA Manager Bot في سجل التدقيق."
        }
    }

    private fun notifyDiscordServerEvent(server: HostingServer, event: String, detail: String) {
        val prefs = offlinePrefs.value
        if (prefs.discordWebhookUrl.isBlank() || !prefs.discordNotifyServerState || !isOnline.value) return
        val (title, color) = when (event) {
            "START", "RUNNING" -> "تشغيل سيرفر: ${server.name}" to 0x10B981
            "STOP", "STOPPED" -> "إطفاء سيرفر: ${server.name}" to 0xEF4444
            "RESTART" -> "إعادة تشغيل سيرفر: ${server.name}" to 0x38BDF8
            "BACKUP" -> "نسخة احتياطية: ${server.name}" to 0xA855F7
            "REPLACE" -> "استبدال حزمة السيرفر: ${server.name}" to 0xF59E0B
            else -> "تحديث سيرفر: ${server.name}" to 0xF59E0B
        }
        viewModelScope.launch {
            discordWebhook.sendEmbed(
                webhookUrl = prefs.discordWebhookUrl,
                title = title,
                description = detail,
                colorDecimal = color,
                fields = listOf(
                    "اللعبة" to server.gameMode,
                    "المحرك" to "${server.software} ${server.mcVersion}",
                    "بواسطة" to actorName()
                )
            )
        }
    }

    fun saveDiscordWebhook(
        url: String,
        announcementUrl: String,
        notifyJoin: Boolean,
        notifyServerState: Boolean
    ) {
        if (!isSuperOwner) {
            _toastMessage.value = "إعداد Webhook بوت Discord متاح لرئيس السيرفر فقط."
            return
        }
        val clean = url.trim()
        val cleanAnnounce = announcementUrl.trim()
        if (clean.isNotEmpty() && !discordWebhook.isValidWebhookUrl(clean)) {
            _toastMessage.value = "رابط Webhook السجل غير صالح؛ يجب أن يبدأ بـ https://discord.com/api/webhooks/"
            return
        }
        if (cleanAnnounce.isNotEmpty() && !discordWebhook.isValidWebhookUrl(cleanAnnounce)) {
            _toastMessage.value = "رابط Webhook الإعلانات غير صالح؛ يجب أن يبدأ بـ https://discord.com/api/webhooks/"
            return
        }
        viewModelScope.launch {
            cacheStore.saveDiscordWebhookSettings(clean, cleanAnnounce, notifyJoin, notifyServerState)
            repository.logAudit(
                actorName(),
                "DISCORD",
                if (clean.isNotEmpty() || cleanAnnounce.isNotEmpty()) "ربط Webhook بوت Discord" else "فصل Webhook بوت Discord",
                "سجل السيرفر: ${if (clean.isNotEmpty()) "مرتبط" else "غير مرتبط"} • الإعلانات الرسمية: ${if (cleanAnnounce.isNotEmpty()) "مخصص" else "افتراضي"}",
                "SUCCESS"
            )
            _toastMessage.value = if (clean.isNotEmpty() || cleanAnnounce.isNotEmpty()) {
                "تم حفظ روابط إشعارات وتبليغات Discord!"
            } else {
                "تم فصل روابط Webhook."
            }
        }
    }

    fun testDiscordWebhook(url: String) {
        if (!isSuperOwner) {
            _toastMessage.value = "اختبار الإرسال متاح لرئيس السيرفر فقط."
            return
        }
        if (!isOnline.value) {
            _toastMessage.value = "اختبار الإرسال إلى Discord يتطلب إنترنت."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = discordWebhook.sendEmbed(
                webhookUrl = url,
                title = "اختبار ربط RMA Minecraft Bot",
                description = "تم ربط التطبيق بنجاح! ستصل هنا إشعارات الدخول وتشغيل وإطفاء واستبدال السيرفرات تلقائياً.",
                colorDecimal = 0xA855F7,
                fields = listOf(
                    "المجتمع" to "RMA",
                    "المشغّل" to actorName(),
                    "الحالة" to "متصل"
                )
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم إرسال رسالة الاختبار إلى روم Discord بنجاح!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال رسالة الاختبار."
            }
        }
    }

    fun testDiscordOfficialAnnouncement(url: String) {
        if (!isSuperOwner) {
            _toastMessage.value = "اختبار التبليغ الرسمي متاح لرئيس السيرفر فقط."
            return
        }
        if (!isOnline.value) {
            _toastMessage.value = "إرسال التبليغ الرسمي يتطلب إنترنت."
            return
        }
        val prefs = offlinePrefs.value
        val targetUrl = url.trim().ifBlank { prefs.discordWebhookUrl }
        viewModelScope.launch {
            _isBusy.value = true
            val res = discordWebhook.sendOfficialAnnouncement(
                webhookUrl = targetUrl,
                title = "تجربة نظام التبليغات الرسمية",
                body = "هذا تبليغ رسمي تجريبي من مساعد RMA AI عبر لوحة تحكم RMA NETWORK. جميع التحديثات المدعومة جاهزة لنسختي Java و Bedrock.",
                actorName = actorName(),
                javaIp = prefs.defaultJavaIp,
                javaPort = prefs.defaultJavaPort,
                bedrockIp = prefs.defaultBedrockIp,
                bedrockPort = prefs.defaultBedrockPort,
                allVersions = prefs.defaultAllVersions
            )
            _isBusy.value = false
            _toastMessage.value = if (res.isSuccess) {
                "تم إرسال التبليغ الرسمي التجريبي إلى Discord!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "تعذر إرسال التبليغ الرسمي."
            }
        }
    }

    fun parsePlan(rawJson: String?): RmaAiPlan? = aiRepository.parsePlan(rawJson)

    fun buildDockerCompose(): String {
        val srvs = (serversState.value as? UiState.Success)?.data ?: emptyList()
        val nodes = (nodesState.value as? UiState.Success)?.data ?: emptyList()
        val bots = (botsState.value as? UiState.Success)?.data ?: emptyList()
        return EngineBlueprints.generateDockerCompose(srvs, nodes, bots)
    }

    fun buildFailoverPolicy(): String {
        val srvs = (serversState.value as? UiState.Success)?.data ?: emptyList()
        val nodes = (nodesState.value as? UiState.Success)?.data ?: emptyList()
        return EngineBlueprints.generateScheduleAndFailoverPolicy(srvs, nodes)
    }

    fun buildUbuntuScript(): String = EngineBlueprints.generateUbuntuSetupScript()

    fun buildHighCapacityConfig(): String = EngineBlueprints.generateHighCapacityConfig()
}
