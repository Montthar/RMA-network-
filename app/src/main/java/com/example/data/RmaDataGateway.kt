package com.example.data

import kotlinx.coroutines.flow.Flow

const val RMA_LOCAL_OPERATOR_UID = "local_rma_operator"

/**
 * Shared persistence contract implemented by both:
 * - [LocalRmaRepository]: default instant mode (no login, no API key, persisted on device).
 * - [RmaRepository]: optional Google Sign-In cloud sync backed by Firebase Firestore.
 */
interface RmaDataGateway {
    fun isCurrentUserSuperOwner(): Boolean

    fun observeProfile(userId: String): Flow<UserProfile?>
    fun observeMyMember(userId: String): Flow<RmaMember?>
    fun observeAllMembers(expectedUid: String): Flow<List<RmaMember>>
    fun observeServers(expectedUid: String): Flow<List<HostingServer>>
    fun observeNodes(expectedUid: String): Flow<List<HostingNode>>
    fun observeRanks(expectedUid: String): Flow<List<RankConfig>>
    fun observeAuditLogs(expectedUid: String): Flow<List<AuditLogEntry>>
    fun observeAiMessages(userId: String): Flow<List<AiMessage>>
    fun observeBots(expectedUid: String): Flow<List<BotConfig>>
    fun observeServerProps(expectedUid: String): Flow<Map<String, ServerWorldProps>>
    fun observePlayers(expectedUid: String): Flow<List<PlayerCardRecord>>

    suspend fun ensureUserAndMember(displayName: String): Result<Unit>
    suspend fun updateMyUsername(newUsername: String): Result<String>
    suspend fun updateMemberPermissions(
        targetMember: RmaMember,
        extraPermissions: Set<String>,
        actorName: String
    ): Result<Unit>
    suspend fun updateEngineEndpoint(endpoint: String, actorName: String): Result<Unit>

    suspend fun addServer(server: HostingServer, actorName: String): Result<Unit>
    suspend fun updateServerStatusAndConsole(
        serverId: String,
        newStatus: String,
        consoleLine: String,
        incrementBackup: Boolean = false
    ): Result<Unit>
    suspend fun updateServerSchedule(
        serverId: String,
        autoStartEnabled: Boolean,
        autoStartTime: String,
        autoStopEnabled: Boolean,
        autoStopTime: String,
        actorName: String
    ): Result<Unit>
    suspend fun addPluginToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginName: String,
        actorName: String
    ): Result<Unit>
    suspend fun addPluginsToServer(
        serverId: String,
        existingPlugins: List<String>,
        pluginNames: List<String>,
        actorName: String
    ): Result<Pair<Int, Int>>
    suspend fun assignServerNode(
        serverId: String,
        nodeId: String,
        status: String,
        note: String
    ): Result<Unit>
    suspend fun deleteServer(serverId: String, serverName: String, actorName: String): Result<Unit>
    suspend fun replaceServerBundle(
        serverId: String,
        oldName: String,
        bundle: HostingServer,
        resetBackups: Boolean,
        actorName: String
    ): Result<Unit>

    suspend fun addNode(node: HostingNode, ownerUsername: String): Result<Unit>
    suspend fun updateNodeSharing(
        nodeId: String,
        nodeName: String,
        sharingEnabled: Boolean,
        consentAccepted: Boolean,
        healthStatus: String,
        actorName: String,
        isFailoverAction: Boolean = false
    ): Result<Unit>
    suspend fun deleteNode(nodeId: String, nodeName: String, actorName: String): Result<Unit>

    suspend fun toggleRankDiscordSync(
        rankId: String,
        code: String,
        synced: Boolean,
        actorName: String
    ): Result<Unit>
    suspend fun seedStarterRmaBlueprint(actorName: String): Result<Unit>

    suspend fun saveAiMessage(
        sender: String,
        text: String,
        actionType: String? = null,
        planJson: String? = null,
        approvalState: String = "NONE"
    ): Result<String>
    suspend fun updateAiApprovalState(msgId: String, state: String): Result<Unit>
    suspend fun updateBotAuditSummary(
        botId: String,
        botName: String,
        summary: String,
        actorName: String
    ): Result<Unit>
    suspend fun logAudit(
        actorName: String,
        category: String,
        title: String,
        detail: String,
        severity: String
    ): Result<Unit>

    suspend fun saveServerWorldProps(props: ServerWorldProps, actorName: String): Result<Unit>
    suspend fun savePlayerCard(record: PlayerCardRecord, actorName: String): Result<Unit>
    suspend fun deletePlayerCard(playerId: String, playerName: String, actorName: String): Result<Unit>
    suspend fun restoreServersFromBackup(servers: List<HostingServer>, actorName: String): Result<Int>
}
