package com.example.ui.hosting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HostingServer
import com.example.data.OfflineSnapshotPrefs
import com.example.data.PlayerCardRecord
import com.example.data.ServerWorldProps
import com.example.data.UserProfile
import com.example.data.missingSlimeportAddonsFor
import com.example.ui.components.EmptyBlueprintPlaceholder
import com.example.ui.components.RmaConnectionBanner
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaAlertContainer
import com.example.ui.theme.RmaAlertRed
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer
import com.example.viewmodel.DiagnosticsUiState
import com.example.viewmodel.ModrinthUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostingScreen(
    isOnline: Boolean,
    isSuperOwner: Boolean,
    canCreate: Boolean,
    canStop: Boolean,
    canBackup: Boolean,
    canSchedule: Boolean,
    canPlugins: Boolean,
    canDelete: Boolean,
    canManageRanks: Boolean,
    profile: UserProfile?,
    offlinePrefs: OfflineSnapshotPrefs,
    servers: List<HostingServer>,
    worldPropsMap: Map<String, ServerWorldProps>,
    players: List<PlayerCardRecord>,
    modrinthState: ModrinthUiState,
    diagnosticsState: DiagnosticsUiState,
    globalAutoScheduleEnabled: Boolean,
    onRunReadinessCheck: () -> Unit,
    onToggleGlobalAutoSchedule: (Boolean) -> Unit,
    onCreateServer: (HostingServer) -> Unit,
    onReplaceServerBundle: (HostingServer, HostingServer, Boolean) -> Unit,
    onPowerAction: (HostingServer, String) -> Unit,
    onSaveSchedule: (String, Boolean, String, Boolean, String) -> Unit,
    onInstallPlugin: (HostingServer, String) -> Unit,
    onInstallMissingPlugins: (HostingServer, List<String>) -> Unit,
    onSearchModrinth: (String, String, String?) -> Unit,
    onResetModrinth: () -> Unit,
    onSaveWorldProps: (ServerWorldProps) -> Unit,
    onSavePlayerCard: (PlayerCardRecord) -> Unit,
    onDeletePlayerCard: (PlayerCardRecord) -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onDeleteServer: (HostingServer) -> Unit,
    onSeedBlueprint: () -> Unit,
    buildDockerCompose: () -> String,
    buildFailoverPolicy: () -> String,
    buildUbuntuScript: () -> String,
    buildHighCapacityConfig: () -> String
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBlueprintDialog by remember { mutableStateOf(false) }
    var showGlobalPluginStore by remember { mutableStateOf(false) }
    var showWorldMapDialog by remember { mutableStateOf(false) }
    var showPlayersDialog by remember { mutableStateOf(false) }
    var showWorldPropsDialog by remember { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var showLanJoinDialog by remember { mutableStateOf(false) }
    var openBrowserOnlyMissing by remember { mutableStateOf(false) }
    var scheduleTarget by remember { mutableStateOf<HostingServer?>(null) }
    var pluginTarget by remember { mutableStateOf<HostingServer?>(null) }
    var replaceTarget by remember { mutableStateOf<HostingServer?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RmaConnectionBanner(isOnline = isOnline)
        }

        // Control Plane Header + Role Status
        item {
            RmaNeonCard(accentBorder = RmaCyberBlue.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("RMA Engine Control Plane", style = MaterialTheme.typography.titleMedium)
                        val vpsLabel = when {
                            isSuperOwner && profile?.vpsConnected == true -> "رئيس السيرفر • متصل بـ VPS: ${profile.engineEndpoint}"
                            isSuperOwner -> "رئيس السيرفر • كامل الصلاحيات (بما فيها استبدال الحزم)"
                            else -> "حساب مشترك • يمكنك تشغيل السيرفرات ومشاركة جهازك للاستضافة"
                        }
                        Text(
                            text = vpsLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSuperOwner) RmaOnlineGreen else RmaCyberBlue
                        )
                    }
                    RmaStatusPill(
                        label = if (isSuperOwner) "OWNER" else "HOST/PLAY",
                        color = if (isSuperOwner) RmaNeonPurple else RmaCyberBlue,
                        containerColor = if (isSuperOwner) RmaNeonPurple.copy(alpha = 0.18f) else RmaElectricBlue.copy(alpha = 0.18f)
                    )
                }

                if (!isSuperOwner && !canCreate && !canStop) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RmaSurfaceHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = RmaCyberBlue, modifier = Modifier.size(16.dp))
                            Text(
                                "الإيقاف والجدولة واستبدال الحزم وتعديل السيرفرات بيد رئيس السيرفر (أو من يمنحه صلاحية باسمه).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (canSchedule || isSuperOwner) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(18.dp))
                            Text("مراقب التشغيل والإطفاء التلقائي", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = globalAutoScheduleEnabled,
                            onCheckedChange = onToggleGlobalAutoSchedule,
                            modifier = Modifier.testTag("global_auto_schedule_switch")
                        )
                    }
                }

                if (canCreate || isSuperOwner) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (canCreate) {
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_create_server_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("سيرفر جديد")
                            }
                        }
                        if (isSuperOwner) {
                            OutlinedButton(
                                onClick = { showBlueprintDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RmaNeonPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_engine_blueprint_button")
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ملفات Docker", color = RmaNeonPurple)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        openBrowserOnlyMissing = false
                        showGlobalPluginStore = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RmaOnlineGreen.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_modrinth_store_button")
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = RmaOnlineGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("متجر إضافات Modrinth (مثل Slimeport)", color = RmaOnlineGreen, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            ReadinessCheckCard(
                state = diagnosticsState,
                onRunCheck = onRunReadinessCheck
            )
        }

        item {
            SlimeportToolsHubCard(
                playersCount = players.size,
                hasLinkedMap = worldPropsMap.values.any { it.worldMapUrl.isNotBlank() },
                onOpenWorldMap = { showWorldMapDialog = true },
                onOpenPlayers = { showPlayersDialog = true },
                onOpenWorldProps = { showWorldPropsDialog = true },
                onOpenBackupRestore = { showBackupRestoreDialog = true },
                onOpenLanJoin = { showLanJoinDialog = true }
            )
        }

        if (servers.isNotEmpty()) {
            item {
                SlimeportMissingAddonsWidget(
                    servers = servers,
                    canInstall = canPlugins,
                    isOnline = isOnline,
                    onInstallOne = { srv, name -> onInstallPlugin(srv, name) },
                    onInstallAllMissing = { srv, names -> onInstallMissingPlugins(srv, names) },
                    onOpenMissingBrowser = { srv ->
                        openBrowserOnlyMissing = true
                        pluginTarget = srv
                    }
                )
            }
        }

        if (servers.isEmpty()) {
            item {
                EmptyBlueprintPlaceholder(
                    title = "لا توجد سيرفرات مسجلة بعد",
                    description = if (isSuperOwner) {
                        "أنشئ سيرفر Minecraft مخصصاً أو قم بتهيئة حزمة RMA الكاملة (Lobby + 5 ألعاب)."
                    } else {
                        "بانتظار قيام رئيس السيرفر بتهيئة سيرفرات الشبكة."
                    },
                    action = if (isSuperOwner) {
                        {
                            Button(onClick = onSeedBlueprint, modifier = Modifier.testTag("hosting_seed_button")) {
                                Text("تهيئة الألعاب الخمس والـ Lobby")
                            }
                        }
                    } else null
                )
            }
        } else {
            items(servers, key = { it.id }) { srv ->
                ServerItemCard(
                    context = context,
                    server = srv,
                    isOnline = isOnline,
                    isSuperOwner = isSuperOwner,
                    canStop = canStop,
                    canBackup = canBackup,
                    canSchedule = canSchedule,
                    canPlugins = canPlugins,
                    canDelete = canDelete,
                    onPowerAction = { action -> onPowerAction(srv, action) },
                    onEditSchedule = { scheduleTarget = srv },
                    onAddPlugin = {
                        openBrowserOnlyMissing = true
                        pluginTarget = srv
                    },
                    onReplaceBundle = { replaceTarget = srv },
                    onDelete = { onDeleteServer(srv) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showCreateDialog) {
        CreateServerDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { server ->
                showCreateDialog = false
                onCreateServer(server)
            }
        )
    }

    scheduleTarget?.let { srv ->
        ScheduleDialog(
            server = srv,
            onDismiss = { scheduleTarget = null },
            onSave = { startOn, startTime, stopOn, stopTime ->
                onSaveSchedule(srv.id, startOn, startTime, stopOn, stopTime)
                scheduleTarget = null
            }
        )
    }

    if (showGlobalPluginStore || pluginTarget != null) {
        ModrinthPluginBrowserDialog(
            targetServer = pluginTarget,
            allServers = servers,
            state = modrinthState,
            canInstall = canPlugins,
            isOnline = isOnline,
            initialOnlyMissing = openBrowserOnlyMissing,
            onSearch = onSearchModrinth,
            onInstallPlugin = { srv, name -> onInstallPlugin(srv, name) },
            onDismiss = {
                showGlobalPluginStore = false
                pluginTarget = null
                openBrowserOnlyMissing = false
                onResetModrinth()
            }
        )
    }

    replaceTarget?.let { srv ->
        ReplaceServerBundleDialog(
            target = srv,
            onDismiss = { replaceTarget = null },
            onReplace = { newBundle, resetBackups ->
                replaceTarget = null
                onReplaceServerBundle(srv, newBundle, resetBackups)
            }
        )
    }

    if (showBlueprintDialog) {
        EngineBlueprintDialog(
            context = context,
            dockerCompose = buildDockerCompose(),
            policyJson = buildFailoverPolicy(),
            ubuntuScript = buildUbuntuScript(),
            highCapacityConfig = buildHighCapacityConfig(),
            onDismiss = { showBlueprintDialog = false }
        )
    }

    if (showWorldMapDialog) {
        SlimeportWorldMapDialog(
            servers = servers,
            worldPropsMap = worldPropsMap,
            canEdit = isSuperOwner || canPlugins,
            onSaveProps = onSaveWorldProps,
            onInstallBlueMap = { srv -> onInstallPlugin(srv, "BlueMap") },
            onDismiss = { showWorldMapDialog = false }
        )
    }

    if (showPlayersDialog) {
        SlimeportPlayerCardsDialog(
            players = players,
            servers = servers,
            canManage = isSuperOwner || canManageRanks || canPlugins,
            canDelete = isSuperOwner || canManageRanks,
            onSavePlayer = onSavePlayerCard,
            onDeletePlayer = onDeletePlayerCard,
            onDismiss = { showPlayersDialog = false }
        )
    }

    if (showWorldPropsDialog) {
        SlimeportWorldPropsDialog(
            servers = servers,
            worldPropsMap = worldPropsMap,
            canEdit = isSuperOwner || canPlugins,
            onSave = onSaveWorldProps,
            onDismiss = { showWorldPropsDialog = false }
        )
    }

    if (showBackupRestoreDialog) {
        SlimeportBackupRestoreDialog(
            servers = servers,
            worldPropsMap = worldPropsMap,
            isSuperOwner = isSuperOwner,
            onRestoreBackupJson = onRestoreBackupJson,
            onDismiss = { showBackupRestoreDialog = false }
        )
    }

    if (showLanJoinDialog) {
        SlimeportLanJoinDialog(
            offlinePrefs = offlinePrefs,
            servers = servers,
            onDismiss = { showLanJoinDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerItemCard(
    context: Context,
    server: HostingServer,
    isOnline: Boolean,
    isSuperOwner: Boolean,
    canStop: Boolean,
    canBackup: Boolean,
    canSchedule: Boolean,
    canPlugins: Boolean,
    canDelete: Boolean,
    onPowerAction: (String) -> Unit,
    onEditSchedule: () -> Unit,
    onAddPlugin: () -> Unit,
    onReplaceBundle: () -> Unit,
    onDelete: () -> Unit
) {
    val isRunning = server.status == "RUNNING"
    val (statusColor, statusBg) = when (server.status) {
        "RUNNING" -> RmaOnlineGreen to RmaOnlineContainer
        "FAILOVER", "STARTING", "STOPPING" -> RmaWarningAmber to RmaWarningContainer
        "FAILED" -> RmaAlertRed to RmaAlertContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant to RmaSurfaceHigh
    }

    RmaNeonCard(accentBorder = statusColor.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "${server.gameMode} • ${server.software} ${server.mcVersion} • ${server.edition}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaCyberBlue
                )
            }
            RmaStatusPill(server.status, statusColor, statusBg)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpecBadge("RAM", "${server.ramMb / 1024} GB", Modifier.weight(1f))
            SpecBadge("CPU", "${server.cpuCores} C", Modifier.weight(1f))
            SpecBadge("MAX", if (server.maxPlayers >= 1000) "${server.maxPlayers / 1000}K" else "${server.maxPlayers}", Modifier.weight(1f))
            SpecBadge("BE PORT", "${server.bedrockPort}", Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = RmaVoidBlack.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, RmaCyberBlue.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Java: ${server.hostAddress}:${server.port}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue
                    )
                    Text(
                        text = "Bedrock: ${server.bedrockAddress} • Port: ${server.bedrockPort}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaNeonPurple
                    )
                    if (server.supportAllVersions) {
                        Text(
                            text = "يدعم كل التحديثات (Java 1.8–1.21.x + Bedrock)",
                            style = MaterialTheme.typography.labelSmall,
                            color = RmaOnlineGreen
                        )
                    }
                }
                IconButton(onClick = {
                    val clip = "Java: ${server.hostAddress}:${server.port}\nBedrock: ${server.bedrockAddress} (Port: ${server.bedrockPort})"
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("RMA Server IP", clip))
                    Toast.makeText(context, "تم نسخ عناوين ${server.name}!", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ ايبي السيرفر", tint = RmaCyberBlue, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = RmaSurfaceHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تشغيل تلقائي: ${if (server.autoStartEnabled) server.autoStartTime else "معطل"}  |  إطفاء: ${if (server.autoStopEnabled) server.autoStopTime else "معطل"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaNeonPurple
                )
                Text(
                    text = "نسخ: ${server.backupCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = RmaVoidBlack,
            border = BorderStroke(1.dp, RmaOutline)
        ) {
            Text(
                text = "> ${server.lastConsoleLine}",
                style = MaterialTheme.typography.labelSmall,
                color = RmaOnlineGreen,
                modifier = Modifier.padding(10.dp),
                maxLines = 2
            )
        }

        val missingCount = remember(server.id, server.plugins) {
            missingSlimeportAddonsFor(server).size
        }
        if (server.plugins.isNotEmpty() || missingCount > 0) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                server.plugins.forEach { plugin ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RmaElectricBlue.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = plugin,
                            style = MaterialTheme.typography.labelSmall,
                            color = RmaCyberBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (missingCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RmaWarningContainer
                    ) {
                        Text(
                            text = "ينقص $missingCount إضافة (Slimeport)",
                            style = MaterialTheme.typography.labelSmall,
                            color = RmaWarningAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Primary power control (Everyone can START; STOP requires permission)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val powerEnabled = isOnline && (!isRunning || canStop)
            Button(
                onClick = { onPowerAction(if (isRunning) "STOP" else "START") },
                enabled = powerEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) RmaAlertRed else RmaOnlineGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("power_server_${server.id}")
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isRunning) "إيقاف" else "تشغيل",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    when {
                        isRunning && canStop -> "إيقاف"
                        isRunning -> "يعمل الآن"
                        else -> "تشغيل"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
            if (canStop) {
                IconButton(onClick = { onPowerAction("RESTART") }, enabled = isOnline) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "إعادة تشغيل", tint = RmaCyberBlue)
                }
            }
            if (canBackup) {
                IconButton(onClick = { onPowerAction("BACKUP") }, enabled = isOnline) {
                    Icon(Icons.Rounded.Backup, contentDescription = "نسخة احتياطية", tint = RmaOnlineGreen)
                }
            }
            if (canSchedule) {
                IconButton(onClick = onEditSchedule) {
                    Icon(Icons.Rounded.Schedule, contentDescription = "جدولة التشغيل والإطفاء", tint = RmaNeonPurple)
                }
            }
            if (canPlugins) {
                IconButton(onClick = onAddPlugin) {
                    Icon(Icons.Rounded.Extension, contentDescription = "إضافة Plugin", tint = RmaCyberBlue)
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "حذف السيرفر", tint = RmaAlertRed)
                }
            }
        }

        if (isSuperOwner) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onReplaceBundle,
                enabled = isOnline,
                border = BorderStroke(1.dp, RmaWarningAmber.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("replace_bundle_${server.id}")
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = RmaWarningAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("استبدال السيرفر بحزمة جديدة", color = RmaWarningAmber, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SpecBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(RmaVoidBlack.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScheduleDialog(
    server: HostingServer,
    onDismiss: () -> Unit,
    onSave: (Boolean, String, Boolean, String) -> Unit
) {
    var startOn by remember { mutableStateOf(server.autoStartEnabled) }
    var startTime by remember { mutableStateOf(server.autoStartTime) }
    var stopOn by remember { mutableStateOf(server.autoStopEnabled) }
    var stopTime by remember { mutableStateOf(server.autoStopTime) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جدولة ${server.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("التشغيل التلقائي")
                    Switch(checked = startOn, onCheckedChange = { startOn = it })
                }
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("وقت التشغيل (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الإطفاء التلقائي")
                    Switch(checked = stopOn, onCheckedChange = { stopOn = it })
                }
                OutlinedTextField(
                    value = stopTime,
                    onValueChange = { stopTime = it },
                    label = { Text("وقت الإطفاء (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(startOn, startTime.trim(), stopOn, stopTime.trim()) }) {
                Text("حفظ الجدول")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EngineBlueprintDialog(
    context: Context,
    dockerCompose: String,
    policyJson: String,
    ubuntuScript: String,
    highCapacityConfig: String,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    val activeText = when (tab) {
        0 -> dockerCompose
        1 -> policyJson
        2 -> ubuntuScript
        else -> highCapacityConfig
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ملفات RMA Engine (بدون Pterodactyl)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Docker") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Failover") })
                    FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Ubuntu") })
                    FilterChip(selected = tab == 3, onClick = { tab = 3 }, label = { Text("100K Config") })
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RmaVoidBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    Text(
                        text = activeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("RMA Engine Blueprint", activeText))
                Toast.makeText(context, "تم نسخ الملف للحافظة!", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("نسخ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
