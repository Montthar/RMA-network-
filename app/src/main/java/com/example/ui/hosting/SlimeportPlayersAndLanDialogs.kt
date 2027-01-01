package com.example.ui.hosting

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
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
import com.example.data.SlimeportHelpers
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaAlertRed
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlimeportPlayerCardsDialog(
    players: List<PlayerCardRecord>,
    servers: List<HostingServer>,
    canManage: Boolean,
    canDelete: Boolean,
    onSavePlayer: (PlayerCardRecord) -> Unit,
    onDeletePlayer: (PlayerCardRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showAddForm by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("JAVA") }
    var status by remember { mutableStateOf("ONLINE") }
    var serverName by remember { mutableStateOf(servers.firstOrNull()?.name.orEmpty()) }
    var rankLabel by remember { mutableStateOf("MEMBER") }
    var worldName by remember { mutableStateOf("world") }
    var coordsText by remember { mutableStateOf("") }
    var inventorySummary by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.People, contentDescription = null, tint = RmaNeonPurple)
                Column {
                    Text("بطاقات اللاعبين والحقائب", style = MaterialTheme.typography.titleMedium)
                    Text("تتبع لاعبي RMA ومواقعهم ومحتوى حقائبهم", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canManage) {
                    OutlinedButton(
                        onClick = { showAddForm = !showAddForm },
                        border = BorderStroke(1.dp, RmaNeonPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_add_player_card_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (showAddForm) "إخفاء النموذج" else "تسجيل بطاقة لاعب", color = RmaNeonPurple)
                    }
                }

                if (showAddForm && canManage) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RmaVoidBlack.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, RmaOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("اسم اللاعب داخل Minecraft") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = platform == "JAVA", onClick = { platform = "JAVA" }, label = { Text("Java") })
                                FilterChip(selected = platform == "BEDROCK", onClick = { platform = "BEDROCK" }, label = { Text("Bedrock") })
                                FilterChip(selected = status == "ONLINE", onClick = { status = "ONLINE" }, label = { Text("متصل") })
                                FilterChip(selected = status == "OFFLINE", onClick = { status = "OFFLINE" }, label = { Text("غير متصل") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = rankLabel,
                                    onValueChange = { rankLabel = it },
                                    label = { Text("الرتبة") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = serverName,
                                    onValueChange = { serverName = it },
                                    label = { Text("السيرفر") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = worldName,
                                    onValueChange = { worldName = it },
                                    label = { Text("العالم") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = coordsText,
                                    onValueChange = { coordsText = it },
                                    label = { Text("الإحداثيات") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = inventorySummary,
                                onValueChange = { inventorySummary = it },
                                label = { Text("محتوى الحقيبة / ملاحظات العتاد") },
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (nameInput.trim().length < 2) {
                                        Toast.makeText(context, "أدخل اسم لاعب صحيحاً.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        onSavePlayer(
                                            PlayerCardRecord(
                                                playerName = nameInput.trim(),
                                                platform = platform,
                                                serverName = serverName.trim(),
                                                rankLabel = rankLabel.trim().ifBlank { "MEMBER" },
                                                status = status,
                                                worldName = worldName.trim().ifBlank { "world" },
                                                coordsText = coordsText.trim(),
                                                inventorySummary = inventorySummary.trim()
                                            )
                                        )
                                        nameInput = ""
                                        coordsText = ""
                                        inventorySummary = ""
                                        showAddForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RmaOnlineGreen, contentColor = Color.Black),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_player_card_button")
                            ) {
                                Text("حفظ بطاقة اللاعب", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (players.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = RmaVoidBlack,
                        border = BorderStroke(1.dp, RmaOutline)
                    ) {
                        Text(
                            text = "لا توجد بطاقات لاعبين مسجلة بعد. أضف بيانات اللاعبين الحقيقية يدوياً أو اربط وكيل RMA Engine لمزامنتها تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(players, key = { it.id.ifBlank { it.playerName } }) { p ->
                            val isPlayerOnline = p.status == "ONLINE"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RmaVoidBlack.copy(alpha = 0.8f),
                                border = BorderStroke(1.dp, if (isPlayerOnline) RmaOnlineGreen.copy(alpha = 0.45f) else RmaOutline)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${p.playerName} (${p.platform})", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                            Text(
                                                "${p.rankLabel} • ${p.serverName.ifBlank { "RMA" }} • ${p.worldName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RmaCyberBlue
                                            )
                                        }
                                        RmaStatusPill(
                                            label = if (isPlayerOnline) "ONLINE" else "OFFLINE",
                                            color = if (isPlayerOnline) RmaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                            containerColor = if (isPlayerOnline) RmaOnlineContainer else RmaSurfaceHigh
                                        )
                                    }
                                    if (p.coordsText.isNotBlank()) {
                                        Text("الإحداثيات: ${p.coordsText}", style = MaterialTheme.typography.labelSmall, color = RmaNeonPurple)
                                    }
                                    if (p.inventorySummary.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = RmaCyberBlue, modifier = Modifier.size(14.dp))
                                            Text(p.inventorySummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                        IconButton(onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Player", p.playerName))
                                            Toast.makeText(context, "تم نسخ اسم ${p.playerName}", Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ اسم اللاعب", tint = RmaCyberBlue, modifier = Modifier.size(18.dp))
                                        }
                                        if (canDelete && p.id.isNotBlank()) {
                                            IconButton(onClick = { onDeletePlayer(p) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "حذف بطاقة اللاعب", tint = RmaAlertRed, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
fun SlimeportBackupRestoreDialog(
    servers: List<HostingServer>,
    worldPropsMap: Map<String, ServerWorldProps>,
    isSuperOwner: Boolean,
    onRestoreBackupJson: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = SlimeportHelpers.exportServersBackupJson(servers, worldPropsMap)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "تم حفظ النسخة الاحتياطية بنجاح (على الجهاز أو Google Drive)!", Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, "تعذر تصدير النسخة الاحتياطية.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    require(bytes.size <= 512_000) { "حجم الملف أكبر من المسموح (512KB)." }
                    bytes.toString(Charsets.UTF_8)
                }.orEmpty()
            }.onSuccess { raw ->
                if (raw.isNotBlank()) {
                    onRestoreBackupJson(raw)
                    onDismiss()
                }
            }.onFailure {
                Toast.makeText(context, it.localizedMessage ?: "تعذر قراءة الملف.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Backup, contentDescription = null, tint = RmaOnlineGreen)
                Column {
                    Text("النسخ الاحتياطي والاستعادة", style = MaterialTheme.typography.titleMedium)
                    Text("حفظ أو استعادة من الهاتف أو Google Drive", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RmaVoidBlack,
                    border = BorderStroke(1.dp, RmaOutline)
                ) {
                    Text(
                        text = "يمكنك تصدير جميع السيرفرات الحالية (${servers.size}) مع العناوين والبورتات والإضافات وخصائص العالم كملف JSON وحفظه محلياً أو على Google Drive عبر منتقي Android بدون أي صلاحيات تخزين.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Button(
                    onClick = { exportLauncher.launch("rma-network-backup.json") },
                    enabled = servers.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_backup_json_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تصدير نسخة احتياطية (.json)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    enabled = isSuperOwner,
                    border = BorderStroke(1.dp, RmaOnlineGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("import_backup_json_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = RmaOnlineGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isSuperOwner) "استعادة نسخة احتياطية (.json)" else "الاستعادة خاصة برئيس السيرفر",
                        color = RmaOnlineGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
fun SlimeportLanJoinDialog(
    offlinePrefs: OfflineSnapshotPrefs,
    servers: List<HostingServer>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lanIp = remember(context) { SlimeportHelpers.getLocalLanIpv4(context) }
    val primaryServer = servers.firstOrNull()
    val javaHost = primaryServer?.hostAddress ?: offlinePrefs.defaultJavaIp
    val javaPort = primaryServer?.port?.toInt() ?: offlinePrefs.defaultJavaPort
    val bedrockHost = primaryServer?.bedrockAddress ?: offlinePrefs.defaultBedrockIp
    val bedrockPort = primaryServer?.bedrockPort?.toInt() ?: offlinePrefs.defaultBedrockPort

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = RmaCyberBlue)
                Column {
                    Text("اللعب المحلي والدخول السريع", style = MaterialTheme.typography.titleMedium)
                    Text("Wi-Fi LAN + فتح Minecraft Bedrock بنقرة واحدة", style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RmaVoidBlack,
                    border = BorderStroke(1.dp, RmaCyberBlue.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("عنوان جهازك المحلي (Wi-Fi / LAN):", style = MaterialTheme.typography.labelSmall, color = RmaNeonPurple)
                        Text(
                            text = if (lanIp != null) "$lanIp:$javaPort" else "غير متصل بشبكة Wi-Fi حالياً",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (lanIp != null) RmaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        if (lanIp != null) {
                            Text(
                                text = "Bedrock LAN: $lanIp • Port: $bedrockPort",
                                style = MaterialTheme.typography.labelSmall,
                                color = RmaCyberBlue
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RmaSurfaceHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("العنوان العام للشبكة:", style = MaterialTheme.typography.labelSmall, color = RmaNeonPurple)
                        Text("Java: $javaHost:$javaPort", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Text("Bedrock: $bedrockHost • Port: $bedrockPort", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }

                Button(
                    onClick = {
                        val deepLink = SlimeportHelpers.buildBedrockDeepLink(
                            name = primaryServer?.name ?: "RMA Network",
                            host = bedrockHost,
                            port = bedrockPort
                        )
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)))
                        }.onFailure {
                            Toast.makeText(context, "تأكد من تثبيت لعبة Minecraft Bedrock على الجهاز.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RmaOnlineGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("launch_bedrock_deeplink_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة وفتح Minecraft Bedrock", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val shareText = buildString {
                            appendLine("🎮 انضم إلى سيرفر RMA NETWORK")
                            appendLine("• Java: $javaHost:$javaPort")
                            appendLine("• Bedrock: $bedrockHost (Port: $bedrockPort)")
                            if (lanIp != null) appendLine("• Local LAN: $lanIp:$javaPort")
                            appendLine("• يدعم جميع الإصدارات (Java 1.8–1.21.x + Bedrock)")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة بيانات الدخول"))
                    },
                    border = BorderStroke(1.dp, RmaCyberBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_lan_invite_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = RmaCyberBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة دعوة الدخول مع الأصدقاء", color = RmaCyberBlue, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
