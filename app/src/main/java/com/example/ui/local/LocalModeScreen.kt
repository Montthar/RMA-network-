package com.example.ui.local

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.weight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.OfflineCacheStore
import com.example.data.OfflineSnapshotPrefs
import com.example.ui.components.RmaGradientHeader
import com.example.ui.network.NetworkScreen
import kotlinx.coroutines.launch

@Composable
fun LocalModeScreen(cacheStore: OfflineCacheStore) {
    val prefs by cacheStore.prefsFlow.collectAsStateWithLifecycle(
        initialValue = OfflineSnapshotPrefs()
    )
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        RmaGradientHeader(
            title = "RMA NETWORK",
            subtitle = "وضع محلي • بدون تسجيل دخول أو مفتاح"
        )
        NetworkScreen(
            modifier = Modifier.weight(1f),
            isOnline = false,
            isSuperOwner = true,
            offlinePrefs = prefs,
            servers = emptyList(),
            isBusy = false,
            discordWebhookConfigured = false,
            localMode = true,
            onSaveConnectionInfo = { javaIp, javaPort, bedrockIp, bedrockPort, allVersions ->
                scope.launch {
                    cacheStore.saveNetworkConnectionInfo(
                        javaIp = javaIp,
                        javaPort = javaPort.toIntOrNull() ?: prefs.defaultJavaPort,
                        bedrockIp = bedrockIp,
                        bedrockPort = bedrockPort.toIntOrNull() ?: prefs.defaultBedrockPort,
                        allVersions = allVersions
                    )
                }
            },
            onSeedBlueprint = {},
            onNavigateToHosting = {},
            onNavigateToDiscordSetup = {},
            onShortcutPinned = {
                scope.launch { cacheStore.markShortcutPinned() }
            }
        )
    }
}
