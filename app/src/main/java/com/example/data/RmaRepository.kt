package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RmaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : RmaDataGateway {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
    }

    override fun isCurrentUserSuperOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email?.lowercase() == RMA_OWNER_EMAIL.lowercase()
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun membersCol() = db.collection("rmaMembers")
    private fun serversCol() = db.collection("rmaServers")
    private fun nodesCol() = db.collection("rmaNodes")
    private fun ranksCol() = db.collection("rmaRanks")
    private fun botsCol() = db.collection("rmaBots")
    private fun auditCol() = db.collection("rmaAuditLogs")
    private fun serverPropsCol() = db.collection("rmaServerProps")
    private fun playersCol() = db.collection("rmaPlayers")

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeMyMember(userId: String): Flow<RmaMember?> = flow {
        val path = "rmaMembers/$userId"
        emitAll(
            membersCol().document(userId).snapshots()
                .map { snap -> snap.toObject(RmaMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeAllMembers(expectedUid: String): Flow<List<RmaMember>> = flow {
        val path = "rmaMembers"
        emitAll(
            membersCol()
                .orderBy("usernameLower", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(RmaMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override fun observeServers(expectedUid: String): Flow<List<HostingServer>> = flow {
        val path = "rmaServers"
        emitAll(
            serversCol()
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(HostingServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override fun observeNodes(expectedUid: String): Flow<List<HostingNode>> = flow {
        val path = "rmaNodes"
        emitAll(
            nodesCol()
                .orderBy("failoverPriority", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(HostingNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override fun observeRanks(expectedUid: String): Flow<List<RankConfig>> = flow {
        val path = "rmaRanks"
        emitAll(
            ranksCol()
                .orderBy("priority", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(RankConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override fun observeAuditLogs(expectedUid: String): Flow<List<AuditLogEntry>> = flow {
        val path = "rmaAuditLogs"
        emitAll(
            auditCol()
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override fun observeAiMessages(userId: String): Flow<List<AiMessage>> = flow {
        val path = "users/$userId/aiHistory"
        emitAll(
            userDoc(userId).collection("aiHistory")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeBots(expectedUid: String): Flow<List<BotConfig>> = flow {
        val path = "rmaBots"
        emitAll(
            botsCol()
                .snapshots()
                .map { snap -> snap.toObjects(BotConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    private fun logIfActiveFirestoreError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(firestoreError, op, path)
        }
    }

    override suspend fun ensureUserAndMember(displayName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifBlank { "RMA Player" }.let {
                if (it.length < 2) "${it}_" else it
            }.take(40)

            val profileRef = userDoc(uid)
            path = profileRef.path
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                profileRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "preferredEdition" to "CROSSPLAY",
                        "vpsConnected" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val memberRef = membersCol().document(uid)
            path = memberRef.path
            val memberSnap = memberRef.get().await()
            if (!memberSnap.exists()) {
                val superOwner = isCurrentUserSuperOwner()
                val role = if (superOwner) "OWNER" else "HOST_PLAYER"
                val perms = if (superOwner) {
                    RmaPermissions.allSpecs.map { it.key }.distinct()
                } else {
                    RmaPermissions.defaultHostPermissions
                }
                memberRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to safeName,
                        "usernameLower" to safeName.lowercase(),
                        "role" to role,
                        "permissions" to perms,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMyUsername(newUsername: String): Result<String> {
        var path = "rmaMembers/unknown"
        return try {
            val uid = requireUserId()
            val clean = newUsername.trim().take(40)
            require(clean.length >= 2) { "يجب أن يكون الاسم حرفين على الأقل." }

            val memberRef = membersCol().document(uid)
            path = memberRef.path
            memberRef.update(
                mapOf(
                    "username" to clean,
                    "usernameLower" to clean.lowercase(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val profileRef = userDoc(uid)
            path = profileRef.path
            profileRef.update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMemberPermissions(
        targetMember: RmaMember,
        extraPermissions: Set<String>,
        actorName: String
    ): Result<Unit> {
        var path = "rmaMembers/${targetMember.userId}"
        return try {
            requireUserId()
            require(isCurrentUserSuperOwner()) { "رئيس السيرفر فقط يمكنه تعديل صلاحيات الحسابات." }
            require(targetMember.role != "OWNER") { "لا يمكن تقليص صلاحيات حساب رئيس السيرفر." }

            val cleanExtras = extraPermissions.filter { key ->
                RmaPermissions.grantableSpecs.any { it.key == key }
            }
            val finalPerms = (RmaPermissions.defaultHostPermissions + cleanExtras).distinct()
            val newRole = if (cleanExtras.isNotEmpty()) "DELEGATED" else "HOST_PLAYER"

            val ref = membersCol().document(targetMember.userId)
            path = ref.path
            ref.update(
                mapOf(
                    "role" to newRole,
                    "permissions" to finalPerms,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logAudit(
                actorName = actorName,
                category = "PERMISSION",
                title = "تحديث صلاحيات: ${targetMember.username}",
                detail = if (cleanExtras.isEmpty()) {
                    "إرجاع إلى الصلاحيات الافتراضية (تشغيل + استضافة جهازه)."
                } else {
                    "الصلاحيات الممنوحة: ${cleanExtras.joinToString(", ") { RmaPermissions.labelFor(it) }}"
                },
                severity = "WARNING"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateEngineEndpoint(endpoint: String, actorName: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            require(isCurrentUserSuperOwner()) { "رئيس السيرفر فقط يمكنه ربط أو تعديل محرك RMA Engine." }
            val clean = endpoint.trim().take(200)
            require(clean.isEmpty() || clean.startsWith("https://")) {
                "يجب أن يبدأ رابط RMA Engine بـ https://"
            }
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "engineEndpoint" to clean,
                    "vpsConnected" to clean.isNotEmpty(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(
                actorName = actorName,
                category = "SERVER",
                title = if (clean.isNotEmpty()) "تحديث رابط محرك RMA Engine" else "فصل رابط محرك RMA Engine",
                detail = clean.ifEmpty { "تم التحويل لوضع التخطيط وإدارة الإعدادات فقط." },
                severity = "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addServer(server: HostingServer, actorName: String): Result<Unit> {
        var path = "rmaServers"
        return try {
            val uid = requireUserId()
            val ref = serversCol().document()
            path = ref.path
            val safeName = server.name.trim().take(50)
            require(safeName.length >= 2) { "اسم السيرفر يجب أن يكون حرفين على الأقل." }
            require(Regex("^[0-2][0-9]:[0-5][0-9]$").matches(server.autoStartTime)) { "صيغة وقت التشغيل غير صحيحة." }
            require(Regex("^[0-2][0-9]:[0-5][0-9]$").matches(server.autoStopTime)) { "صيغة وقت الإطفاء غير صحيحة." }

            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "gameMode" to server.gameMode,
                "edition" to server.edition,
                "mcVersion" to server.mcVersion.trim().take(20),
                "software" to server.software,
                "ramMb" to server.ramMb.coerceIn(512L, 65536L),
                "cpuCores" to server.cpuCores.coerceIn(1L, 32L),
                "storageGb" to server.storageGb.coerceIn(5L, 1000L),
                "port" to server.port.coerceIn(1024L, 65535L),
                "hostAddress" to server.hostAddress.trim().take(120).ifBlank { RMA_DEFAULT_JAVA_IP },
                "bedrockAddress" to server.bedrockAddress.trim().take(120).ifBlank { RMA_DEFAULT_BEDROCK_IP },
                "bedrockPort" to server.bedrockPort.coerceIn(1024L, 65535L),
                "supportAllVersions" to server.supportAllVersions,
                "maxPlayers" to server.maxPlayers.coerceIn(1L, 100_000L),
                "status" to server.status,
                "autoStartEnabled" to server.autoStartEnabled,
                "autoStartTime" to server.autoStartTime,
                "autoStopEnabled" to server.autoStopEnabled,
                "autoStopTime" to server.autoStopTime,
                "assignedNodeId" to server.assignedNodeId,
                "plugins" to server.plugins.take(25),
                "backupCount" to server.backupCount.coerceIn(0L, 500L),
                "lastConsoleLine" to server.lastConsoleLine.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            ref.set(payload).await()
            logAudit(actorName, "SERVER", "إنشاء سيرفر: $safeName", "${server.software} • ${server.edition} • ${server.ramMb}MB RAM", "SUCCESS")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateServerStatusAndConsole(
        serverId: String,
        newStatus: String,
        consoleLine: String,
        incrementBackup: Boolean
    ): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            val ref = serversCol().document(serverId)
            path = ref.path
            val updates = if (incrementBackup) {
                mapOf(
                    "backupCount" to FieldValue.increment(1L),
                    "lastConsoleLine" to consoleLine.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "status" to newStatus,
                    "lastConsoleLine" to consoleLine.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateServerSchedule(
        serverId: String,
        autoStartEnabled: Boolean,
        autoStartTime: String,
        autoStopEnabled: Boolean,
        autoStopTime: String,
        actorName: String
    ): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            require(Regex("^[0-2][0-9]:[0-5][0-9]$").matches(autoStartTime)) { "صيغة وقت التشغيل مثل 14:00" }
            require(Regex("^[0-2][0-9]:[0-5][0-9]$").matches(autoStopTime)) { "صيغة وقت الإطفاء مثل 02:00" }
            val ref = serversCol().document(serverId)
            path = ref.path
            ref.update(
                mapOf(
                    "autoStartEnabled" to autoStartEnabled,
                    "autoStartTime" to autoStartTime,
                    "autoStopEnabled" to autoStopEnabled,
                    "autoStopTime" to autoStopTime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(
                actorName,
                "SCHEDULE",
                "تحديث الجدولة التلقائية",
                "تشغيل: ${if (autoStartEnabled) autoStartTime else "معطل"} • إطفاء: ${if (autoStopEnabled) autoStopTime else "معطل"}",
                "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addPluginToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginName: String,
        actorName: String
    ): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            val cleanPlugin = pluginName.trim().take(40)
            require(cleanPlugin.isNotEmpty()) { "اسم الإضافة فارغ" }
            val merged = (existingPlugins + cleanPlugin).distinct().take(25)
            val ref = serversCol().document(serverId)
            path = ref.path
            ref.update(
                mapOf(
                    "plugins" to merged,
                    "lastConsoleLine" to "[RMA Engine] تمت إضافة $cleanPlugin لقائمة التثبيت.",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, "SERVER", "إضافة Plugin: $cleanPlugin", "تمت إضافته لملف التهيئة", "SUCCESS")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addPluginsToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginNames: List<String>,
        actorName: String
    ): Result<Pair<Int, Int>> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            val cleanCandidates = pluginNames
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .filterNot { candidate -> hasPluginInstalled(existingPlugins, candidate) }
                .distinctBy { it.lowercase() }
            if (cleanCandidates.isEmpty()) {
                return Result.success(0 to 0)
            }
            val remainingSlots = (RMA_MAX_PLUGINS_PER_SERVER - existingPlugins.size).coerceAtLeast(0)
            if (remainingSlots == 0) {
                return Result.failure(IllegalStateException("وصل السيرفر للحد الأقصى ($RMA_MAX_PLUGINS_PER_SERVER إضافة)."))
            }
            val toAdd = cleanCandidates.take(remainingSlots)
            val skipped = (cleanCandidates.size - toAdd.size).coerceAtLeast(0)
            val merged = (existingPlugins + toAdd).distinct().take(RMA_MAX_PLUGINS_PER_SERVER)
            val ref = serversCol().document(serverId)
            path = ref.path
            val summary = toAdd.take(4).joinToString("، ") + if (toAdd.size > 4) " +${toAdd.size - 4}" else ""
            ref.update(
                mapOf(
                    "plugins" to merged,
                    "lastConsoleLine" to "[Slimeport Pack] تمت إضافة ${toAdd.size} إضافة ناقصة: $summary".take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(
                actorName,
                "SERVER",
                "تثبيت ${toAdd.size} إضافات ناقصة",
                "قائمة Slimeport: $summary".take(500),
                "SUCCESS"
            )
            Result.success(toAdd.size to skipped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun assignServerNode(serverId: String, nodeId: String, status: String, note: String): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            val ref = serversCol().document(serverId)
            path = ref.path
            ref.update(
                mapOf(
                    "assignedNodeId" to nodeId.take(128),
                    "status" to status,
                    "lastConsoleLine" to note.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteServer(serverId: String, serverName: String, actorName: String): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            val ref = serversCol().document(serverId)
            path = ref.path
            ref.delete().await()
            logAudit(actorName, "SERVER", "حذف سيرفر: $serverName", "تم حذف السجل من لوحة RMA Hosting", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun replaceServerBundle(
        serverId: String,
        oldName: String,
        bundle: HostingServer,
        resetBackups: Boolean,
        actorName: String
    ): Result<Unit> {
        var path = "rmaServers/$serverId"
        return try {
            requireUserId()
            require(isCurrentUserSuperOwner()) { "رئيس السيرفر فقط يمكنه استبدال بيانات السيرفر بحزمة جديدة." }
            val safeName = bundle.name.trim().take(50)
            require(safeName.length >= 2) { "اسم الحزمة/السيرفر يجب أن يكون حرفين على الأقل." }
            val ref = serversCol().document(serverId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "name" to safeName,
                "gameMode" to bundle.gameMode,
                "edition" to bundle.edition,
                "mcVersion" to bundle.mcVersion.trim().take(20).ifBlank { "26.4.1" },
                "software" to bundle.software,
                "ramMb" to bundle.ramMb.coerceIn(512L, 65536L),
                "cpuCores" to bundle.cpuCores.coerceIn(1L, 32L),
                "storageGb" to bundle.storageGb.coerceIn(5L, 1000L),
                "port" to bundle.port.coerceIn(1024L, 65535L),
                "hostAddress" to bundle.hostAddress.trim().take(120).ifBlank { RMA_DEFAULT_JAVA_IP },
                "bedrockAddress" to bundle.bedrockAddress.trim().take(120).ifBlank { RMA_DEFAULT_BEDROCK_IP },
                "bedrockPort" to bundle.bedrockPort.coerceIn(1024L, 65535L),
                "supportAllVersions" to bundle.supportAllVersions,
                "maxPlayers" to bundle.maxPlayers.coerceIn(1L, 100_000L),
                "status" to "STOPPED",
                "plugins" to bundle.plugins.take(25),
                "lastConsoleLine" to "[RMA Engine] تم استبدال ($oldName) بحزمة جديدة: $safeName (${bundle.software} • ${bundle.gameMode}).",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetBackups) {
                updates["backupCount"] = 0L
            }
            ref.update(updates).await()
            logAudit(
                actorName = actorName,
                category = "SERVER",
                title = "استبدال سيرفر بحزمة جديدة: $oldName → $safeName",
                detail = "${bundle.gameMode} • ${bundle.software} ${bundle.mcVersion} • ${bundle.ramMb}MB RAM • ${bundle.plugins.size} إضافة",
                severity = "WARNING"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addNode(node: HostingNode, ownerUsername: String): Result<Unit> {
        var path = "rmaNodes"
        return try {
            val uid = requireUserId()
            val safeName = node.nodeName.trim().take(50)
            val safeOwner = ownerUsername.trim().ifBlank { "RMA Host" }.let {
                if (it.length < 2) "${it}_" else it
            }.take(40)
            require(safeName.length >= 2) { "اسم الجهاز يجب أن يكون حرفين على الأقل." }
            require(!node.sharingEnabled || node.consentAccepted) { "يجب الموافقة الصريحة قبل تفعيل مشاركة الموارد." }
            val ref = nodesCol().document()
            path = ref.path
            val totalRam = node.ramTotalGb.coerceIn(1L, 512L)
            val totalCpu = node.cpuTotalCores.coerceIn(1L, 128L)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "nodeName" to safeName,
                    "ownerUsername" to safeOwner,
                    "platform" to node.platform,
                    "ramTotalGb" to totalRam,
                    "ramSharedGb" to node.ramSharedGb.coerceIn(0L, totalRam),
                    "cpuTotalCores" to totalCpu,
                    "cpuSharedCores" to node.cpuSharedCores.coerceIn(0L, totalCpu),
                    "storageSharedGb" to node.storageSharedGb.coerceIn(0L, 10000L),
                    "sharingEnabled" to node.sharingEnabled,
                    "consentAccepted" to node.consentAccepted,
                    "healthStatus" to node.healthStatus,
                    "failoverPriority" to node.failoverPriority.coerceIn(1L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(safeOwner, "NODE", "تسجيل عقدة استضافة: $safeName", "${node.platform} • ${node.ramSharedGb}GB RAM مشاركة", "SUCCESS")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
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
        var path = "rmaNodes/$nodeId"
        return try {
            requireUserId()
            require(!sharingEnabled || consentAccepted) { "يلزم تأكيد موافقة صاحب الجهاز لتشغيل المشاركة." }
            val ref = nodesCol().document(nodeId)
            path = ref.path
            val updates = if (isFailoverAction) {
                mapOf(
                    "sharingEnabled" to sharingEnabled,
                    "healthStatus" to healthStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "sharingEnabled" to sharingEnabled,
                    "consentAccepted" to consentAccepted,
                    "healthStatus" to healthStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            ref.update(updates).await()
            logAudit(
                actorName,
                "NODE",
                if (sharingEnabled) "تشغيل مشاركة: $nodeName" else "إيقاف مشاركة: $nodeName",
                "الحالة الحالية: $healthStatus",
                if (healthStatus == "OFFLINE") "CRITICAL" else "INFO"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteNode(nodeId: String, nodeName: String, actorName: String): Result<Unit> {
        var path = "rmaNodes/$nodeId"
        return try {
            requireUserId()
            val ref = nodesCol().document(nodeId)
            path = ref.path
            ref.delete().await()
            logAudit(actorName, "NODE", "إلغاء تسجيل عقدة: $nodeName", "تم سحب الجهاز بأمان من قائمة الاستضافة.", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleRankDiscordSync(rankId: String, code: String, synced: Boolean, actorName: String): Result<Unit> {
        var path = "rmaRanks/$rankId"
        return try {
            requireUserId()
            val ref = ranksCol().document(rankId)
            path = ref.path
            ref.update(
                mapOf(
                    "discordSynced" to synced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, "RANK", "تغيير مزامنة رتبة $code", if (synced) "تم تفعيل مزامنة Discord" else "تم إيقاف مزامنة Discord", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun seedStarterRmaBlueprint(actorName: String): Result<Unit> {
        var path = "rmaBlueprint"
        return try {
            val uid = requireUserId()
            require(isCurrentUserSuperOwner()) { "رئيس السيرفر فقط يمكنه تهيئة مخطط الشبكة الرئيسي." }
            val batch = db.batch()

            RmaCatalog.defaultRanks.forEachIndexed { idx, (code, colorHex, perms) ->
                val docRef = ranksCol().document("rank_${code.lowercase().replace(" ", "_").replace("-", "_")}")
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "code" to code,
                        "displayName" to code,
                        "colorHex" to colorHex,
                        "priority" to (120L - idx * 10L),
                        "permissions" to perms,
                        "gameScopes" to listOf("ALL"),
                        "discordSynced" to (idx < 8),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val bots = listOf(
                Triple("NETWORK_BOT", "RMA NETWORK BOT", listOf("welcome", "server-status", "tickets", "player-reports", "survival", "smp", "pvp", "crystal-box", "mining")),
                Triple("HOSTING_BOT", "RMA HOSTING BOT", listOf("hosting-status", "bot-logs", "technical-support", "admin-logs")),
                Triple("MANAGER_BOT", "RMA MANAGER BOT", listOf("bot-commands", "bot-logs", "staff-chat", "admin-logs"))
            )
            bots.forEach { (key, name, channels) ->
                val docRef = botsCol().document("bot_${key.lowercase()}")
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "botKey" to key,
                        "botName" to name,
                        "connectionState" to "READY_FOR_TOKEN",
                        "monitoredChannels" to channels,
                        "auditSummary" to "جاهز للربط مع $RMA_DISCORD_INVITE_URL بعد إضافة DISCORD_BOT_TOKEN على خادم VPS.",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val presets = listOf(
                HostingServer(name = "RMA-Lobby", gameMode = "LOBBY", edition = "CROSSPLAY", software = "VELOCITY", ramMb = 8192, cpuCores = 8, storageGb = 30, port = 25565, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 100_000, plugins = listOf("Geyser", "Floodgate", "ViaVersion", "ViaBackwards", "ViaRewind", "LuckPerms", "spark")),
                HostingServer(name = "RMA-Survival", gameMode = "SURVIVAL", edition = "CROSSPLAY", software = "PURPUR", ramMb = 8192, cpuCores = 6, storageGb = 60, port = 25566, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 250, autoStartEnabled = true, autoStartTime = "13:00", autoStopEnabled = true, autoStopTime = "03:00", plugins = listOf("LuckPerms", "Vault", "GriefPrevention", "EssentialsX", "spark", "Chunky", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate")),
                HostingServer(name = "RMA-SMP", gameMode = "SMP", edition = "CROSSPLAY", software = "PAPER", ramMb = 8192, cpuCores = 4, storageGb = 50, port = 25567, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 200, autoStartEnabled = true, autoStartTime = "14:00", autoStopEnabled = true, autoStopTime = "02:00", plugins = listOf("LuckPerms", "Clans", "CoreProtect", "spark", "Chunky", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate")),
                HostingServer(name = "RMA-PvP", gameMode = "PVP", edition = "CROSSPLAY", software = "PURPUR", ramMb = 6144, cpuCores = 4, storageGb = 30, port = 25568, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 200, plugins = listOf("LuckPerms", "Duels", "StrikePractice", "spark", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate")),
                HostingServer(name = "RMA-Crystal", gameMode = "CRYSTAL_BOX", edition = "CROSSPLAY", software = "PURPUR", ramMb = 6144, cpuCores = 4, storageGb = 30, port = 25569, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 200, plugins = listOf("LuckPerms", "WorldGuard", "FastAsyncWorldEdit", "spark", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate")),
                HostingServer(name = "RMA-Mining", gameMode = "MINING", edition = "CROSSPLAY", software = "PAPER", ramMb = 6144, cpuCores = 4, storageGb = 40, port = 25570, bedrockPort = 19132, supportAllVersions = true, maxPlayers = 150, plugins = listOf("LuckPerms", "PrisonMines", "ShopGUIPlus", "spark", "Chunky", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"))
            )
            presets.forEachIndexed { idx, srv ->
                val docRef = serversCol().document("srv_blueprint_$idx")
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to srv.name,
                        "gameMode" to srv.gameMode,
                        "edition" to srv.edition,
                        "mcVersion" to srv.mcVersion,
                        "software" to srv.software,
                        "ramMb" to srv.ramMb,
                        "cpuCores" to srv.cpuCores,
                        "storageGb" to srv.storageGb,
                        "port" to srv.port,
                        "hostAddress" to srv.hostAddress,
                        "bedrockAddress" to srv.bedrockAddress,
                        "bedrockPort" to srv.bedrockPort,
                        "supportAllVersions" to srv.supportAllVersions,
                        "maxPlayers" to srv.maxPlayers,
                        "status" to "STOPPED",
                        "autoStartEnabled" to srv.autoStartEnabled,
                        "autoStartTime" to srv.autoStartTime,
                        "autoStopEnabled" to srv.autoStopEnabled,
                        "autoStopTime" to srv.autoStopTime,
                        "plugins" to srv.plugins,
                        "backupCount" to 0L,
                        "lastConsoleLine" to "[RMA Blueprint] ${srv.maxPlayers} لاعب • Java ${srv.hostAddress}:${srv.port} • Bedrock ${srv.bedrockAddress}:${srv.bedrockPort} • يدعم كل التحديثات.",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val logRef = auditCol().document()
            batch.set(
                logRef,
                mapOf(
                    "userId" to uid,
                    "actorName" to actorName.trim().ifBlank { "OWNER" }.take(60),
                    "category" to "SERVER",
                    "title" to "تهيئة مخطط RMA Network المشترك",
                    "detail" to "تمت إضافة 6 سيرفرات (Lobby + 5 ألعاب) و12 رتبة و3 بوتات Discord متاحة للشبكة.",
                    "severity" to "SUCCESS",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveAiMessage(
        sender: String,
        text: String,
        actionType: String?,
        planJson: String?,
        approvalState: String
    ): Result<String> {
        var path = "users/unknown/aiHistory"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("aiHistory").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "sender" to sender,
                "text" to text.trim().take(4000).ifBlank { "..." },
                "actionType" to actionType?.take(40),
                "planJson" to planJson?.take(4000),
                "approvalState" to approvalState,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateAiApprovalState(msgId: String, state: String): Result<Unit> {
        var path = "users/unknown/aiHistory/$msgId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("aiHistory").document(msgId)
            path = ref.path
            ref.update("approvalState", state).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateBotAuditSummary(botId: String, botName: String, summary: String, actorName: String): Result<Unit> {
        var path = "rmaBots/$botId"
        return try {
            requireUserId()
            val ref = botsCol().document(botId)
            path = ref.path
            ref.update(
                mapOf(
                    "auditSummary" to summary.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, "DISCORD", "تحديث تقرير $botName", summary.take(200), "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun logAudit(actorName: String, category: String, title: String, detail: String, severity: String): Result<Unit> {
        var path = "rmaAuditLogs"
        return try {
            val uid = requireUserId()
            val ref = auditCol().document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "actorName" to actorName.trim().ifBlank { "RMA Operator" }.take(60),
                    "category" to category,
                    "title" to title.trim().take(100),
                    "detail" to detail.trim().take(500),
                    "severity" to severity,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override fun observeServerProps(expectedUid: String): Flow<Map<String, ServerWorldProps>> = flow {
        val path = "rmaServerProps"
        emitAll(
            serverPropsCol()
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServerWorldProps::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.serverId.ifBlank { it.id } }
                }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override suspend fun saveServerWorldProps(props: ServerWorldProps, actorName: String): Result<Unit> {
        var path = "rmaServerProps/${props.serverId}"
        return try {
            val uid = requireUserId()
            val safeId = props.serverId.trim().take(128)
            require(safeId.isNotEmpty()) { "معرف السيرفر غير صالح." }
            val safeMapUrl = if (props.worldMapUrl.isBlank()) "" else {
                SlimeportHelpers.sanitizeMapUrl(props.worldMapUrl)
                    ?: return Result.failure(IllegalArgumentException("رابط الخريطة يجب أن يبدأ بـ https:// أو http://"))
            }
            val ref = serverPropsCol().document(safeId)
            path = ref.path
            ref.set(
                mapOf(
                    "serverId" to safeId,
                    "userId" to uid,
                    "difficulty" to props.difficulty.takeIf { it in setOf("peaceful", "easy", "normal", "hard") }.orEmpty().ifEmpty { "normal" },
                    "gamemode" to props.gamemode.takeIf { it in setOf("survival", "creative", "adventure", "spectator") }.orEmpty().ifEmpty { "survival" },
                    "pvp" to props.pvp,
                    "keepInventory" to props.keepInventory,
                    "petRetention" to props.petRetention,
                    "allowFlight" to props.allowFlight,
                    "whitelist" to props.whitelist,
                    "hardcore" to props.hardcore,
                    "spawnProtection" to props.spawnProtection.coerceIn(0L, 256L),
                    "viewDistance" to props.viewDistance.coerceIn(4L, 16L),
                    "simulationDistance" to props.simulationDistance.coerceIn(4L, 12L),
                    "motd" to props.motd.trim().take(120),
                    "worldMapUrl" to safeMapUrl.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, "SERVER", "تحديث خصائص العالم", "difficulty=${props.difficulty}, keepInv=${props.keepInventory}, petRetention=${props.petRetention}", "SUCCESS")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observePlayers(expectedUid: String): Flow<List<PlayerCardRecord>> = flow {
        val path = "rmaPlayers"
        emitAll(
            playersCol()
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(PlayerCardRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logIfActiveFirestoreError(error, OperationType.LIST, path, expectedUid)
                    throw error
                }
        )
    }

    override suspend fun savePlayerCard(record: PlayerCardRecord, actorName: String): Result<Unit> {
        var path = "rmaPlayers"
        return try {
            val uid = requireUserId()
            val cleanName = record.playerName.trim().take(32)
            require(cleanName.length >= 2) { "اسم اللاعب يجب أن يكون حرفين على الأقل." }
            val isNew = record.id.isBlank()
            val ref = if (isNew) playersCol().document() else playersCol().document(record.id)
            path = ref.path
            val data = mapOf(
                "userId" to if (isNew) uid else record.userId.ifBlank { uid },
                "playerName" to cleanName,
                "platform" to if (record.platform == "BEDROCK") "BEDROCK" else "JAVA",
                "serverName" to record.serverName.trim().take(50),
                "rankLabel" to record.rankLabel.trim().ifBlank { "MEMBER" }.take(24),
                "status" to if (record.status == "ONLINE") "ONLINE" else "OFFLINE",
                "worldName" to record.worldName.trim().ifBlank { "world" }.take(40),
                "coordsText" to record.coordsText.trim().take(60),
                "inventorySummary" to record.inventorySummary.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                ref.set(data + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(data.filterKeys { it != "userId" }).await()
            }
            logAudit(actorName, "SERVER", "بطاقة لاعب: $cleanName", "تحديث بيانات اللاعب (${record.platform})", "INFO")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (record.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePlayerCard(playerId: String, playerName: String, actorName: String): Result<Unit> {
        var path = "rmaPlayers/$playerId"
        return try {
            requireUserId()
            val ref = playersCol().document(playerId)
            path = ref.path
            ref.delete().await()
            logAudit(actorName, "SERVER", "حذف بطاقة لاعب: $playerName", "تم حذف السجل من بطاقات اللاعبين", "WARNING")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun restoreServersFromBackup(servers: List<HostingServer>, actorName: String): Result<Int> {
        var path = "rmaServers"
        return try {
            val uid = requireUserId()
            require(isCurrentUserSuperOwner()) { "رئيس السيرفر فقط يمكنه استعادة النسخ الاحتياطية." }
            var restored = 0
            servers.take(20).forEach { srv ->
                val ref = serversCol().document()
                path = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to srv.name.trim().take(50),
                        "gameMode" to srv.gameMode,
                        "edition" to srv.edition,
                        "mcVersion" to srv.mcVersion.take(20),
                        "software" to srv.software,
                        "ramMb" to srv.ramMb.coerceIn(512L, 65536L),
                        "cpuCores" to srv.cpuCores.coerceIn(1L, 32L),
                        "storageGb" to srv.storageGb.coerceIn(5L, 1000L),
                        "port" to srv.port.coerceIn(1024L, 65535L),
                        "hostAddress" to srv.hostAddress.take(120),
                        "bedrockAddress" to srv.bedrockAddress.take(120),
                        "bedrockPort" to srv.bedrockPort.coerceIn(1024L, 65535L),
                        "supportAllVersions" to srv.supportAllVersions,
                        "maxPlayers" to srv.maxPlayers.coerceIn(1L, RMA_HIGH_CAPACITY_PLAYERS),
                        "status" to "STOPPED",
                        "autoStartEnabled" to srv.autoStartEnabled,
                        "autoStartTime" to srv.autoStartTime,
                        "autoStopEnabled" to srv.autoStopEnabled,
                        "autoStopTime" to srv.autoStopTime,
                        "plugins" to srv.plugins.take(RMA_MAX_PLUGINS_PER_SERVER),
                        "backupCount" to 1L,
                        "lastConsoleLine" to srv.lastConsoleLine.take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                restored++
            }
            logAudit(actorName, "SERVER", "استعادة نسخة احتياطية", "تمت استعادة $restored سيرفر من ملف JSON", "SUCCESS")
            Result.success(restored)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
