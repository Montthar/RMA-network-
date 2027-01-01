package com.example.ui.hosting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.HostingServer
import com.example.data.RMA_DEFAULT_BEDROCK_IP
import com.example.data.RMA_DEFAULT_BEDROCK_PORT
import com.example.data.RMA_DEFAULT_JAVA_IP
import com.example.data.RMA_HIGH_CAPACITY_PLAYERS
import com.example.data.RMA_OPTIMIZATION_PLUGINS
import com.example.ui.theme.RmaCyberBlue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateServerDialog(
    onDismiss: () -> Unit,
    onCreate: (HostingServer) -> Unit
) {
    var name by remember { mutableStateOf("RMA-Custom") }
    var gameMode by remember { mutableStateOf("SURVIVAL") }
    var edition by remember { mutableStateOf("CROSSPLAY") }
    var software by remember { mutableStateOf("PURPUR") }
    var mcVersion by remember { mutableStateOf("1.21.4") }
    var ramGb by remember { mutableFloatStateOf(4f) }
    var cpuCores by remember { mutableFloatStateOf(2f) }
    var storageGb by remember { mutableFloatStateOf(25f) }
    var port by remember { mutableStateOf("25571") }
    var javaIp by remember { mutableStateOf(RMA_DEFAULT_JAVA_IP) }
    var bedrockIp by remember { mutableStateOf(RMA_DEFAULT_BEDROCK_IP) }
    var bedrockPort by remember { mutableStateOf(RMA_DEFAULT_BEDROCK_PORT.toString()) }
    var maxPlayers by remember { mutableStateOf(RMA_HIGH_CAPACITY_PLAYERS.toString()) }
    var supportAllVersions by remember { mutableStateOf(true) }
    var autoStartEnabled by remember { mutableStateOf(true) }
    var autoStartTime by remember { mutableStateOf("14:00") }
    var autoStopEnabled by remember { mutableStateOf(true) }
    var autoStopTime by remember { mutableStateOf("02:00") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val gameModes = listOf("SURVIVAL", "SMP", "PVP", "CRYSTAL_BOX", "MINING", "LOBBY", "CUSTOM")
    val editions = listOf("CROSSPLAY", "JAVA", "BEDROCK")
    val softwares = listOf("PURPUR", "PAPER", "VELOCITY", "FABRIC", "FORGE", "BEDROCK_BDS")

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("إنشاء سيرفر Minecraft جديد", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم السيرفر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_name_input")
                )

                Text("نوع اللعبة", style = MaterialTheme.typography.labelLarge, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    gameModes.forEach { mode ->
                        FilterChip(
                            selected = gameMode == mode,
                            onClick = { gameMode = mode },
                            label = { Text(mode, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("النسخة المدعومة", style = MaterialTheme.typography.labelLarge, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    editions.forEach { ed ->
                        FilterChip(
                            selected = edition == ed,
                            onClick = { edition = ed },
                            label = { Text(ed, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("محرك السيرفر", style = MaterialTheme.typography.labelLarge, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    softwares.forEach { sw ->
                        FilterChip(
                            selected = software == sw,
                            onClick = { software = sw },
                            label = { Text(sw, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mcVersion,
                        onValueChange = { mcVersion = it },
                        label = { Text("الإصدار") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { c -> c.isDigit() } },
                        label = { Text("Java Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = javaIp,
                    onValueChange = { javaIp = it },
                    label = { Text("Java IP / النطاق") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bedrockIp,
                        onValueChange = { bedrockIp = it },
                        label = { Text("Bedrock IP") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = bedrockPort,
                        onValueChange = { bedrockPort = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Bedrock Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "دعم كل التحديثات (ViaVersion + Geyser/Floodgate + spark)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = supportAllVersions, onCheckedChange = { supportAllVersions = it })
                }

                OutlinedTextField(
                    value = maxPlayers,
                    onValueChange = { maxPlayers = it.filter(Char::isDigit).take(6) },
                    label = { Text("سعة اللاعبين المستهدفة (حتى 100,000 عبر Cluster)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_max_players_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("250", "1000", "10000", "100000").forEach { preset ->
                        FilterChip(
                            selected = maxPlayers == preset,
                            onClick = { maxPlayers = preset },
                            label = { Text("$preset لاعب", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("الذاكرة RAM: ${ramGb.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                Slider(value = ramGb, onValueChange = { ramGb = it }, valueRange = 1f..32f, steps = 30)

                Text("المعالج CPU: ${cpuCores.toInt()} Cores", style = MaterialTheme.typography.bodySmall)
                Slider(value = cpuCores, onValueChange = { cpuCores = it }, valueRange = 1f..16f, steps = 14)

                Text("التخزين: ${storageGb.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                Slider(value = storageGb, onValueChange = { storageGb = it }, valueRange = 10f..200f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تشغيل تلقائي", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoStartEnabled, onCheckedChange = { autoStartEnabled = it })
                }
                if (autoStartEnabled) {
                    OutlinedTextField(
                        value = autoStartTime,
                        onValueChange = { autoStartTime = it },
                        label = { Text("وقت التشغيل (مثال 14:00)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إطفاء تلقائي", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoStopEnabled, onCheckedChange = { autoStopEnabled = it })
                }
                if (autoStopEnabled) {
                    OutlinedTextField(
                        value = autoStopTime,
                        onValueChange = { autoStopTime = it },
                        label = { Text("وقت الإطفاء (مثال 02:00)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (validationError != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val parsedPort = port.toLongOrNull() ?: 25565L
                    val parsedBedrockPort = bedrockPort.toLongOrNull() ?: RMA_DEFAULT_BEDROCK_PORT
                    val parsedMaxPlayers = maxPlayers.toLongOrNull() ?: RMA_HIGH_CAPACITY_PLAYERS
                    val timeRegex = Regex("^[0-2][0-9]:[0-5][0-9]$")
                    when {
                        cleanName.length < 2 -> validationError = "اسم السيرفر يجب أن يكون حرفين على الأقل."
                        parsedPort !in 1024L..65535L -> validationError = "منفذ Java يجب أن يكون بين 1024 و 65535."
                        parsedBedrockPort !in 1024L..65535L -> validationError = "منفذ Bedrock يجب أن يكون بين 1024 و 65535 (الافتراضي 19132)."
                        parsedMaxPlayers !in 1L..100_000L -> validationError = "سعة اللاعبين يجب أن تكون بين 1 و 100,000."
                        !timeRegex.matches(autoStartTime) || !timeRegex.matches(autoStopTime) ->
                            validationError = "صيغة الوقت يجب أن تكون HH:mm مثل 14:00."
                        else -> {
                            val defaultPlugins = if (supportAllVersions) {
                                RMA_OPTIMIZATION_PLUGINS.distinct()
                            } else {
                                listOf("LuckPerms", "Geyser", "Floodgate", "spark")
                            }
                            onCreate(
                                HostingServer(
                                    name = cleanName,
                                    gameMode = gameMode,
                                    edition = edition,
                                    mcVersion = mcVersion.ifBlank { "1.21.4" },
                                    software = software,
                                    ramMb = ramGb.toLong() * 1024L,
                                    cpuCores = cpuCores.toLong(),
                                    storageGb = storageGb.toLong(),
                                    port = parsedPort,
                                    hostAddress = javaIp.trim().ifBlank { RMA_DEFAULT_JAVA_IP },
                                    bedrockAddress = bedrockIp.trim().ifBlank { RMA_DEFAULT_BEDROCK_IP },
                                    bedrockPort = parsedBedrockPort,
                                    supportAllVersions = supportAllVersions,
                                    maxPlayers = parsedMaxPlayers,
                                    autoStartEnabled = autoStartEnabled,
                                    autoStartTime = autoStartTime,
                                    autoStopEnabled = autoStopEnabled,
                                    autoStopTime = autoStopTime,
                                    plugins = defaultPlugins
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_create_server_button")
            ) {
                Text("إنشاء السيرفر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Spacer(Modifier.width(4.dp))
                Text("إلغاء")
            }
        }
    )
}
