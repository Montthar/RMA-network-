package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.LocalRmaRepository
import com.example.data.NetworkMonitor
import com.example.data.OfflineCacheStore
import com.example.data.RmaAiRepository
import com.example.data.RmaRepository
import com.example.ui.admin.AdminScreen
import com.example.ui.ai.RmaAiScreen
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutRma
import com.example.ui.components.RmaGradientHeader
import com.example.ui.components.RmaNeonCard
import com.example.ui.hosting.HostingScreen
import com.example.ui.network.NetworkScreen
import com.example.ui.nodes.NodesScreen
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaSurfaceDark
import com.example.ui.theme.RmaVoidBlack
import com.example.viewmodel.RmaViewModel
import com.example.viewmodel.UiState
import com.google.firebase.firestore.FirebaseFirestore

enum class RmaTab(
    val key: String,
    val label: String,
    val subtitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    NETWORK("network", "الشبكة", "RMA NETWORK • 5 Games & 6 Spawns", Icons.Rounded.Public, Icons.Outlined.Public),
    HOSTING("hosting", "الاستضافة", "RMA HOSTING • RMA Engine", Icons.Rounded.Dns, Icons.Outlined.Dns),
    AI("ai", "RMA AI", "المساعد الذكي للتحكم والتخطيط", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NODES("nodes", "الأجهزة", "Hosting Nodes & Failover", Icons.Rounded.Hub, Icons.Outlined.Hub),
    ADMIN("admin", "الإدارة", "الصلاحيات • اللاعبون • الإعدادات", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
fun RmaMainApp(
    currentUserId: String,
    displayName: String,
    isLocalMode: Boolean = true,
    startTabKey: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: RmaViewModel = viewModel(
        key = "$currentUserId-$isLocalMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val gateway = if (isLocalMode) {
                    LocalRmaRepository(app)
                } else {
                    val dbId = app.getString(R.string.firestore_database_id)
                    RmaRepository(FirebaseFirestore.getInstance(dbId))
                }
                RmaViewModel(
                    repository = gateway,
                    aiRepository = RmaAiRepository(),
                    networkMonitor = NetworkMonitor(app),
                    cacheStore = OfflineCacheStore(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    isLocalMode = isLocalMode
                )
            }
        }
    )

    val initialTab = remember(startTabKey) {
        RmaTab.entries.firstOrNull { it.key == startTabKey } ?: RmaTab.NETWORK
    }
    var activeTab by rememberSaveable { mutableStateOf(initialTab) }

    BackHandler(enabled = activeTab != RmaTab.NETWORK) {
        activeTab = RmaTab.NETWORK
    }

    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val offlinePrefs by vm.offlinePrefs.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val myMemberState by vm.myMemberState.collectAsStateWithLifecycle()
    val allMembersState by vm.allMembersState.collectAsStateWithLifecycle()
    val serversState by vm.serversState.collectAsStateWithLifecycle()
    val nodesState by vm.nodesState.collectAsStateWithLifecycle()
    val ranksState by vm.ranksState.collectAsStateWithLifecycle()
    val auditLogsState by vm.auditLogsState.collectAsStateWithLifecycle()
    val aiHistoryState by vm.aiHistoryState.collectAsStateWithLifecycle()
    val botsState by vm.botsState.collectAsStateWithLifecycle()
    val aiComposerState by vm.aiState.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val lastFailoverSteps by vm.lastFailoverSteps.collectAsStateWithLifecycle()
    val modrinthState by vm.modrinthState.collectAsStateWithLifecycle()
    val serverPropsState by vm.serverPropsState.collectAsStateWithLifecycle()
    val playersState by vm.playersState.collectAsStateWithLifecycle()
    val diagnosticsState by vm.diagnosticsState.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val myMember = (myMemberState as? UiState.Success)?.data
    val allMembers = (allMembersState as? UiState.Success)?.data.orEmpty()
    val servers = (serversState as? UiState.Success)?.data.orEmpty()
    val nodes = (nodesState as? UiState.Success)?.data.orEmpty()
    val ranks = (ranksState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val aiMessages = (aiHistoryState as? UiState.Success)?.data.orEmpty()
    val bots = (botsState as? UiState.Success)?.data.orEmpty()

    val isSuperOwner = vm.isSuperOwner
    fun can(perm: String): Boolean {
        if (isSuperOwner) return true
        if (perm == com.example.data.RmaPermissions.START_SERVER || perm == com.example.data.RmaPermissions.HOST_NODE) return true
        return myMember?.hasPermission(perm, isSuperOwner) == true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF091127),
                        RmaVoidBlack,
                        Color(0xFF16092B)
                    )
                )
            )
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = RmaSurfaceDark.copy(alpha = 0.96f),
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        RmaTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RmaCyberBlue,
                                    selectedTextColor = RmaCyberBlue,
                                    indicatorColor = RmaElectricBlue.copy(alpha = 0.25f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.key}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = RmaSurfaceDark.copy(alpha = 0.96f),
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        RmaTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RmaCyberBlue,
                                    selectedTextColor = RmaCyberBlue,
                                    indicatorColor = RmaNeonPurple.copy(alpha = 0.22f)
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    RmaGradientHeader(
                        title = activeTab.label,
                        subtitle = when {
                            isLocalMode -> "${activeTab.subtitle} • مباشر بدون دخول"
                            isSuperOwner -> "${activeTab.subtitle} • OWNER"
                            else -> activeTab.subtitle
                        },
                        trailing = if (isBusy) {
                            { CircularProgressIndicator(color = RmaNeonPurple, strokeWidth = 2.dp) }
                        } else null
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 880.dp)
                    ) {
                        when (activeTab) {
                            RmaTab.NETWORK -> NetworkScreen(
                                isOnline = isOnline,
                                isSuperOwner = isSuperOwner,
                                offlinePrefs = offlinePrefs,
                                servers = servers,
                                isBusy = isBusy,
                                discordWebhookConfigured = offlinePrefs.discordWebhookUrl.isNotBlank() ||
                                    offlinePrefs.discordAnnouncementWebhookUrl.isNotBlank(),
                                onSaveConnectionInfo = { jIp, jPort, bIp, bPort, allVer ->
                                    vm.saveNetworkConnectionInfo(jIp, jPort, bIp, bPort, allVer)
                                },
                                onSeedBlueprint = { vm.seedStarterBlueprint() },
                                onNavigateToHosting = { activeTab = RmaTab.HOSTING },
                                onNavigateToDiscordSetup = { activeTab = RmaTab.ADMIN },
                                onShortcutPinned = { vm.markShortcutPinned() }
                            )
                            RmaTab.HOSTING -> HostingScreen(
                                isOnline = isOnline,
                                isSuperOwner = isSuperOwner,
                                canCreate = can(com.example.data.RmaPermissions.CREATE_SERVER),
                                canStop = can(com.example.data.RmaPermissions.STOP_SERVER),
                                canBackup = can(com.example.data.RmaPermissions.BACKUP_SERVER),
                                canSchedule = can(com.example.data.RmaPermissions.MANAGE_SCHEDULE),
                                canPlugins = can(com.example.data.RmaPermissions.MANAGE_PLUGINS),
                                canDelete = can(com.example.data.RmaPermissions.DELETE_SERVER),
                                canManageRanks = can(com.example.data.RmaPermissions.MANAGE_RANKS),
                                profile = profile,
                                offlinePrefs = offlinePrefs,
                                servers = servers,
                                worldPropsMap = (serverPropsState as? UiState.Success)?.data.orEmpty(),
                                players = (playersState as? UiState.Success)?.data.orEmpty(),
                                modrinthState = modrinthState,
                                diagnosticsState = diagnosticsState,
                                globalAutoScheduleEnabled = offlinePrefs.autoScheduleEnabled,
                                onRunReadinessCheck = { vm.runReadinessCheck() },
                                onToggleGlobalAutoSchedule = { vm.setGlobalAutoSchedule(it) },
                                onCreateServer = { vm.createServer(it) },
                                onReplaceServerBundle = { target, bundle, resetBackups ->
                                    vm.replaceServerBundle(target, bundle, resetBackups)
                                },
                                onPowerAction = { srv, action -> vm.serverPowerAction(srv, action) },
                                onSaveSchedule = { id, sOn, sT, eOn, eT -> vm.updateServerSchedule(id, sOn, sT, eOn, eT) },
                                onInstallPlugin = { srv, name -> vm.installPlugin(srv, name) },
                                onInstallMissingPlugins = { srv, names -> vm.installMissingPlugins(srv, names) },
                                onSearchModrinth = { q, type, loader -> vm.searchModrinth(q, type, loader) },
                                onResetModrinth = { vm.resetModrinthSearch() },
                                onSaveWorldProps = { props -> vm.saveServerWorldProps(props) },
                                onSavePlayerCard = { card -> vm.savePlayerCard(card) },
                                onDeletePlayerCard = { card -> vm.deletePlayerCard(card) },
                                onRestoreBackupJson = { json -> vm.restoreBackupFromJson(json) },
                                onDeleteServer = { vm.deleteServer(it) },
                                onSeedBlueprint = { vm.seedStarterBlueprint() },
                                buildDockerCompose = { vm.buildDockerCompose() },
                                buildFailoverPolicy = { vm.buildFailoverPolicy() },
                                buildUbuntuScript = { vm.buildUbuntuScript() },
                                buildHighCapacityConfig = { vm.buildHighCapacityConfig() }
                            )
                            RmaTab.AI -> if (isLocalMode) {
                                RmaNeonCard(
                                    modifier = Modifier.padding(16.dp),
                                    accentBorder = RmaNeonPurple.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        "مساعد RMA AI يحتاج إعداد Firebase واتصالًا بالإنترنت.",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        "باقي وظائف الوضع المحلي والبيانات المحفوظة على الجهاز تعمل بدون تسجيل دخول.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                RmaAiScreen(
                                    isOnline = isOnline,
                                    discordWebhookConfigured = offlinePrefs.discordAnnouncementWebhookUrl.isNotBlank() ||
                                        offlinePrefs.discordWebhookUrl.isNotBlank(),
                                    messages = aiMessages,
                                    composerState = aiComposerState,
                                    isBusy = isBusy,
                                    onSendPrompt = { vm.sendAiPrompt(it) },
                                    parsePlan = { vm.parsePlan(it) },
                                    onApprovePlan = { msg, plan -> vm.approveAiPlan(msg, plan) },
                                    onRejectPlan = { msg -> vm.rejectAiPlan(msg) }
                                )
                            }
                            RmaTab.NODES -> NodesScreen(
                                isOnline = isOnline,
                                currentUserId = currentUserId,
                                isSuperOwner = isSuperOwner,
                                canTriggerFailover = can(com.example.data.RmaPermissions.TRIGGER_FAILOVER),
                                nodes = nodes,
                                lastFailoverSteps = lastFailoverSteps,
                                isBusy = isBusy,
                                onRegisterNode = { vm.registerNode(it) },
                                onToggleSharing = { node, enabled -> vm.toggleNodeSharing(node, enabled) },
                                onTriggerFailover = { vm.triggerFailoverCheck(it) },
                                onDeleteNode = { vm.deleteNode(it) }
                            )
                            RmaTab.ADMIN -> AdminScreen(
                                isSuperOwner = isSuperOwner,
                                isLocalMode = isLocalMode,
                                canManageRanks = can(com.example.data.RmaPermissions.MANAGE_RANKS),
                                canManageBots = can(com.example.data.RmaPermissions.MANAGE_BOTS),
                                canViewAudit = can(com.example.data.RmaPermissions.VIEW_AUDIT),
                                fallbackName = displayName,
                                myMember = myMember,
                                allMembers = allMembers,
                                profile = profile,
                                servers = servers,
                                nodes = nodes,
                                ranks = ranks,
                                bots = bots,
                                auditLogs = auditLogs,
                                offlinePrefs = offlinePrefs,
                                onSaveMyUsername = { vm.updateMyUsername(it) },
                                onUpdateMemberPermissions = { member, perms -> vm.updateMemberPermissions(member, perms) },
                                onToggleRankSync = { rank, synced -> vm.toggleRankSync(rank, synced) },
                                onUpdateEngineEndpoint = { vm.updateEngineEndpoint(it) },
                                onSaveDiscordWebhook = { url, announceUrl, join, srv ->
                                    vm.saveDiscordWebhook(url, announceUrl, join, srv)
                                },
                                onTestDiscordWebhook = { vm.testDiscordWebhook(it) },
                                onTestDiscordAnnouncement = { vm.testDiscordOfficialAnnouncement(it) },
                                onRunManagerAudit = { vm.runManagerBotAudit() },
                                onShortcutPinned = { vm.markShortcutPinned() },
                                onOptionalCloudSignIn = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = { vm.showToast("تم تفعيل المزامنة السحابية بحساب Google بنجاح!") },
                                        onAuthError = { msg -> vm.showToast(msg) },
                                        onAuthCancelled = { /* Stay in local mode */ }
                                    )
                                },
                                onSignOut = {
                                    signOutRma(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
