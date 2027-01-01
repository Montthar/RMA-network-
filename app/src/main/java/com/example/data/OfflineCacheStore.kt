package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rmaPrefsDataStore by preferencesDataStore(name = "rma_offline_cache")

data class OfflineSnapshotPrefs(
    val autoScheduleEnabled: Boolean = true,
    val lastSyncedServers: Int = 0,
    val lastSyncedNodes: Int = 0,
    val cachedNotice: String = "",
    val shortcutPinnedHintShown: Boolean = false,
    val discordWebhookUrl: String = "",
    val discordAnnouncementWebhookUrl: String = "",
    val discordNotifyJoin: Boolean = true,
    val discordNotifyServerState: Boolean = true,
    val defaultJavaIp: String = RMA_DEFAULT_JAVA_IP,
    val defaultJavaPort: Int = RMA_DEFAULT_JAVA_PORT.toInt(),
    val defaultBedrockIp: String = RMA_DEFAULT_BEDROCK_IP,
    val defaultBedrockPort: Int = RMA_DEFAULT_BEDROCK_PORT.toInt(),
    val defaultAllVersions: Boolean = true
)

class OfflineCacheStore(context: Context) {
    private val dataStore = context.applicationContext.rmaPrefsDataStore

    private object Keys {
        val AUTO_SCHEDULE_ENABLED = booleanPreferencesKey("auto_schedule_enabled")
        val LAST_SYNCED_SERVERS = intPreferencesKey("last_synced_servers")
        val LAST_SYNCED_NODES = intPreferencesKey("last_synced_nodes")
        val CACHED_NOTICE = stringPreferencesKey("cached_notice")
        val SHORTCUT_PINNED = booleanPreferencesKey("shortcut_pinned")
        val DISCORD_WEBHOOK_URL = stringPreferencesKey("discord_webhook_url")
        val DISCORD_ANNOUNCEMENT_WEBHOOK_URL = stringPreferencesKey("discord_announcement_webhook_url")
        val DISCORD_NOTIFY_JOIN = booleanPreferencesKey("discord_notify_join")
        val DISCORD_NOTIFY_SERVER_STATE = booleanPreferencesKey("discord_notify_server_state")
        val DEFAULT_JAVA_IP = stringPreferencesKey("default_java_ip")
        val DEFAULT_JAVA_PORT = intPreferencesKey("default_java_port")
        val DEFAULT_BEDROCK_IP = stringPreferencesKey("default_bedrock_ip")
        val DEFAULT_BEDROCK_PORT = intPreferencesKey("default_bedrock_port")
        val DEFAULT_ALL_VERSIONS = booleanPreferencesKey("default_all_versions")
    }

    val prefsFlow: Flow<OfflineSnapshotPrefs> = dataStore.data.map { prefs ->
        OfflineSnapshotPrefs(
            autoScheduleEnabled = prefs[Keys.AUTO_SCHEDULE_ENABLED] ?: true,
            lastSyncedServers = prefs[Keys.LAST_SYNCED_SERVERS] ?: 0,
            lastSyncedNodes = prefs[Keys.LAST_SYNCED_NODES] ?: 0,
            cachedNotice = prefs[Keys.CACHED_NOTICE] ?: "",
            shortcutPinnedHintShown = prefs[Keys.SHORTCUT_PINNED] ?: false,
            discordWebhookUrl = prefs[Keys.DISCORD_WEBHOOK_URL] ?: "",
            discordAnnouncementWebhookUrl = prefs[Keys.DISCORD_ANNOUNCEMENT_WEBHOOK_URL] ?: "",
            discordNotifyJoin = prefs[Keys.DISCORD_NOTIFY_JOIN] ?: true,
            discordNotifyServerState = prefs[Keys.DISCORD_NOTIFY_SERVER_STATE] ?: true,
            defaultJavaIp = prefs[Keys.DEFAULT_JAVA_IP] ?: RMA_DEFAULT_JAVA_IP,
            defaultJavaPort = prefs[Keys.DEFAULT_JAVA_PORT] ?: RMA_DEFAULT_JAVA_PORT.toInt(),
            defaultBedrockIp = prefs[Keys.DEFAULT_BEDROCK_IP] ?: RMA_DEFAULT_BEDROCK_IP,
            defaultBedrockPort = prefs[Keys.DEFAULT_BEDROCK_PORT] ?: RMA_DEFAULT_BEDROCK_PORT.toInt(),
            defaultAllVersions = prefs[Keys.DEFAULT_ALL_VERSIONS] ?: true
        )
    }

    suspend fun updateSyncCounts(serversCount: Int, nodesCount: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_SERVERS] = serversCount
            prefs[Keys.LAST_SYNCED_NODES] = nodesCount
        }
    }

    suspend fun setAutoScheduleEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_SCHEDULE_ENABLED] = enabled
        }
    }

    suspend fun markShortcutPinned() {
        dataStore.edit { prefs ->
            prefs[Keys.SHORTCUT_PINNED] = true
        }
    }

    suspend fun saveDiscordWebhookSettings(
        webhookUrl: String,
        announcementWebhookUrl: String,
        notifyJoin: Boolean,
        notifyServerState: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.DISCORD_WEBHOOK_URL] = webhookUrl.trim()
            prefs[Keys.DISCORD_ANNOUNCEMENT_WEBHOOK_URL] = announcementWebhookUrl.trim()
            prefs[Keys.DISCORD_NOTIFY_JOIN] = notifyJoin
            prefs[Keys.DISCORD_NOTIFY_SERVER_STATE] = notifyServerState
        }
    }

    suspend fun saveNetworkConnectionInfo(
        javaIp: String,
        javaPort: Int,
        bedrockIp: String,
        bedrockPort: Int,
        allVersions: Boolean
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_JAVA_IP] = javaIp.trim().ifBlank { RMA_DEFAULT_JAVA_IP }
            prefs[Keys.DEFAULT_JAVA_PORT] = javaPort.coerceIn(1024, 65535)
            prefs[Keys.DEFAULT_BEDROCK_IP] = bedrockIp.trim().ifBlank { RMA_DEFAULT_BEDROCK_IP }
            prefs[Keys.DEFAULT_BEDROCK_PORT] = bedrockPort.coerceIn(1024, 65535)
            prefs[Keys.DEFAULT_ALL_VERSIONS] = allVersions
        }
    }
}
