package com.example.ui.hosting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HostingServer
import com.example.data.RMA_MAX_PLUGINS_PER_SERVER
import com.example.data.RMA_SLIMEPORT_ADDONS
import com.example.data.SlimeportAddonSpec
import com.example.data.missingSlimeportAddonsFor
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlimeportMissingAddonsWidget(
    servers: List<HostingServer>,
    canInstall: Boolean,
    isOnline: Boolean,
    onInstallOne: (HostingServer, String) -> Unit,
    onInstallAllMissing: (HostingServer, List<String>) -> Unit,
    onOpenMissingBrowser: (HostingServer) -> Unit
) {
    if (servers.isEmpty()) return

    var selectedServerId by remember(servers) {
        mutableStateOf(servers.first().id)
    }
    val activeServer = servers.firstOrNull { it.id == selectedServerId } ?: servers.first()
    val missingAddons = remember(activeServer.id, activeServer.plugins) {
        missingSlimeportAddonsFor(activeServer)
    }
    val totalCount = RMA_SLIMEPORT_ADDONS.size
    val installedCount = totalCount - missingAddons.size
    val progress = if (totalCount == 0) 1f else installedCount.toFloat() / totalCount.toFloat()
    val remainingSlots = (RMA_MAX_PLUGINS_PER_SERVER - activeServer.plugins.size).coerceAtLeast(0)

    RmaNeonCard(
        accentBorder = if (missingAddons.isEmpty()) RmaOnlineGreen.copy(alpha = 0.6f)
        else RmaWarningAmber.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (missingAddons.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (missingAddons.isEmpty()) RmaOnlineGreen else RmaWarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "إضافات غير موجودة بالسيرفر",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "مقترحات Slimeport • مثبت $installedCount من $totalCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue
                    )
                }
            }
            RmaStatusPill(
                label = if (missingAddons.isEmpty()) "مكتمل" else "ينقص ${missingAddons.size}",
                color = if (missingAddons.isEmpty()) RmaOnlineGreen else RmaWarningAmber,
                containerColor = if (missingAddons.isEmpty()) RmaOnlineContainer else RmaWarningContainer
            )
        }

        if (servers.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                servers.forEach { srv ->
                    val srvMissingCount = missingSlimeportAddonsFor(srv).size
                    FilterChip(
                        selected = srv.id == activeServer.id,
                        onClick = { selectedServerId = srv.id },
                        label = {
                            Text(
                                text = if (srvMissingCount > 0) "${srv.name} ($srvMissingCount)" else srv.name,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("missing_widget_server_${srv.id}")
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = if (missingAddons.isEmpty()) RmaOnlineGreen else RmaCyberBlue,
            trackColor = RmaSurfaceHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Spacer(Modifier.height(10.dp))
        if (missingAddons.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = RmaOnlineContainer.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, RmaOnlineGreen.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "جميع إضافات Slimeport الأساسية مضافة مسبقاً على ${activeServer.name}. يمكنك البحث عن إضافات أخرى غير موجودة عبر Modrinth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = RmaOnlineGreen,
                    modifier = Modifier.padding(10.dp)
                )
            }
        } else {
            Text(
                text = "اضغط على أي إضافة ناقصة لإضافتها لقائمة تثبيت ${activeServer.name}:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                missingAddons.forEach { addon ->
                    MissingAddonChip(
                        addon = addon,
                        enabled = canInstall && isOnline && remainingSlots > 0,
                        onClick = { onInstallOne(activeServer, addon.name) }
                    )
                }
            }
            if (!canInstall) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "إضافة Plugins تحتاج صلاحية إدارة الإضافات من رئيس السيرفر.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaWarningAmber
                )
            } else if (remainingSlots == 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "وصل ${activeServer.name} للحد الأقصى ($RMA_MAX_PLUGINS_PER_SERVER إضافة).",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaWarningAmber
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (missingAddons.isNotEmpty()) {
                Button(
                    onClick = {
                        onInstallAllMissing(activeServer, missingAddons.map { it.name })
                    },
                    enabled = canInstall && isOnline && remainingSlots > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RmaOnlineGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("install_all_missing_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "إضافة الناقصة (${missingAddons.size})",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = { onOpenMissingBrowser(activeServer) },
                border = BorderStroke(1.dp, RmaCyberBlue.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("browse_missing_modrinth_button")
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = RmaCyberBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "تصفح غير المثبتة",
                    color = RmaCyberBlue,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MissingAddonChip(
    addon: SlimeportAddonSpec,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RmaVoidBlack.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, if (enabled) RmaElectricBlue.copy(alpha = 0.55f) else RmaOutline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("missing_addon_${addon.slug}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "إضافة ${addon.name}",
                    tint = if (enabled) RmaOnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = addon.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = RmaSurfaceHigh
                ) {
                    Text(
                        text = addon.categoryAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaNeonPurple,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = addon.descriptionAr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
