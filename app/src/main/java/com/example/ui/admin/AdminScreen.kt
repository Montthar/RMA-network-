package com.example.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.AuditLogEntry
import com.example.data.BotConfig
import com.example.data.HostingNode
import com.example.data.HostingServer
import com.example.data.OfflineSnapshotPrefs
import com.example.data.RMA_DISCORD_INVITE_URL
import com.example.data.RMA_DISCORD_LOG_CHANNEL_NAME
import com.example.data.RankConfig
import com.example.data.RmaCatalog
import com.example.data.RmaMember
import com.example.data.UserProfile
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.components.parseHexColor
import com.example.ui.components.pinRmaToHomeScreen
import com.example.ui.theme.RmaAlertRed
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaRoyalPurple
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminScreen(
    isSuperOwner: Boolean,
    isLocalMode: Boolean = true,
    canManageRanks: Boolean,
    canManageBots: Boolean,
    canViewAudit: Boolean,
    fallbackName: String,
    myMember: RmaMember?,
    allMembers: List<RmaMember>,
    profile: UserProfile?,
    servers: List<HostingServer>,
    nodes: List<HostingNode>,
    ranks: List<RankConfig>,
    bots: List<BotConfig>,
    auditLogs: List<AuditLogEntry>,
    offlinePrefs: OfflineSnapshotPrefs,
    onSaveMyUsername: (String) -> Unit,
    onUpdateMemberPermissions: (RmaMember, Set<String>) -> Unit,
    onToggleRankSync: (RankConfig, Boolean) -> Unit,
    onUpdateEngineEndpoint: (String) -> Unit,
    onSaveDiscordWebhook: (String, String, Boolean, Boolean) -> Unit,
    onTestDiscordWebhook: (String) -> Unit,
    onTestDiscordAnnouncement: (String) -> Unit,
    onRunManagerAudit: () -> Unit,
    onShortcutPinned: () -> Unit,
    onOptionalCloudSignIn: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var endpointInput by remember(profile?.engineEndpoint) { mutableStateOf(profile?.engineEndpoint.orEmpty()) }
    var webhookInput by remember(offlinePrefs.discordWebhookUrl) { mutableStateOf(offlinePrefs.discordWebhookUrl) }
    var announcementWebhookInput by remember(offlinePrefs.discordAnnouncementWebhookUrl) { mutableStateOf(offlinePrefs.discordAnnouncementWebhookUrl) }
    var notifyJoin by remember(offlinePrefs.discordNotifyJoin) { mutableStateOf(offlinePrefs.discordNotifyJoin) }
    var notifyServer by remember(offlinePrefs.discordNotifyServerState) { mutableStateOf(offlinePrefs.discordNotifyServerState) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Every user sees their own editable username & active permissions
        item {
            MyIdentityAndPermissionsCard(
                myMember = myMember,
                isSuperOwner = isSuperOwner,
                fallbackName = fallbackName,
                onSaveUsername = onSaveMyUsername
            )
        }

        // Super Owner ONLY: Grant/revoke granular permissions by username
        if (isSuperOwner) {
            item {
                OwnerPermissionGrantCard(
                    allMembers = allMembers,
                    onUpdatePermissions = onUpdateMemberPermissions
                )
            }
        }

        // Real Metrics Overview
        item {
            RmaNeonCard(accentBorder = RmaCyberBlue.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = RmaCyberBlue)
                    Text("إحصائيات شبكة RMA", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdminStat("السيرفرات", "${servers.size}", RmaCyberBlue, Modifier.weight(1f))
                    AdminStat("قيد التشغيل", "${servers.count { it.status == "RUNNING" }}", RmaOnlineGreen, Modifier.weight(1f))
                    AdminStat("الداخلون", if (isSuperOwner) "${allMembers.size}" else "-", RmaNeonPurple, Modifier.weight(1f))
                    AdminStat("الرتب", "${ranks.size}", RmaWarningAmber, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                val sharedRam = nodes.filter { it.sharingEnabled }.sumOf { it.ramSharedGb }
                Text(
                    "إجمالي RAM المشاركة من الأجهزة الموافِقة: ${sharedRam} GB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Owner ONLY: RMA Engine VPS Endpoint & Discord Webhook
        if (isSuperOwner) {
            item {
                RmaNeonCard(accentBorder = RmaRoyalPurple.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = RmaNeonPurple)
                        Text("ربط محرك RMA Engine على VPS", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "أدخل رابط HTTPS لخادم RMA Engine الخاص بك (بدون Pterodactyl).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = { endpointInput = it },
                        label = { Text("https://engine.yourdomain.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUpdateEngineEndpoint(endpointInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_engine_endpoint_button")
                        ) {
                            Text("حفظ الرابط")
                        }
                        OutlinedButton(
                            onClick = { pinRmaToHomeScreen(context, onShortcutPinned) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تثبيت بالرئيسية")
                        }
                    }
                }
            }

            item {
                RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.65f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Forum, contentDescription = null, tint = RmaNeonPurple)
                            Text("إشعارات Discord ($RMA_DISCORD_LOG_CHANNEL_NAME)", style = MaterialTheme.typography.titleMedium)
                        }
                        RmaStatusPill(
                            label = if (offlinePrefs.discordWebhookUrl.isNotBlank()) "LINKED" else "SETUP",
                            color = if (offlinePrefs.discordWebhookUrl.isNotBlank()) RmaOnlineGreen else RmaWarningAmber,
                            containerColor = if (offlinePrefs.discordWebhookUrl.isNotBlank()) RmaOnlineContainer else RmaWarningContainer
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = webhookInput,
                        onValueChange = { webhookInput = it },
                        label = { Text("Webhook السجل (#server-log)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discord_webhook_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = announcementWebhookInput,
                        onValueChange = { announcementWebhookInput = it },
                        label = { Text("Webhook التبليغات الرسمية (#announcements - اختياري)") },
                        supportingText = { Text("إذا تركته فارغاً، تُرسل التبليغات الرسمية تلقائياً إلى روم #server-log.") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discord_announcement_webhook_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إشعار عند الدخول للشبكة", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = notifyJoin, onCheckedChange = { notifyJoin = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إشعار عند تشغيل/إطفاء/استبدال السيرفر", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = notifyServer, onCheckedChange = { notifyServer = it })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveDiscordWebhook(webhookInput, announcementWebhookInput, notifyJoin, notifyServer) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_discord_webhook_button")
                        ) {
                            Text("حفظ الربط")
                        }
                        OutlinedButton(
                            onClick = { onTestDiscordWebhook(webhookInput) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RmaNeonPurple),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_discord_webhook_button")
                        ) {
                            Text("اختبار السجل", color = RmaNeonPurple)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onTestDiscordAnnouncement(announcementWebhookInput) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RmaCyberBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_discord_announcement_button")
                    ) {
                        Text("تجربة إرسال تبليغ رسمي للديسكورد", color = RmaCyberBlue)
                    }
                }
            }
        }

        // Ranks Matrix
        if (ranks.isNotEmpty()) {
            item {
                Text("نظام الرتب والصلاحيات (${ranks.size} رتبة)", style = MaterialTheme.typography.titleLarge)
            }
            items(ranks, key = { it.id }) { rank ->
                val color = parseHexColor(rank.colorHex)
                RmaNeonCard(accentBorder = color.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RmaStatusPill(rank.code, color, color.copy(alpha = 0.16f))
                                Text("أولوية ${rank.priority}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "الصلاحيات: ${rank.permissions.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Discord", style = MaterialTheme.typography.labelSmall, color = RmaNeonPurple)
                            Switch(
                                checked = rank.discordSynced,
                                onCheckedChange = { onToggleRankSync(rank, it) },
                                enabled = canManageRanks
                            )
                        }
                    }
                }
            }
        }

        // Discord Bots & Community
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = RmaNeonPurple)
                    Text("بوتات Discord والمجتمع", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RMA_DISCORD_INVITE_URL))) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("دخول")
                }
            }
        }

        items(bots, key = { it.id }) { bot ->
            RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(bot.botName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    RmaStatusPill(
                        bot.connectionState,
                        if (bot.connectionState == "CONFIGURED") RmaOnlineGreen else RmaWarningAmber,
                        if (bot.connectionState == "CONFIGURED") RmaOnlineContainer else RmaWarningContainer
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(bot.auditSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (bot.botKey == "MANAGER_BOT" && canManageBots) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRunManagerAudit,
                        colors = ButtonDefaults.buttonColors(containerColor = RmaRoyalPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_manager_audit_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("توليد تقرير فحص RMA Manager Bot")
                    }
                }
            }
        }

        // Discord Channel Architecture
        item {
            RmaNeonCard {
                Text("هيكل رومات Discord (6 أقسام / 23 روم)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RmaCatalog.discordCategories.forEach { cat ->
                        Column {
                            Text(cat.name, style = MaterialTheme.typography.labelMedium, color = RmaNeonPurple)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                cat.channels.forEach { ch ->
                                    Surface(shape = RoundedCornerShape(8.dp), color = RmaSurfaceHigh) {
                                        Text(
                                            "#$ch",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RmaCyberBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Audit Logs (Only visible to Owner or VIEW_AUDIT holders)
        if (canViewAudit) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = RmaCyberBlue)
                    Text("سجل التدقيق والأمان (${auditLogs.size})", style = MaterialTheme.typography.titleLarge)
                }
            }
            items(auditLogs.take(25), key = { it.id }) { log ->
                val sevColor = when (log.severity) {
                    "CRITICAL" -> RmaAlertRed
                    "WARNING" -> RmaWarningAmber
                    "SUCCESS" -> RmaOnlineGreen
                    else -> RmaCyberBlue
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = RmaSurfaceHigh,
                    border = BorderStroke(1.dp, sevColor.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.title, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                            Text("${log.actorName} • ${log.category}", style = MaterialTheme.typography.labelSmall, color = sevColor)
                        }
                        if (log.detail.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Mode & Optional Cloud Sync
        item {
            if (isLocalMode) {
                RmaNeonCard(accentBorder = RmaOnlineGreen.copy(alpha = 0.55f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = RmaOnlineGreen)
                        Text("الوضع المباشر (بدون تسجيل دخول / بدون مفتاح)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "التطبيق يعمل الآن بالكامل بدون تسجيل دخول وبدون أي مفتاح API. بيانات السيرفرات والرتب والإعدادات تُحفظ محلياً على جهازك، والذكاء الاصطناعي وModrinth وDiscord متاحون مباشرة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOptionalCloudSignIn,
                        border = BorderStroke(1.dp, RmaCyberBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("optional_cloud_signin_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = RmaCyberBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("مزامنة سحابية اختيارية عبر Google", color = RmaCyberBlue, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, RmaAlertRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = RmaAlertRed)
                    Spacer(Modifier.width(8.dp))
                    Text("العودة للوضع المحلي (تسجيل الخروج)", color = RmaAlertRed, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AdminStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
