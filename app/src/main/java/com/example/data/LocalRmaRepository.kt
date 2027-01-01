package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private const val LOCAL_STORE_TAG = "LocalRmaRepo"
private const val LOCAL_STORE_FILE = "rma_local_store.json"

private data class LocalRmaSnapshot(
    val profile: UserProfile = UserProfile(
        id = RMA_LOCAL_OPERATOR_UID,
        userId = RMA_LOCAL_OPERATOR_UID,
        displayName = "مالك RMA (وضع مباشر)",
        preferredEdition = "CROSSPLAY"
    ),
    val members: List<RmaMember> = emptyList(),
    val servers: List<HostingServer> = emptyList(),
    val nodes: List<HostingNode> = emptyList(),
    val ranks: List<RankConfig> = emptyList(),
    val bots: List<BotConfig> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val aiMessages: List<AiMessage> = emptyList(),
    val worldProps: Map<String, ServerWorldProps> = emptyMap(),
    val players: List<PlayerCardRecord> = emptyList()
)

/**
 * On-device persistent repository requiring NO Google Sign-In, NO API key, and NO Firestore calls.
 * All mutations are stored atomically in `filesDir/rma_local_store.json` so data survives app restarts.
 */
class LocalRmaRepository(context: Context) : RmaDataGateway {

