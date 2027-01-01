package com.example.ui.network

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HostingServer
import com.example.data.OfflineSnapshotPrefs
import com.example.data.RMA_ALL_VERSIONS_LABEL
import com.example.data.RMA_DISCORD_INVITE_URL
import com.example.data.RMA_DISCORD_LOG_CHANNEL_NAME
import com.example.data.RMA_WEB_APP_URL
import com.example.data.RmaCatalog
import com.example.data.RmaGameRealm
import com.example.ui.components.RmaArtworkImage
import com.example.ui.components.RmaConnectionBanner
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.components.parseHexColor
import com.example.ui.components.pinRmaToHomeScreen
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaRoyalPurple
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkScreen(
    isOnline: Boolean,
    isSuperOwner: Boolean,
    offlinePrefs: OfflineSnapshotPrefs,
    servers: List<HostingServer>,
    isBusy: Boolean,
    discordWebhookConfigured: Boolean,
    onSaveConnectionInfo: (String, String, String, String, Boolean) -> Unit,
    onSeedBlueprint: () -> Unit,
    onNavigateToHosting: () -> Unit,
    onNavigateToDiscordSetup: () -> Unit,
    onShortcutPinned: () -> Unit,
    localMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var commandCategory by remember { mutableStateOf("الكل") }
    var showEditIpDialog by remember { mutableStateOf(false) }
    val categories = listOf("الكل", "تنقل", "انتقال", "منازل", "اقتصاد", "معلومات", "رتب", "دعم", "تواصل", "واجهة")

    val filteredCommands = remember(commandCategory) {
        if (commandCategory == "الكل") RmaCatalog.commands
        else RmaCatalog.commands.filter { it.category == commandCategory }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (localMode) {
            item {
                RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.6f)) {
                    Text(
                        "وضع محلي بدون تسجيل دخول",
                        style = MaterialTheme.typography.titleMedium,
                        color = RmaNeonPurple
                    )
                    Text(
                        "يمكنك تصفح معلومات الشبكة وتعديل عناوين الدخول على هذا الجهاز. إدارة السيرفرات والمزامنة السحابية غير متاحة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                RmaConnectionBanner(isOnline = isOnline)
            }
        }

        // Hero Banner: RMA Main Lobby
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, RmaCyberBlue.copy(alpha = 0.5f)),
                color = RmaVoidBlack
            ) {
                Box {
                    RmaArtworkImage(
                        resId = R.drawable.img_rma_lobby,
                        contentDescription = "RMA Main Lobby",
                        aspectRatio = 16f / 9f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        RmaVoidBlack.copy(alpha = 0.55f),
                                        RmaVoidBlack.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RmaStatusPill("JAVA + BEDROCK", RmaCyberBlue, RmaElectricBlue.copy(alpha = 0.25f))
                            RmaStatusPill("RMA ENGINE", RmaNeonPurple, RmaRoyalPurple.copy(alpha = 0.28f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "شبكة RMA NETWORK",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = "5 ألعاب مستقلة • 6 Spawns مخصصة • Velocity + Paper/Purpur + Geyser/Floodgate",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        // Prominent Java & Bedrock Server Connection Info Card (All Versions)
        item {
            val copyText: (String, String) -> Unit = { label, value ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(label, value))
                Toast.makeText(context, "تم نسخ $label!", Toast.LENGTH_SHORT).show()
            }
            RmaNeonCard(accentBorder = RmaOnlineGreen.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = RmaOnlineGreen)
                        Column {
                            Text("عناوين الدخول للسيرفر (Java & Bedrock)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (offlinePrefs.defaultAllVersions) RMA_ALL_VERSIONS_LABEL else "الإصدار الرسمي المحدد فقط",
                                style = MaterialTheme.typography.labelSmall,
                                color = RmaOnlineGreen
                            )
                        }
                    }
                    if (isSuperOwner) {
                        IconButton(
                            onClick = { showEditIpDialog = true },
                            modifier = Modifier.testTag("edit_connection_info_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل الايبي والبورت", tint = RmaCyberBlue)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                ConnectionRow(
                    badge = "JAVA IP",
                    value = "${offlinePrefs.defaultJavaIp}:${offlinePrefs.defaultJavaPort}",
                    accent = RmaCyberBlue,
                    onCopy = { copyText("Java IP", "${offlinePrefs.defaultJavaIp}:${offlinePrefs.defaultJavaPort}") }
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1.3f)) {
                        ConnectionRow(
                            badge = "BEDROCK IP",
                            value = offlinePrefs.defaultBedrockIp,
                            accent = RmaNeonPurple,
                            onCopy = { copyText("Bedrock IP", offlinePrefs.defaultBedrockIp) }
                        )
                    }
                    Box(modifier = Modifier.weight(0.9f)) {
                        ConnectionRow(
                            badge = "PORT",
                            value = offlinePrefs.defaultBedrockPort.toString(),
                            accent = RmaOnlineGreen,
                            onCopy = { copyText("Bedrock Port", offlinePrefs.defaultBedrockPort.toString()) }
                        )
                    }
                }
            }
        }

        // Quick Actions Row (Pin to Home Screen + Discord + Seed Blueprint)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { pinRmaToHomeScreen(context, onShortcutPinned) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pin_home_screen_button")
                    ) {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تثبيت بالشاشة الرئيسية", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(RMA_DISCORD_INVITE_URL))
                            context.startActivity(intent)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RmaNeonPurple),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_discord_button")
                    ) {
                        Icon(Icons.Rounded.Forum, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مجتمع Discord", color = RmaNeonPurple, maxLines = 1)
                    }
                }

                // Prominent Direct Web Link & Discord Sync Card on Main Home Screen
                RmaNeonCard(accentBorder = RmaCyberBlue.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = RmaCyberBlue)
                            Column {
                                Text("رابط واجهة RMA + بوت Discord", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "الأيقونة مطابقة لسيرفر Discord • الروم: $RMA_DISCORD_LOG_CHANNEL_NAME",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        RmaStatusPill(
                            label = if (discordWebhookConfigured) "BOT ON" else "LINK",
                            color = if (discordWebhookConfigured) RmaOnlineGreen else RmaNeonPurple,
                            containerColor = if (discordWebhookConfigured) RmaOnlineContainer else RmaRoyalPurple.copy(alpha = 0.25f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("RMA App Link", RMA_WEB_APP_URL))
                                Toast.makeText(context, "تم نسخ رابط واجهة RMA!", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_web_link_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("نسخ الرابط", maxLines = 1)
                        }
                        if (!localMode) {
                            Button(
                                onClick = onNavigateToDiscordSetup,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RmaRoyalPurple),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("setup_discord_webhook_button")
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (discordWebhookConfigured) "إعدادات البوت" else "ربط الإشعارات", maxLines = 1)
                            }
                        }
                    }
                }

                if (localMode) {
                    RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.45f)) {
                        Text(
                            "إدارة الاستضافة غير متاحة في الوضع المحلي",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "تشغيل السيرفرات والتحكم بها يحتاج اتصالًا بخدمات RMA السحابية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (servers.isEmpty()) {
                    Button(
                        onClick = onSeedBlueprint,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RmaRoyalPurple),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("seed_blueprint_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تهيئة المخطط الكامل (6 سيرفرات + 12 رتبة + 3 بوتات)", fontWeight = FontWeight.Bold)
                    }
                } else {
                    RmaNeonCard(accentBorder = RmaOnlineGreen.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("السيرفرات المسجلة في RMA Hosting", style = MaterialTheme.typography.titleMedium)
                                val running = servers.count { it.status == "RUNNING" }
                                Text(
                                    "${servers.size} سيرفرات محفوظة • $running قيد التشغيل • تعمل الواجهة بدون نت",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onNavigateToHosting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("go_hosting_button")
                            ) {
                                Text("إدارة")
                            }
                        }
                    }
                }
            }
        }

        // Section: 6 Spawns & 5 Independent Games
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = RmaCyberBlue)
                Text("الألعاب الخمس والـ Spawns الستة المستقلة", style = MaterialTheme.typography.titleLarge)
            }
        }

        items(RmaCatalog.spawnsAndRealms, key = { it.id }) { realm ->
            RealmCard(realm = realm)
        }

        // Section: 21 Minecraft Commands
        item {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = RmaNeonPurple)
                Text("نظام أوامر Minecraft (${RmaCatalog.commands.size} أمراً)", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = commandCategory == cat,
                        onClick = { commandCategory = cat },
                        label = { Text(cat, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RmaNeonPurple.copy(alpha = 0.25f),
                            selectedLabelColor = RmaNeonPurple
                        )
                    )
                }
            }
        }

        item {
            RmaNeonCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredCommands.forEach { cmd ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cmd.command,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RmaCyberBlue
                                )
                                Text(
                                    text = cmd.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = RmaSurfaceHigh
                                ) {
                                    Text(
                                        text = cmd.games,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RmaNeonPurple,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEditIpDialog) {
        EditNetworkConnectionDialog(
            prefs = offlinePrefs,
            onDismiss = { showEditIpDialog = false },
            onSave = { jIp, jPort, bIp, bPort, allVer ->
                onSaveConnectionInfo(jIp, jPort, bIp, bPort, allVer)
                showEditIpDialog = false
            }
        )
    }
}

@Composable
private fun ConnectionRow(
    badge: String,
    value: String,
    accent: Color,
    onCopy: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = RmaVoidBlack.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                Text(value, style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ $badge", tint = accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EditNetworkConnectionDialog(
    prefs: OfflineSnapshotPrefs,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit
) {
    var javaIp by remember { mutableStateOf(prefs.defaultJavaIp) }
    var javaPort by remember { mutableStateOf(prefs.defaultJavaPort.toString()) }
    var bedrockIp by remember { mutableStateOf(prefs.defaultBedrockIp) }
    var bedrockPort by remember { mutableStateOf(prefs.defaultBedrockPort.toString()) }
    var allVersions by remember { mutableStateOf(prefs.defaultAllVersions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل ايبي Java & Bedrock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = javaIp,
                        onValueChange = { javaIp = it },
                        label = { Text("Java IP") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("edit_java_ip_input")
                    )
                    OutlinedTextField(
                        value = javaPort,
                        onValueChange = { javaPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bedrockIp,
                        onValueChange = { bedrockIp = it },
                        label = { Text("Bedrock IP") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("edit_bedrock_ip_input")
                    )
                    OutlinedTextField(
                        value = bedrockPort,
                        onValueChange = { bedrockPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Bedrock Port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("edit_bedrock_port_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "دعم كل التحديثات (ViaVersion + Geyser)",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = allVersions, onCheckedChange = { allVersions = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(javaIp, javaPort, bedrockIp, bedrockPort, allVersions) },
                modifier = Modifier.testTag("save_connection_info_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RealmCard(realm: RmaGameRealm) {
    val accent = parseHexColor(realm.accentHex)
    RmaNeonCard(accentBorder = accent.copy(alpha = 0.5f)) {
        RmaArtworkImage(
            resId = realm.imageRes,
            contentDescription = realm.spawnTitle,
            aspectRatio = 16f / 9f,
            modifier = Modifier.clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(realm.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "Spawn: ${realm.spawnTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            RmaStatusPill(realm.software, accent, accent.copy(alpha = 0.14f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = realm.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            realm.features.forEach { feat ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RmaSurfaceHigh,
                    border = BorderStroke(1.dp, RmaOutline)
                ) {
                    Text(
                        text = feat,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Layers, contentDescription = null, tint = RmaOnlineGreen, modifier = Modifier.size(16.dp))
            Text(
                text = "تفاصيل الـ Spawn: ${realm.spawnHighlights.joinToString(" • ")}",
                style = MaterialTheme.typography.bodySmall,
                color = RmaOnlineGreen
            )
        }
    }
}
