package com.example.ui.hosting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.ServerWorldProps
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaOnlineGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlimeportWorldPropsDialog(
    servers: List<HostingServer>,
    worldPropsMap: Map<String, ServerWorldProps>,
    canEdit: Boolean,
    onSave: (ServerWorldProps) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedServerId by remember(servers) { mutableStateOf(servers.firstOrNull()?.id.orEmpty()) }
    val activeServer = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()
    val saved = activeServer?.let { worldPropsMap[it.id] } ?: ServerWorldProps(serverId = activeServer?.id.orEmpty())

    var difficulty by remember(saved.serverId, saved.difficulty) { mutableStateOf(saved.difficulty) }
    var gamemode by remember(saved.serverId, saved.gamemode) { mutableStateOf(saved.gamemode) }
    var pvp by remember(saved.serverId, saved.pvp) { mutableStateOf(saved.pvp) }
    var keepInventory by remember(saved.serverId, saved.keepInventory) { mutableStateOf(saved.keepInventory) }
    var petRetention by remember(saved.serverId, saved.petRetention) { mutableStateOf(saved.petRetention) }
    var allowFlight by remember(saved.serverId, saved.allowFlight) { mutableStateOf(saved.allowFlight) }
    var whitelist by remember(saved.serverId, saved.whitelist) { mutableStateOf(saved.whitelist) }
    var hardcore by remember(saved.serverId, saved.hardcore) { mutableStateOf(saved.hardcore) }
    var spawnProtection by remember(saved.serverId, saved.spawnProtection) { mutableFloatStateOf(saved.spawnProtection.toFloat()) }
    var viewDistance by remember(saved.serverId, saved.viewDistance) { mutableFloatStateOf(saved.viewDistance.toFloat()) }
    var simDistance by remember(saved.serverId, saved.simulationDistance) { mutableFloatStateOf(saved.simulationDistance.toFloat()) }
    var motd by remember(saved.serverId, saved.motd) { mutableStateOf(saved.motd) }

    val draft = ServerWorldProps(
        serverId = activeServer?.id.orEmpty(),
        difficulty = difficulty,
        gamemode = gamemode,
        pvp = pvp,
        keepInventory = keepInventory,
        petRetention = petRetention,
        allowFlight = allowFlight,
        whitelist = whitelist,
        hardcore = hardcore,
        spawnProtection = spawnProtection.toLong(),
        viewDistance = viewDistance.toLong(),
        simulationDistance = simDistance.toLong(),
        motd = motd.trim().take(120),
        worldMapUrl = saved.worldMapUrl
    )

    val exportPropsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val content = draft.toServerPropertiesFile(activeServer)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "تم تصدير server.properties بنجاح!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "تعذر حفظ الملف.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = RmaCyberBlue)
                Column {
                    Text("إعدادات العالم واللعب", style = MaterialTheme.typography.titleMedium)
                    Text("server.properties + حفظ الحيوانات الأليفة والحقائب", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (servers.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        servers.forEach { srv ->
                            FilterChip(
                                selected = srv.id == activeServer?.id,
                                onClick = { selectedServerId = srv.id },
                                label = { Text(srv.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Text("الصعوبة (Difficulty):", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("peaceful" to "سلمي", "easy" to "سهل", "normal" to "عادي", "hard" to "صعب").forEach { (key, label) ->
                        FilterChip(
                            selected = difficulty == key,
                            enabled = canEdit,
                            onClick = { difficulty = key },
                            label = { Text(label) }
                        )
                    }
                }

                Text("نمط اللعب (Gamemode):", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("survival" to "سرفايفل", "creative" to "إبداعي", "adventure" to "مغامرة").forEach { (key, label) ->
                        FilterChip(
                            selected = gamemode == key,
                            enabled = canEdit,
                            onClick = { gamemode = key },
                            label = { Text(label) }
                        )
                    }
                }

                PropSwitchRow("حفظ الحيوانات الأليفة (Pet Retention)", petRetention, canEdit) { petRetention = it }
                PropSwitchRow("حفظ الحقيبة عند الموت (Keep Inventory)", keepInventory, canEdit) { keepInventory = it }
                PropSwitchRow("القتال بين اللاعبين (PvP)", pvp, canEdit) { pvp = it }
                PropSwitchRow("السماح بالطيران (Allow Flight)", allowFlight, canEdit) { allowFlight = it }
                PropSwitchRow("القائمة البيضاء (Whitelist)", whitelist, canEdit) { whitelist = it }
                PropSwitchRow("الوضع الصعب جداً (Hardcore)", hardcore, canEdit) { hardcore = it }

                Text("مسافة الرؤية (View Distance): ${viewDistance.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = viewDistance,
                    onValueChange = { viewDistance = it },
                    valueRange = 4f..16f,
                    steps = 11,
                    enabled = canEdit
                )

                Text("مسافة المحاكاة (Simulation): ${simDistance.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = simDistance,
                    onValueChange = { simDistance = it },
                    valueRange = 4f..12f,
                    steps = 7,
                    enabled = canEdit
                )

                Text("حماية السبون (Spawn Protection): ${spawnProtection.toInt()} بلوك", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = spawnProtection,
                    onValueChange = { spawnProtection = it },
                    valueRange = 0f..64f,
                    enabled = canEdit
                )

                OutlinedTextField(
                    value = motd,
                    onValueChange = { motd = it },
                    enabled = canEdit,
                    label = { Text("رسالة السيرفر (MOTD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("server.properties", draft.toServerPropertiesFile(activeServer)))
                            Toast.makeText(context, "تم نسخ server.properties!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("نسخ")
                    }
                    OutlinedButton(
                        onClick = { exportPropsLauncher.launch("server.properties") },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تصدير")
                    }
                }
            }
        },
        confirmButton = {
            if (canEdit && activeServer != null) {
                Button(
                    onClick = {
                        onSave(draft)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RmaOnlineGreen, contentColor = Color.Black),
                    modifier = Modifier.testTag("save_world_props_button")
                ) {
                    Text("حفظ الإعدادات", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun PropSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
