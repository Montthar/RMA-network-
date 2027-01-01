package com.example.ui.hosting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.RmaNeonCard
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaVoidBlack
import com.example.ui.theme.RmaWarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlimeportToolsHubCard(
    playersCount: Int,
    hasLinkedMap: Boolean,
    onOpenWorldMap: () -> Unit,
    onOpenPlayers: () -> Unit,
    onOpenWorldProps: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenLanJoin: () -> Unit
) {
    RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.55f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(20.dp))
            Column {
                Text(
                    "ميزات Slimeport المدمجة",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "خريطة العالم • بطاقات اللاعبين • إعدادات العالم • النسخ والاستعادة • LAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaCyberBlue
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SlimeportToolTile(
                title = "خريطة العالم",
                subtitle = if (hasLinkedMap) "مربوطة وجاهزة" else "BlueMap / Dynmap",
                icon = Icons.Rounded.Map,
                accent = RmaCyberBlue,
                tag = "open_world_map_tool",
                onClick = onOpenWorldMap
            )
            SlimeportToolTile(
                title = "بطاقات اللاعبين",
                subtitle = if (playersCount > 0) "$playersCount لاعب مسجل" else "الحقائب والمواقع",
                icon = Icons.Rounded.People,
                accent = RmaNeonPurple,
                tag = "open_player_cards_tool",
                onClick = onOpenPlayers
            )
            SlimeportToolTile(
                title = "إعدادات العالم",
                subtitle = "الحيوانات والحقائب",
                icon = Icons.Rounded.Tune,
                accent = RmaWarningAmber,
                tag = "open_world_props_tool",
                onClick = onOpenWorldProps
            )
            SlimeportToolTile(
                title = "نسخ واستعادة",
                subtitle = "الهاتف أو Drive",
                icon = Icons.Rounded.Backup,
                accent = RmaOnlineGreen,
                tag = "open_backup_restore_tool",
                onClick = onOpenBackupRestore
            )
            SlimeportToolTile(
                title = "دخول LAN / Bedrock",
                subtitle = "فتح مباشر بنقرة",
                icon = Icons.Rounded.Wifi,
                accent = RmaElectricBlue,
                tag = "open_lan_join_tool",
                onClick = onOpenLanJoin
            )
        }
    }
}

@Composable
private fun SlimeportToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = RmaVoidBlack.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
