package com.example.ui.hosting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HostingServer
import com.example.data.RMA_DEFAULT_BEDROCK_IP
import com.example.data.RMA_DEFAULT_BEDROCK_PORT
import com.example.data.RMA_DEFAULT_JAVA_IP
import com.example.data.RMA_OPTIMIZATION_PLUGINS
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer

private data class ServerBundlePreset(
    val id: String,
    val label: String,
    val name: String,
    val gameMode: String,
    val software: String,
    val edition: String,
    val mcVersion: String,
    val ramMb: Int,
    val cpuCores: Int,
    val storageGb: Int,
    val plugins: List<String>
)

private val bundlePresets = listOf(
    ServerBundlePreset(
        "survival_pro", "Survival Pro", "RMA-Survival-V2", "SURVIVAL", "PURPUR", "CROSSPLAY", "1.21.4",
        6144, 4, 45, listOf("LuckPerms", "Geyser", "Floodgate", "GriefPrevention", "Vault", "EssentialsX")
    ),
    ServerBundlePreset(
        "smp_clans", "SMP Clans", "RMA-SMP-V2", "SMP", "PAPER", "CROSSPLAY", "1.21.4",
        4096, 2, 35, listOf("LuckPerms", "Geyser", "Floodgate", "Clans", "CoreProtect")
    ),
    ServerBundlePreset(
        "pvp_arena", "PvP Arena", "RMA-PvP-V2", "PVP", "PURPUR", "CROSSPLAY", "1.21.4",
        4096, 3, 25, listOf("LuckPerms", "Geyser", "Floodgate", "Duels", "StrikePractice")
    ),
    ServerBundlePreset(
        "crystal_box", "Crystal Box", "RMA-Crystal-V2", "CRYSTAL_BOX", "PURPUR", "CROSSPLAY", "1.21.4",
        4096, 3, 25, listOf("LuckPerms", "Geyser", "Floodgate", "WorldGuard", "FastAsyncWorldEdit")
    ),
    ServerBundlePreset(
        "mining_res", "Mining World", "RMA-Mining-V2", "MINING", "PAPER", "CROSSPLAY", "1.21.4",
        4096, 2, 30, listOf("LuckPerms", "Geyser", "Floodgate", "PrisonMines", "ShopGUIPlus")
    ),
    ServerBundlePreset(
        "lobby_proxy", "Velocity Lobby", "RMA-Lobby-V2", "LOBBY", "VELOCITY", "CROSSPLAY", "1.21.4",
        2048, 2, 15, listOf("Geyser", "Floodgate", "LuckPerms")
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReplaceServerBundleDialog(
    target: HostingServer,
    onDismiss: () -> Unit,
    onReplace: (HostingServer, Boolean) -> Unit
) {
    var selectedPresetId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf(target.name) }
    var gameMode by remember { mutableStateOf(target.gameMode) }
    var software by remember { mutableStateOf(target.software) }
    var edition by remember { mutableStateOf(target.edition) }
    var mcVersion by remember { mutableStateOf(target.mcVersion) }
    var ramMb by remember { mutableFloatStateOf(target.ramMb.toFloat()) }
    var cpuCores by remember { mutableFloatStateOf(target.cpuCores.toFloat()) }
    var storageGb by remember { mutableFloatStateOf(target.storageGb.toFloat()) }
    var portText by remember { mutableStateOf(target.port.toString()) }
    var javaIp by remember { mutableStateOf(target.hostAddress) }
    var bedrockIp by remember { mutableStateOf(target.bedrockAddress) }
    var bedrockPortText by remember { mutableStateOf(target.bedrockPort.toString()) }
    var maxPlayersText by remember { mutableStateOf(target.maxPlayers.toString()) }
    var supportAllVersions by remember { mutableStateOf(target.supportAllVersions) }
    var pluginsText by remember { mutableStateOf(target.plugins.joinToString(", ")) }
    var resetBackups by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val modes = listOf("LOBBY", "SURVIVAL", "SMP", "PVP", "CRYSTAL_BOX", "MINING", "CUSTOM")
    val engines = listOf("PURPUR", "PAPER", "VELOCITY", "FABRIC", "FORGE", "BEDROCK_BDS")
    val editions = listOf("CROSSPLAY", "JAVA", "BEDROCK")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("استبدال السيرفر بحزمة جديدة") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RmaWarningContainer,
                    border = BorderStroke(1.dp, RmaWarningAmber.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "سيتم استبدال بيانات (${target.name}) بالكامل بالحزمة الجديدة وإيقافه بأمان قبل التشغيل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RmaWarningAmber,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("اختر حزمة جاهزة (أو خصّص بالأسفل):", style = MaterialTheme.typography.labelLarge, color = RmaNeonPurple)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bundlePresets.forEach { preset ->
                        FilterChip(
                            selected = selectedPresetId == preset.id,
                            onClick = {
                                selectedPresetId = preset.id
                                name = preset.name
                                gameMode = preset.gameMode
                                software = preset.software
                                edition = preset.edition
                                mcVersion = preset.mcVersion
                                ramMb = preset.ramMb.toFloat()
                                cpuCores = preset.cpuCores.toFloat()
                                storageGb = preset.storageGb.toFloat()
                                pluginsText = preset.plugins.joinToString(", ")
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الحزمة / السيرفر الجديد") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replace_bundle_name_input")
                )

                Text("نوع اللعبة", style = MaterialTheme.typography.labelMedium, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.forEach { m ->
                        FilterChip(selected = gameMode == m, onClick = { gameMode = m }, label = { Text(m, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                Text("المحرك", style = MaterialTheme.typography.labelMedium, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    engines.forEach { e ->
                        FilterChip(selected = software == e, onClick = { software = e }, label = { Text(e, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                Text("النسخة المدعومة (رسمية فقط)", style = MaterialTheme.typography.labelMedium, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    editions.forEach { ed ->
                        FilterChip(selected = edition == ed, onClick = { edition = ed }, label = { Text(ed, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mcVersion,
                        onValueChange = { mcVersion = it },
                        label = { Text("إصدار MC") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit).take(5) },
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
                        value = bedrockPortText,
                        onValueChange = { bedrockPortText = it.filter(Char::isDigit).take(5) },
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
                    value = maxPlayersText,
                    onValueChange = { maxPlayersText = it.filter(Char::isDigit).take(6) },
                    label = { Text("سعة اللاعبين المستهدفة (حتى 100,000)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("250", "1000", "10000", "100000").forEach { preset ->
                        FilterChip(
                            selected = maxPlayersText == preset,
                            onClick = { maxPlayersText = preset },
                            label = { Text("$preset لاعب", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("RAM: ${ramMb.toInt()} MB", style = MaterialTheme.typography.bodySmall)
                Slider(value = ramMb, onValueChange = { ramMb = it }, valueRange = 1024f..16384f, steps = 14)

                Text("CPU: ${cpuCores.toInt()} Cores | Disk: ${storageGb.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                Slider(value = cpuCores, onValueChange = { cpuCores = it }, valueRange = 1f..16f, steps = 14)
                Slider(value = storageGb, onValueChange = { storageGb = it }, valueRange = 10f..250f)

                OutlinedTextField(
                    value = pluginsText,
                    onValueChange = { pluginsText = it },
                    label = { Text("الإضافات الجديدة (مفصولة بفاصلة)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = resetBackups, onCheckedChange = { resetBackups = it })
                    Text("تصفير عداد النسخ الاحتياطية للحزمة الجديدة", style = MaterialTheme.typography.bodySmall)
                }

                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val parsedPort = portText.toLongOrNull() ?: target.port
                    val parsedBedrockPort = bedrockPortText.toLongOrNull() ?: RMA_DEFAULT_BEDROCK_PORT
                    val parsedMaxPlayers = maxPlayersText.toLongOrNull() ?: target.maxPlayers
                    when {
                        cleanName.length < 2 -> error = "أدخل اسماً صالحاً للحزمة."
                        parsedPort !in 1024L..65535L -> error = "منفذ Java يجب أن يكون بين 1024 و 65535."
                        parsedBedrockPort !in 1024L..65535L -> error = "منفذ Bedrock يجب أن يكون بين 1024 و 65535 (الافتراضي 19132)."
                        parsedMaxPlayers !in 1L..100_000L -> error = "سعة اللاعبين يجب أن تكون بين 1 و 100,000."
                        else -> {
                            val rawPlugins = pluginsText
                                .split(",", "،")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            val parsedPlugins = if (supportAllVersions) {
                                (rawPlugins + RMA_OPTIMIZATION_PLUGINS).distinct().take(25)
                            } else {
                                rawPlugins.distinct().take(25)
                            }
                            onReplace(
                                target.copy(
                                    name = cleanName,
                                    gameMode = gameMode,
                                    software = software,
                                    edition = edition,
                                    mcVersion = mcVersion.trim().ifBlank { "1.21.4" },
                                    ramMb = ramMb.toLong(),
                                    cpuCores = cpuCores.toLong(),
                                    storageGb = storageGb.toLong(),
                                    port = parsedPort,
                                    hostAddress = javaIp.trim().ifBlank { RMA_DEFAULT_JAVA_IP },
                                    bedrockAddress = bedrockIp.trim().ifBlank { RMA_DEFAULT_BEDROCK_IP },
                                    bedrockPort = parsedBedrockPort,
                                    supportAllVersions = supportAllVersions,
                                    maxPlayers = parsedMaxPlayers,
                                    plugins = parsedPlugins
                                ),
                                resetBackups
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RmaWarningAmber, contentColor = Color.Black),
                modifier = Modifier.testTag("confirm_replace_bundle_button")
            ) {
                Text("استبدال الآن", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