    private val storeFile = File(context.applicationContext.filesDir, LOCAL_STORE_FILE)
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadOrSeedInitialSnapshot())

    override fun isCurrentUserSuperOwner(): Boolean = true

    override fun observeProfile(userId: String): Flow<UserProfile?> = state.map { it.profile }
    override fun observeMyMember(userId: String): Flow<RmaMember?> =
        state.map { snap -> snap.members.firstOrNull { it.userId == RMA_LOCAL_OPERATOR_UID } ?: snap.members.firstOrNull() }
    override fun observeAllMembers(expectedUid: String): Flow<List<RmaMember>> =
        state.map { snap -> snap.members.sortedBy { it.usernameLower } }
    override fun observeServers(expectedUid: String): Flow<List<HostingServer>> = state.map { it.servers }
    override fun observeNodes(expectedUid: String): Flow<List<HostingNode>> =
        state.map { snap -> snap.nodes.sortedBy { it.failoverPriority } }
    override fun observeRanks(expectedUid: String): Flow<List<RankConfig>> =
        state.map { snap -> snap.ranks.sortedByDescending { it.priority } }
    override fun observeAuditLogs(expectedUid: String): Flow<List<AuditLogEntry>> =
        state.map { snap -> snap.auditLogs.take(60) }
    override fun observeAiMessages(userId: String): Flow<List<AiMessage>> =
        state.map { snap -> snap.aiMessages.takeLast(100) }
    override fun observeBots(expectedUid: String): Flow<List<BotConfig>> = state.map { it.bots }
    override fun observeServerProps(expectedUid: String): Flow<Map<String, ServerWorldProps>> = state.map { it.worldProps }
    override fun observePlayers(expectedUid: String): Flow<List<PlayerCardRecord>> = state.map { it.players }

    override suspend fun ensureUserAndMember(displayName: String): Result<Unit> = mutate { snap ->
        val cleanName = displayName.trim().take(30).ifBlank { "مالك RMA" }
        val existing = snap.members.firstOrNull { it.userId == RMA_LOCAL_OPERATOR_UID }
        val nextMembers = if (existing == null) {
            listOf(
                RmaMember(
                    id = RMA_LOCAL_OPERATOR_UID,
                    userId = RMA_LOCAL_OPERATOR_UID,
                    username = cleanName,
                    usernameLower = cleanName.lowercase(),
                    role = "OWNER",
                    permissions = RmaPermissions.allSpecs.map { it.key },
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            ) + snap.members
        } else {
            snap.members
        }
        snap.copy(
            profile = snap.profile.copy(displayName = snap.profile.displayName.ifBlank { cleanName }),
            members = nextMembers
        )
    }

    override suspend fun updateMyUsername(newUsername: String): Result<String> {
        val clean = newUsername.trim().take(30)
        if (clean.length < 2) return Result.failure(IllegalArgumentException("الاسم يجب أن يكون حرفين على الأقل."))
        return mutate { snap ->
            val updated = snap.members.map { m ->
                if (m.userId == RMA_LOCAL_OPERATOR_UID) {
                    m.copy(username = clean, usernameLower = clean.lowercase(), updatedAt = Timestamp.now())
                } else m
            }
            snap.copy(
                profile = snap.profile.copy(displayName = clean, updatedAt = Timestamp.now()),
                members = updated
            )
        }.map { clean }
    }

    override suspend fun updateMemberPermissions(
        targetMember: RmaMember,
        extraPermissions: Set<String>,
        actorName: String
    ): Result<Unit> {
        if (targetMember.role == "OWNER") {
            return Result.failure(IllegalArgumentException("لا يمكن تقليص صلاحيات حساب رئيس السيرفر."))
        }
        val cleanExtras = extraPermissions.filter { key -> RmaPermissions.grantableSpecs.any { it.key == key } }
        val finalPerms = (RmaPermissions.defaultHostPermissions + cleanExtras).distinct()
        val newRole = if (cleanExtras.isNotEmpty()) "DELEGATED" else "HOST_PLAYER"
        return mutate { snap ->
            val nextMembers = snap.members.map { m ->
                if (m.userId == targetMember.userId || m.id == targetMember.id) {
                    m.copy(role = newRole, permissions = finalPerms, updatedAt = Timestamp.now())
                } else m
            }
            appendAudit(
                snap.copy(members = nextMembers),
                actorName,
                "PERMISSION",
                "تحديث صلاحيات: ${targetMember.username}",
                if (cleanExtras.isEmpty()) "عودة للصلاحيات الافتراضية" else cleanExtras.joinToString(", ") { RmaPermissions.labelFor(it) },
                "SUCCESS"
            )
        }
    }

    override suspend fun updateEngineEndpoint(endpoint: String, actorName: String): Result<Unit> {
        val clean = endpoint.trim()
        if (clean.isNotEmpty() && !clean.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("يجب أن يبدأ رابط محرك RMA Engine بـ https://"))
        }
        return mutate { snap ->
            val next = snap.copy(
                profile = snap.profile.copy(
                    engineEndpoint = clean.ifBlank { null },
                    vpsConnected = clean.isNotBlank(),
                    updatedAt = Timestamp.now()
                )
            )
            appendAudit(
                next,
                actorName,
                "ENGINE",
                if (clean.isNotBlank()) "ربط محرك RMA Engine" else "فصل محرك RMA Engine",
                clean.ifBlank { "وضع محلي بدون VPS" },
                "INFO"
            )
        }
    }

    override suspend fun addServer(server: HostingServer, actorName: String): Result<Unit> {
        val safeName = server.name.trim().take(50)
        if (safeName.length < 2) return Result.failure(IllegalArgumentException("اسم السيرفر يجب أن يكون حرفين على الأقل."))
        val id = server.id.ifBlank { "srv_${UUID.randomUUID().toString().take(8)}" }
        val saved = server.copy(
            id = id,
            userId = RMA_LOCAL_OPERATOR_UID,
            name = safeName,
            port = server.port.coerceIn(1024L, 65535L),
            bedrockPort = server.bedrockPort.coerceIn(1024L, 65535L),
            ramMb = server.ramMb.coerceIn(512L, 65536L),
            cpuCores = server.cpuCores.coerceIn(1L, 32L),
            maxPlayers = server.maxPlayers.coerceIn(1L, RMA_HIGH_CAPACITY_PLAYERS),
            plugins = server.plugins.distinct().take(RMA_MAX_PLUGINS_PER_SERVER),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        return mutate { snap ->
            appendAudit(
                snap.copy(servers = listOf(saved) + snap.servers),
                actorName,
                "SERVER",
                "إنشاء سيرفر: $safeName",
                "${saved.gameMode} • ${saved.software} • ${saved.ramMb}MB",
                "SUCCESS"
            )
        }
    }

    override suspend fun updateServerStatusAndConsole(
        serverId: String,
        newStatus: String,
        consoleLine: String,
        incrementBackup: Boolean
    ): Result<Unit> = mutate { snap ->
        snap.copy(
            servers = snap.servers.map { srv ->
                if (srv.id == serverId) {
                    srv.copy(
                        status = if (incrementBackup) srv.status else newStatus,
                        backupCount = if (incrementBackup) srv.backupCount + 1 else srv.backupCount,
                        lastConsoleLine = consoleLine.take(300),
                        updatedAt = Timestamp.now()
                    )
                } else srv
            }
        )
    }

    override suspend fun updateServerSchedule(
        serverId: String,
        autoStartEnabled: Boolean,
        autoStartTime: String,
        autoStopEnabled: Boolean,
        autoStopTime: String,
        actorName: String
    ): Result<Unit> {
        val hm = Regex("^[0-2][0-9]:[0-5][0-9]$")
        if (!hm.matches(autoStartTime) || !hm.matches(autoStopTime)) {
            return Result.failure(IllegalArgumentException("صيغة الوقت يجب أن تكون HH:mm مثل 14:00"))
        }
        return mutate { snap ->
            val targetName = snap.servers.firstOrNull { it.id == serverId }?.name ?: serverId
            val next = snap.copy(
                servers = snap.servers.map { srv ->
                    if (srv.id == serverId) {
                        srv.copy(
                            autoStartEnabled = autoStartEnabled,
                            autoStartTime = autoStartTime,
                            autoStopEnabled = autoStopEnabled,
                            autoStopTime = autoStopTime,
                            updatedAt = Timestamp.now()
                        )
                    } else srv
                }
            )
            appendAudit(next, actorName, "SCHEDULE", "تحديث جدولة: $targetName", "تشغيل: $autoStartTime • إطفاء: $autoStopTime", "INFO")
        }
    }

    override suspend fun addPluginToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginName: String,
        actorName: String
    ): Result<Unit> {
        val clean = pluginName.trim().take(40)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("اسم الإضافة فارغ"))
        return mutate { snap ->
            val next = snap.copy(
                servers = snap.servers.map { srv ->
                    if (srv.id == serverId) {
                        val merged = (srv.plugins + clean).distinct().take(RMA_MAX_PLUGINS_PER_SERVER)
                        srv.copy(
                            plugins = merged,
                            lastConsoleLine = "[RMA Engine] تمت إضافة $clean لقائمة التثبيت.",
                            updatedAt = Timestamp.now()
                        )
                    } else srv
                }
            )
            appendAudit(next, actorName, "SERVER", "إضافة Plugin: $clean", "تمت إضافته لقائمة التثبيت المحلية", "SUCCESS")
        }
    }

    override suspend fun addPluginsToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginNames: List<String>,
        actorName: String
    ): Result<Pair<Int, Int>> {
        val cleanCandidates = pluginNames
            .map { it.trim().take(40) }
            .filter { it.isNotEmpty() }
            .filterNot { hasPluginInstalled(existingPlugins, it) }
            .distinctBy { it.lowercase() }
        if (cleanCandidates.isEmpty()) return Result.success(0 to 0)
        val remaining = (RMA_MAX_PLUGINS_PER_SERVER - existingPlugins.size).coerceAtLeast(0)
        if (remaining == 0) {
            return Result.failure(IllegalStateException("وصل السيرفر للحد الأقصى ($RMA_MAX_PLUGINS_PER_SERVER إضافة)."))
        }
        val toAdd = cleanCandidates.take(remaining)
        val skipped = cleanCandidates.size - toAdd.size
        return mutate { snap ->
            val next = snap.copy(
                servers = snap.servers.map { srv ->
                    if (srv.id == serverId) {
                        val merged = (srv.plugins + toAdd).distinct().take(RMA_MAX_PLUGINS_PER_SERVER)
                        srv.copy(
                            plugins = merged,
                            lastConsoleLine = "[RMA Engine] تمت إضافة ${toAdd.size} إضافات ناقصة (${toAdd.joinToString(", ")}).",
                            updatedAt = Timestamp.now()
                        )
                    } else srv
                }
            )
            appendAudit(next, actorName, "SERVER", "تثبيت ${toAdd.size} إضافات", toAdd.joinToString(", "), "SUCCESS")
        }.map { toAdd.size to skipped }
    }

    override suspend fun assignServerNode(serverId: String, nodeId: String, status: String, note: String): Result<Unit> =
        mutate { snap ->
            snap.copy(
                servers = snap.servers.map { srv ->
                    if (srv.id == serverId) {
                        srv.copy(
                            assignedNodeId = nodeId,
                            status = status,
                            lastConsoleLine = note.take(300),
                            updatedAt = Timestamp.now()
                        )
                    } else srv
                }
            )
        }

    override suspend fun deleteServer(serverId: String, serverName: String, actorName: String): Result<Unit> =
        mutate { snap ->
            appendAudit(
                snap.copy(
                    servers = snap.servers.filterNot { it.id == serverId },
                    worldProps = snap.worldProps - serverId
                ),
                actorName,
                "SERVER",
                "حذف سيرفر: $serverName",
                "تم حذف السيرفر من التخزين المحلي.",
                "WARNING"
            )
        }

    override suspend fun replaceServerBundle(
        serverId: String,
        oldName: String,
        bundle: HostingServer,
        resetBackups: Boolean,
        actorName: String
    ): Result<Unit> {
        val safeName = bundle.name.trim().take(50)
        if (safeName.length < 2) return Result.failure(IllegalArgumentException("اسم الحزمة/السيرفر يجب أن يكون حرفين على الأقل."))
        return mutate { snap ->
            val next = snap.copy(
                servers = snap.servers.map { srv ->
                    if (srv.id == serverId) {
                        bundle.copy(
                            id = serverId,
                            userId = RMA_LOCAL_OPERATOR_UID,
                            name = safeName,
                            backupCount = if (resetBackups) 0L else srv.backupCount,
                            createdAt = srv.createdAt ?: Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else srv
                }
            )
            appendAudit(next, actorName, "SERVER", "استبدال حزمة: $oldName ← $safeName", "${bundle.gameMode} • ${bundle.software}", "WARNING")
        }
    }

    override suspend fun addNode(node: HostingNode, ownerUsername: String): Result<Unit> {
        val id = node.id.ifBlank { "node_${UUID.randomUUID().toString().take(8)}" }
        val saved = node.copy(
            id = id,
            userId = RMA_LOCAL_OPERATOR_UID,
            ownerUsername = ownerUsername.ifBlank { "مالك RMA" },
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        return mutate { snap ->
            appendAudit(
                snap.copy(nodes = snap.nodes + saved),
                ownerUsername,
                "NODE",
                "تسجيل عقدة: ${saved.nodeName}",
                "${saved.platform} • RAM ${saved.ramSharedGb}GB",
                "SUCCESS"
            )
        }
    }

    override suspend fun updateNodeSharing(
        nodeId: String,
        nodeName: String,
        sharingEnabled: Boolean,
        consentAccepted: Boolean,
        healthStatus: String,
        actorName: String,
        isFailoverAction: Boolean
    ): Result<Unit> {
        if (sharingEnabled && !consentAccepted) {
            return Result.failure(IllegalArgumentException("يلزم تأكيد موافقة صاحب الجهاز لتشغيل المشاركة."))
        }
        return mutate { snap ->
            val next = snap.copy(
                nodes = snap.nodes.map { n ->
                    if (n.id == nodeId) {
                        n.copy(
                            sharingEnabled = sharingEnabled,
                            consentAccepted = if (isFailoverAction) n.consentAccepted else consentAccepted,
                            healthStatus = healthStatus,
                            updatedAt = Timestamp.now()
                        )
                    } else n
                }
            )
            appendAudit(next, actorName, "NODE", "تحديث حالة العقدة: $nodeName", "الحالة: $healthStatus", "INFO")
        }
    }

    override suspend fun deleteNode(nodeId: String, nodeName: String, actorName: String): Result<Unit> =
        mutate { snap ->
            appendAudit(
                snap.copy(nodes = snap.nodes.filterNot { it.id == nodeId }),
                actorName,
                "NODE",
                "حذف عقدة: $nodeName",
                "تم إلغاء تسجيل العقدة محلياً.",
                "WARNING"
            )
        }

    override suspend fun toggleRankDiscordSync(
        rankId: String,
        code: String,
        synced: Boolean,
        actorName: String
    ): Result<Unit> = mutate { snap ->
        val next = snap.copy(
            ranks = snap.ranks.map { r ->
                if (r.id == rankId) r.copy(discordSynced = synced, updatedAt = Timestamp.now()) else r
            }
        )
        appendAudit(next, actorName, "RANK", "مزامنة رتبة: $code", if (synced) "مفعّلة" else "موقوفة", "INFO")
    }

    override suspend fun seedStarterRmaBlueprint(actorName: String): Result<Unit> = mutate { snap ->
        val seeded = buildStarterBlueprint(snap.profile.displayName.ifBlank { actorName })
        appendAudit(
            snap.copy(
                servers = seeded.servers,
                ranks = seeded.ranks,
                bots = seeded.bots,
                nodes = if (snap.nodes.isEmpty()) seeded.nodes else snap.nodes
            ),
            actorName,
            "BLUEPRINT",
            "تهيئة مخطط RMA الكامل",
            "تم تجهيز ${seeded.servers.size} سيرفرات + ${seeded.ranks.size} رتبة + ${seeded.bots.size} بوتات محلياً.",
            "SUCCESS"
        )
    }

    override suspend fun saveAiMessage(
        sender: String,
        text: String,
        actionType: String?,
        planJson: String?,
        approvalState: String
    ): Result<String> {
        val id = "ai_${UUID.randomUUID().toString().take(8)}"
        val msg = AiMessage(
            id = id,
            userId = RMA_LOCAL_OPERATOR_UID,
            sender = sender,
            text = text.trim().take(4000).ifBlank { "..." },
            actionType = actionType?.take(40),
            planJson = planJson?.take(4000),
            approvalState = approvalState,
            createdAt = Timestamp.now()
        )
        return mutate { snap ->
            snap.copy(aiMessages = (snap.aiMessages + msg).takeLast(120))
        }.map { id }
    }

    override suspend fun updateAiApprovalState(msgId: String, state: String): Result<Unit> = mutate { snap ->
        snap.copy(
            aiMessages = snap.aiMessages.map { m ->
                if (m.id == msgId) m.copy(approvalState = state) else m
            }
        )
    }

    override suspend fun updateBotAuditSummary(
        botId: String,
        botName: String,
        summary: String,
        actorName: String
    ): Result<Unit> = mutate { snap ->
        val next = snap.copy(
            bots = snap.bots.map { b ->
                if (b.id == botId) b.copy(auditSummary = summary.take(600), updatedAt = Timestamp.now()) else b
            }
        )
        appendAudit(next, actorName, "DISCORD", "تقرير $botName", summary.take(300), "SUCCESS")
    }

    override suspend fun logAudit(
        actorName: String,
        category: String,
        title: String,
        detail: String,
        severity: String
    ): Result<Unit> = mutate { snap ->
        appendAudit(snap, actorName, category, title, detail, severity)
    }

    override suspend fun saveServerWorldProps(props: ServerWorldProps, actorName: String): Result<Unit> {
        val safeUrl = if (props.worldMapUrl.isBlank()) "" else (SlimeportHelpers.sanitizeMapUrl(props.worldMapUrl)
            ?: return Result.failure(IllegalArgumentException("رابط الخريطة يجب أن يبدأ بـ https:// أو http://")))
        val saved = props.copy(
            id = props.serverId,
            userId = RMA_LOCAL_OPERATOR_UID,
            worldMapUrl = safeUrl,
            updatedAt = Timestamp.now()
        )
        return mutate { snap ->
            appendAudit(
                snap.copy(worldProps = snap.worldProps + (props.serverId to saved)),
                actorName,
                "WORLD",
                "حفظ خصائص العالم",
                "keepInventory=${saved.keepInventory}, petRetention=${saved.petRetention}",
                "SUCCESS"
            )
        }
    }

    override suspend fun savePlayerCard(record: PlayerCardRecord, actorName: String): Result<Unit> {
        val cleanName = record.playerName.trim().take(32)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("اسم اللاعب مطلوب."))
        val id = record.id.ifBlank { "ply_${UUID.randomUUID().toString().take(8)}" }
        val saved = record.copy(
            id = id,
            userId = RMA_LOCAL_OPERATOR_UID,
            playerName = cleanName,
            createdAt = record.createdAt ?: Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        return mutate { snap ->
            val exists = snap.players.any { it.id == id }
            val nextPlayers = if (exists) {
                snap.players.map { if (it.id == id) saved else it }
            } else {
                listOf(saved) + snap.players
            }
            appendAudit(snap.copy(players = nextPlayers), actorName, "PLAYER", "حفظ بطاقة اللاعب: $cleanName", saved.platform, "INFO")
        }
    }

    override suspend fun deletePlayerCard(playerId: String, playerName: String, actorName: String): Result<Unit> =
        mutate { snap ->
            appendAudit(
                snap.copy(players = snap.players.filterNot { it.id == playerId }),
                actorName,
                "PLAYER",
                "حذف بطاقة اللاعب: $playerName",
                "تمت الإزالة محلياً.",
                "WARNING"
            )
        }

    override suspend fun restoreServersFromBackup(servers: List<HostingServer>, actorName: String): Result<Int> {
        val cleanList = servers.take(25).mapIndexed { idx, srv ->
            srv.copy(
                id = srv.id.ifBlank { "restored_${idx}_${UUID.randomUUID().toString().take(6)}" },
                userId = RMA_LOCAL_OPERATOR_UID,
                name = srv.name.trim().take(50).ifBlank { "RMA-Restored-${idx + 1}" },
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        }
        return mutate { snap ->
            val byId = LinkedHashMap<String, HostingServer>()
            cleanList.forEach { byId[it.id] = it }
            snap.servers.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
            appendAudit(
                snap.copy(servers = byId.values.toList()),
                actorName,
                "BACKUP",
                "استعادة نسخة احتياطية",
                "تمت استعادة ${cleanList.size} سيرفر محلياً.",
                "SUCCESS"
            )
        }.map { cleanList.size }
    }

    private fun appendAudit(
        snap: LocalRmaSnapshot,
        actorName: String,
        category: String,
        title: String,
        detail: String,
        severity: String
    ): LocalRmaSnapshot {
        val entry = AuditLogEntry(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            userId = RMA_LOCAL_OPERATOR_UID,
            actorName = actorName.ifBlank { "مالك RMA" },
            category = category,
            title = title.take(120),
            detail = detail.take(400),
            severity = severity,
            createdAt = Timestamp.now()
        )
        return snap.copy(auditLogs = (listOf(entry) + snap.auditLogs).take(100))
    }

    private suspend fun mutate(transform: (LocalRmaSnapshot) -> LocalRmaSnapshot): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val next = transform(state.value)
                    state.value = next
                    persistSnapshot(next)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Log.e(LOCAL_STORE_TAG, "Failed to save local state", e)
                    Result.failure(e)
                }
            }
        }

    private fun loadOrSeedInitialSnapshot(): LocalRmaSnapshot {
        if (storeFile.exists()) {
            try {
                return decodeSnapshot(storeFile.readText(Charsets.UTF_8))
            } catch (e: Exception) {
                Log.w(LOCAL_STORE_TAG, "Corrupted local store; re-seeding starter RMA blueprint", e)
            }
        }
        val seeded = buildStarterBlueprint("مالك RMA")
        try {
            persistSnapshot(seeded)
        } catch (e: Exception) {
            Log.w(LOCAL_STORE_TAG, "Could not persist initial local seed", e)
        }
        return seeded
    }

    private fun persistSnapshot(snap: LocalRmaSnapshot) {
        val tmp = File(storeFile.parentFile, "$LOCAL_STORE_FILE.tmp")
        tmp.writeText(encodeSnapshot(snap), Charsets.UTF_8)
        if (!tmp.renameTo(storeFile)) {
            storeFile.writeText(encodeSnapshot(snap), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun buildStarterBlueprint(ownerName: String): LocalRmaSnapshot {
        val now = Timestamp.now()
        val servers = listOf(
            HostingServer(
                id = "rma_lobby", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-Lobby",
                gameMode = "LOBBY", edition = "CROSSPLAY", software = "VELOCITY", mcVersion = "26.4.1",
                ramMb = 4096, cpuCores = 2, storageGb = 25, port = RMA_DEFAULT_JAVA_PORT,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "Geyser", "Floodgate", "ViaVersion", "ViaBackwards", "ViaRewind", "spark"),
                lastConsoleLine = "[RMA Engine] جاهز للتشغيل المباشر بدون تسجيل دخول.", createdAt = now, updatedAt = now
            ),
            HostingServer(
                id = "rma_survival", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-Survival",
                gameMode = "SURVIVAL", edition = "CROSSPLAY", software = "PURPUR", mcVersion = "26.4.1",
                ramMb = 8192, cpuCores = 4, storageGb = 60, port = 25566,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "WorldGuard", "Vault", "EssentialsX", "Chunky", "ViaVersion", "Geyser", "Floodgate"),
                lastConsoleLine = "[RMA Engine] Survival جاهز + دعم Java و Bedrock.", createdAt = now, updatedAt = now
            ),
            HostingServer(
                id = "rma_smp", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-SMP",
                gameMode = "SMP", edition = "CROSSPLAY", software = "PURPUR", mcVersion = "26.4.1",
                ramMb = 8192, cpuCores = 4, storageGb = 50, port = 25567,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "Vault", "spark", "ViaVersion", "Geyser", "Floodgate"),
                lastConsoleLine = "[RMA Engine] SMP جاهز للربط مع VPS أو التشغيل المحلي.", createdAt = now, updatedAt = now
            ),
            HostingServer(
                id = "rma_pvp", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-PvP",
                gameMode = "PVP", edition = "CROSSPLAY", software = "PAPER", mcVersion = "26.4.1",
                ramMb = 6144, cpuCores = 4, storageGb = 35, port = 25568,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "GrimAC", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"),
                lastConsoleLine = "[RMA Engine] PvP جاهز مع حماية GrimAC.", createdAt = now, updatedAt = now
            ),
            HostingServer(
                id = "rma_crystal", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-CrystalBox",
                gameMode = "CRYSTAL_BOX", edition = "CROSSPLAY", software = "PAPER", mcVersion = "26.4.1",
                ramMb = 6144, cpuCores = 4, storageGb = 35, port = 25569,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "WorldGuard", "GrimAC", "ViaVersion", "Geyser", "Floodgate"),
                lastConsoleLine = "[RMA Engine] Crystal Box جاهز للتجهيز.", createdAt = now, updatedAt = now
            ),
            HostingServer(
                id = "rma_mining", userId = RMA_LOCAL_OPERATOR_UID, name = "RMA-Mining",
                gameMode = "MINING", edition = "CROSSPLAY", software = "PURPUR", mcVersion = "26.4.1",
                ramMb = 6144, cpuCores = 3, storageGb = 45, port = 25570,
                hostAddress = RMA_DEFAULT_JAVA_IP, bedrockAddress = RMA_DEFAULT_BEDROCK_IP,
                bedrockPort = RMA_DEFAULT_BEDROCK_PORT, supportAllVersions = true,
                maxPlayers = RMA_HIGH_CAPACITY_PLAYERS, status = "STOPPED",
                plugins = listOf("LuckPerms", "Vault", "Chunky", "ViaVersion", "Geyser", "Floodgate"),
                lastConsoleLine = "[RMA Engine] Mining جاهز.", createdAt = now, updatedAt = now
            )
        )
        val ranks = RmaCatalog.defaultRanks.mapIndexed { idx, (code, colorHex, perms) ->
            RankConfig(
                id = "rank_${code.lowercase().replace(" ", "_")}",
                userId = RMA_LOCAL_OPERATOR_UID,
                code = code,
                displayName = code,
                colorHex = colorHex,
                priority = (RmaCatalog.defaultRanks.size - idx).toLong() * 10L,
                permissions = perms,
                gameScopes = listOf("ALL"),
                discordSynced = idx < 4,
                createdAt = now,
                updatedAt = now
            )
        }
        val bots = listOf(
            BotConfig(
                id = "bot_network", userId = RMA_LOCAL_OPERATOR_UID, botKey = "NETWORK_BOT",
                botName = "RMA NETWORK BOT", connectionState = "READY_FOR_WEBHOOK",
                monitoredChannels = listOf("server-status", "announcements", "updates"),
                auditSummary = "جاهز لإرسال التبليغات الرسمية فور لصق رابط Webhook في الإعدادات.",
                createdAt = now, updatedAt = now
            ),
            BotConfig(
                id = "bot_hosting", userId = RMA_LOCAL_OPERATOR_UID, botKey = "HOSTING_BOT",
                botName = "RMA HOSTING BOT", connectionState = "READY_FOR_WEBHOOK",
                monitoredChannels = listOf("hosting-status", "bot-logs", "backups"),
                auditSummary = "يراقب التشغيل والإطفاء والنسخ الاحتياطية.",
                createdAt = now, updatedAt = now
            ),
            BotConfig(
                id = "bot_manager", userId = RMA_LOCAL_OPERATOR_UID, botKey = "MANAGER_BOT",
                botName = "RMA Manager Bot", connectionState = "CONFIGURED",
                monitoredChannels = listOf("admin-logs", "staff-chat", "tickets"),
                auditSummary = "جاهز لتوليد تقارير فحص هيكل رومات Discord.",
                createdAt = now, updatedAt = now
            )
        )
        val member = RmaMember(
            id = RMA_LOCAL_OPERATOR_UID,
            userId = RMA_LOCAL_OPERATOR_UID,
            username = ownerName,
            usernameLower = ownerName.lowercase(),
            role = "OWNER",
            permissions = RmaPermissions.allSpecs.map { it.key },
            createdAt = now,
            updatedAt = now
        )
        return LocalRmaSnapshot(
            profile = UserProfile(
                id = RMA_LOCAL_OPERATOR_UID,
                userId = RMA_LOCAL_OPERATOR_UID,
                displayName = ownerName,
                preferredEdition = "CROSSPLAY",
                createdAt = now,
                updatedAt = now
            ),
            members = listOf(member),
            servers = servers,
            ranks = ranks,
            bots = bots,
            auditLogs = listOf(
                AuditLogEntry(
                    id = "aud_init",
                    userId = RMA_LOCAL_OPERATOR_UID,
                    actorName = ownerName,
                    category = "SYSTEM",
                    title = "تشغيل الوضع المباشر بدون تسجيل دخول",
                    detail = "كل بياناتك محفوظة محلياً على جهازك، والذكاء الاصطناعي وModrinth وDiscord يعملون بدون أي مفتاح API.",
                    severity = "SUCCESS",
                    createdAt = now
                )
            )
        )
    }

    private fun encodeSnapshot(snap: LocalRmaSnapshot): String {
        val root = JSONObject()
        root.put("profile", JSONObject().apply {
            put("displayName", snap.profile.displayName)
            put("preferredEdition", snap.profile.preferredEdition)
            put("engineEndpoint", snap.profile.engineEndpoint ?: "")
            put("vpsConnected", snap.profile.vpsConnected)
        })
        root.put("members", JSONArray().apply {
            snap.members.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("userId", m.userId); put("username", m.username)
                    put("role", m.role); put("permissions", JSONArray(m.permissions))
                })
            }
        })
        root.put("servers", JSONArray().apply {
            snap.servers.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("gameMode", s.gameMode)
                    put("edition", s.edition); put("mcVersion", s.mcVersion); put("software", s.software)
                    put("ramMb", s.ramMb); put("cpuCores", s.cpuCores); put("storageGb", s.storageGb)
                    put("port", s.port); put("hostAddress", s.hostAddress)
                    put("bedrockAddress", s.bedrockAddress); put("bedrockPort", s.bedrockPort)
                    put("supportAllVersions", s.supportAllVersions); put("maxPlayers", s.maxPlayers)
                    put("status", s.status); put("autoStartEnabled", s.autoStartEnabled)
                    put("autoStartTime", s.autoStartTime); put("autoStopEnabled", s.autoStopEnabled)
                    put("autoStopTime", s.autoStopTime); put("assignedNodeId", s.assignedNodeId ?: "")
                    put("plugins", JSONArray(s.plugins)); put("backupCount", s.backupCount)
                    put("lastConsoleLine", s.lastConsoleLine)
                })
            }
        })
        root.put("nodes", JSONArray().apply {
            snap.nodes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("nodeName", n.nodeName); put("ownerUsername", n.ownerUsername)
                    put("platform", n.platform); put("ramTotalGb", n.ramTotalGb); put("ramSharedGb", n.ramSharedGb)
                    put("cpuTotalCores", n.cpuTotalCores); put("cpuSharedCores", n.cpuSharedCores)
                    put("storageSharedGb", n.storageSharedGb); put("sharingEnabled", n.sharingEnabled)
                    put("consentAccepted", n.consentAccepted); put("healthStatus", n.healthStatus)
                    put("failoverPriority", n.failoverPriority)
                })
            }
        })
        root.put("ranks", JSONArray().apply {
            snap.ranks.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("code", r.code); put("displayName", r.displayName)
                    put("colorHex", r.colorHex); put("priority", r.priority)
                    put("permissions", JSONArray(r.permissions)); put("gameScopes", JSONArray(r.gameScopes))
                    put("discordSynced", r.discordSynced)
                })
            }
        })
        root.put("bots", JSONArray().apply {
            snap.bots.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("botKey", b.botKey); put("botName", b.botName)
                    put("connectionState", b.connectionState); put("monitoredChannels", JSONArray(b.monitoredChannels))
                    put("auditSummary", b.auditSummary)
                })
            }
        })
        root.put("auditLogs", JSONArray().apply {
            snap.auditLogs.take(100).forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("actorName", a.actorName); put("category", a.category)
                    put("title", a.title); put("detail", a.detail); put("severity", a.severity)
                })
            }
        })
        root.put("aiMessages", JSONArray().apply {
            snap.aiMessages.takeLast(120).forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("sender", m.sender); put("text", m.text)
                    put("actionType", m.actionType ?: ""); put("planJson", m.planJson ?: "")
                    put("approvalState", m.approvalState)
                })
            }
        })
        root.put("worldProps", JSONObject().apply {
            snap.worldProps.forEach { (k, p) ->
                put(k, JSONObject().apply {
                    put("serverId", p.serverId); put("difficulty", p.difficulty); put("gamemode", p.gamemode)
                    put("pvp", p.pvp); put("keepInventory", p.keepInventory); put("petRetention", p.petRetention)
                    put("allowFlight", p.allowFlight); put("whitelist", p.whitelist); put("hardcore", p.hardcore)
                    put("spawnProtection", p.spawnProtection); put("viewDistance", p.viewDistance)
                    put("simulationDistance", p.simulationDistance); put("motd", p.motd); put("worldMapUrl", p.worldMapUrl)
                })
            }
        })
        root.put("players", JSONArray().apply {
            snap.players.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("playerName", p.playerName); put("platform", p.platform)
                    put("serverName", p.serverName); put("rankLabel", p.rankLabel); put("status", p.status)
                    put("worldName", p.worldName); put("coordsText", p.coordsText); put("inventorySummary", p.inventorySummary)
                })
            }
        })
        return root.toString()
    }

    private fun decodeSnapshot(raw: String): LocalRmaSnapshot {
        val root = JSONObject(raw)
        val pObj = root.optJSONObject("profile")
        val profile = UserProfile(
            id = RMA_LOCAL_OPERATOR_UID,
            userId = RMA_LOCAL_OPERATOR_UID,
            displayName = pObj?.optString("displayName")?.ifBlank { "مالك RMA" } ?: "مالك RMA",
            preferredEdition = pObj?.optString("preferredEdition")?.ifBlank { "CROSSPLAY" } ?: "CROSSPLAY",
            engineEndpoint = pObj?.optString("engineEndpoint")?.ifBlank { null },
            vpsConnected = pObj?.optBoolean("vpsConnected", false) ?: false
        )
        fun JSONArray?.toStrings(): List<String> = if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

        val members = root.optJSONArray("members")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val name = o.optString("username", "مالك RMA")
                RmaMember(
                    id = o.optString("id", RMA_LOCAL_OPERATOR_UID),
                    userId = o.optString("userId", RMA_LOCAL_OPERATOR_UID),
                    username = name, usernameLower = name.lowercase(),
                    role = o.optString("role", "OWNER"),
                    permissions = o.optJSONArray("permissions").toStrings().ifEmpty { RmaPermissions.defaultHostPermissions }
                )
            }
        }.orEmpty()

        val servers = root.optJSONArray("servers")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HostingServer(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    name = o.optString("name"), gameMode = o.optString("gameMode", "SURVIVAL"),
                    edition = o.optString("edition", "CROSSPLAY"), mcVersion = o.optString("mcVersion", "26.4.1"),
                    software = o.optString("software", "PURPUR"), ramMb = o.optLong("ramMb", 4096),
                    cpuCores = o.optLong("cpuCores", 2), storageGb = o.optLong("storageGb", 25),
                    port = o.optLong("port", RMA_DEFAULT_JAVA_PORT),
                    hostAddress = o.optString("hostAddress", RMA_DEFAULT_JAVA_IP),
                    bedrockAddress = o.optString("bedrockAddress", RMA_DEFAULT_BEDROCK_IP),
                    bedrockPort = o.optLong("bedrockPort", RMA_DEFAULT_BEDROCK_PORT),
                    supportAllVersions = o.optBoolean("supportAllVersions", true),
                    maxPlayers = o.optLong("maxPlayers", RMA_HIGH_CAPACITY_PLAYERS),
                    status = o.optString("status", "STOPPED"),
                    autoStartEnabled = o.optBoolean("autoStartEnabled", false),
                    autoStartTime = o.optString("autoStartTime", "14:00"),
                    autoStopEnabled = o.optBoolean("autoStopEnabled", false),
                    autoStopTime = o.optString("autoStopTime", "02:00"),
                    assignedNodeId = o.optString("assignedNodeId").ifBlank { null },
                    plugins = o.optJSONArray("plugins").toStrings(),
                    backupCount = o.optLong("backupCount", 0),
                    lastConsoleLine = o.optString("lastConsoleLine")
                )
            }
        }.orEmpty()

        val nodes = root.optJSONArray("nodes")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HostingNode(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    nodeName = o.optString("nodeName"), ownerUsername = o.optString("ownerUsername", "مالك RMA"),
                    platform = o.optString("platform", "LINUX_VPS"),
                    ramTotalGb = o.optLong("ramTotalGb", 16), ramSharedGb = o.optLong("ramSharedGb", 8),
                    cpuTotalCores = o.optLong("cpuTotalCores", 8), cpuSharedCores = o.optLong("cpuSharedCores", 4),
                    storageSharedGb = o.optLong("storageSharedGb", 100),
                    sharingEnabled = o.optBoolean("sharingEnabled", false),
                    consentAccepted = o.optBoolean("consentAccepted", false),
                    healthStatus = o.optString("healthStatus", "STANDBY"),
                    failoverPriority = o.optLong("failoverPriority", 1)
                )
            }
        }.orEmpty()

        val ranks = root.optJSONArray("ranks")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RankConfig(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    code = o.optString("code"), displayName = o.optString("displayName"),
                    colorHex = o.optString("colorHex", "#94A3B8"), priority = o.optLong("priority", 10),
                    permissions = o.optJSONArray("permissions").toStrings(),
                    gameScopes = o.optJSONArray("gameScopes").toStrings(),
                    discordSynced = o.optBoolean("discordSynced", false)
                )
            }
        }.orEmpty()

        val bots = root.optJSONArray("bots")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BotConfig(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    botKey = o.optString("botKey"), botName = o.optString("botName"),
                    connectionState = o.optString("connectionState", "READY_FOR_WEBHOOK"),
                    monitoredChannels = o.optJSONArray("monitoredChannels").toStrings(),
                    auditSummary = o.optString("auditSummary")
                )
            }
        }.orEmpty()

        val auditLogs = root.optJSONArray("auditLogs")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AuditLogEntry(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    actorName = o.optString("actorName"), category = o.optString("category"),
                    title = o.optString("title"), detail = o.optString("detail"),
                    severity = o.optString("severity", "INFO")
                )
            }
        }.orEmpty()

        val aiMessages = root.optJSONArray("aiMessages")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AiMessage(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    sender = o.optString("sender", "USER"), text = o.optString("text"),
                    actionType = o.optString("actionType").ifBlank { null },
                    planJson = o.optString("planJson").ifBlank { null },
                    approvalState = o.optString("approvalState", "NONE")
                )
            }
        }.orEmpty()

        val worldProps = mutableMapOf<String, ServerWorldProps>()
        root.optJSONObject("worldProps")?.let { obj ->
            obj.keys().forEach { key ->
                val o = obj.getJSONObject(key)
                worldProps[key] = ServerWorldProps(
                    id = key, serverId = o.optString("serverId", key), userId = RMA_LOCAL_OPERATOR_UID,
                    difficulty = o.optString("difficulty", "normal"), gamemode = o.optString("gamemode", "survival"),
                    pvp = o.optBoolean("pvp", true), keepInventory = o.optBoolean("keepInventory", true),
                    petRetention = o.optBoolean("petRetention", true), allowFlight = o.optBoolean("allowFlight", false),
                    whitelist = o.optBoolean("whitelist", false), hardcore = o.optBoolean("hardcore", false),
                    spawnProtection = o.optLong("spawnProtection", 16), viewDistance = o.optLong("viewDistance", 8),
                    simulationDistance = o.optLong("simulationDistance", 6), motd = o.optString("motd"),
                    worldMapUrl = o.optString("worldMapUrl")
                )
            }
        }

        val players = root.optJSONArray("players")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PlayerCardRecord(
                    id = o.optString("id"), userId = RMA_LOCAL_OPERATOR_UID,
                    playerName = o.optString("playerName"), platform = o.optString("platform", "JAVA"),
                    serverName = o.optString("serverName"), rankLabel = o.optString("rankLabel", "MEMBER"),
                    status = o.optString("status", "OFFLINE"), worldName = o.optString("worldName", "world"),
                    coordsText = o.optString("coordsText"), inventorySummary = o.optString("inventorySummary")
                )
            }
        }.orEmpty()

        return LocalRmaSnapshot(profile, members, servers, nodes, ranks, bots, auditLogs, aiMessages, worldProps, players)
    }
}
