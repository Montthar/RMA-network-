package com.example.ui.hosting

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HostingServer
import com.example.data.ModrinthProject
import com.example.data.hasPluginInstalled
import com.example.ui.theme.RmaAlertRed
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack
import com.example.viewmodel.ModrinthUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModrinthPluginBrowserDialog(
    targetServer: HostingServer?,
    allServers: List<HostingServer>,
    state: ModrinthUiState,
    canInstall: Boolean,
    isOnline: Boolean,
    initialOnlyMissing: Boolean = false,
    onSearch: (String, String, String?) -> Unit,
    onInstallPlugin: (HostingServer, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var projectType by remember { mutableStateOf("plugin") }
    var onlyMissing by remember(initialOnlyMissing) { mutableStateOf(initialOnlyMissing) }
    var matchServerLoader by remember { mutableStateOf(false) }
    var selectedServerId by remember(targetServer, allServers) {
        mutableStateOf(targetServer?.id ?: allServers.firstOrNull()?.id.orEmpty())
    }
    val activeServer = allServers.firstOrNull { it.id == selectedServerId } ?: targetServer
    val activeLoader = activeServer?.software?.lowercase()
        ?.takeIf { it in setOf("paper", "purpur", "spigot", "velocity", "fabric", "forge", "neoforge") }
    val effectiveLoader = if (matchServerLoader) activeLoader else null

    val quickTags = if (projectType == "plugin") {
        listOf("BlueMap", "OpenInv", "ViaVersion", "Geyser", "Floodgate", "spark", "Chunky", "LuckPerms", "WorldGuard", "GrimAC", "Vault", "Slimefun", "EssentialsX")
    } else {
        listOf("Lithium", "FerriteCore", "Krypton", "Chunky", "spark")
    }

    LaunchedEffect(Unit) {
        if (isOnline && state is ModrinthUiState.Idle) {
            onSearch(if (initialOnlyMissing) "plugin" else "ViaVersion", projectType, effectiveLoader)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Extension, contentDescription = null, tint = RmaOnlineGreen)
                Column {
                    Text("متجر إضافات Modrinth", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "مثل Slimeport • بحث مباشر وإظهار غير المثبتة فقط",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (allServers.size > 1 && targetServer == null) {
                    Text("السيرفر المستهدف:", style = MaterialTheme.typography.labelSmall, color = RmaNeonPurple)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allServers.forEach { srv ->
                            FilterChip(
                                selected = srv.id == selectedServerId,
                                onClick = { selectedServerId = srv.id },
                                label = { Text(srv.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                } else if (activeServer != null) {
                    Text(
                        "تثبيت داخل: ${activeServer.name} (${activeServer.software})",
                        style = MaterialTheme.typography.labelMedium,
                        color = RmaNeonPurple
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = projectType == "plugin",
                        onClick = {
                            projectType = "plugin"
                            if (isOnline) onSearch(query.ifBlank { "ViaVersion" }, "plugin", effectiveLoader)
                        },
                        label = { Text("Plugins") }
                    )
                    FilterChip(
                        selected = projectType == "mod",
                        onClick = {
                            projectType = "mod"
                            if (isOnline) onSearch(query.ifBlank { "Lithium" }, "mod", effectiveLoader)
                        },
                        label = { Text("Mods") }
                    )
                    FilterChip(
                        selected = onlyMissing,
                        onClick = { onlyMissing = !onlyMissing },
                        label = { Text("غير المثبتة فقط") },
                        modifier = Modifier.testTag("modrinth_only_missing_chip")
                    )
                    if (activeLoader != null) {
                        FilterChip(
                            selected = matchServerLoader,
                            onClick = {
                                val next = !matchServerLoader
                                matchServerLoader = next
                                if (isOnline) {
                                    onSearch(
                                        query.ifBlank { if (projectType == "plugin") "ViaVersion" else "Lithium" },
                                        projectType,
                                        if (next) activeLoader else null
                                    )
                                }
                            },
                            label = { Text("متوافق: ${activeServer.software}") },
                            modifier = Modifier.testTag("modrinth_match_loader_chip")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("ابحث في Modrinth...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("modrinth_search_input")
                    )
                    Button(
                        onClick = { onSearch(query, projectType, effectiveLoader) },
                        enabled = isOnline,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("modrinth_search_button")
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "بحث")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickTags.forEach { tag ->
                        AssistChip(
                            onClick = {
                                query = tag
                                if (isOnline) onSearch(tag, projectType, effectiveLoader)
                            },
                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                when (state) {
                    is ModrinthUiState.Idle -> {
                        Text(
                            if (isOnline) "اكتب اسم الإضافة أو اختر من الاقتراحات بالأعلى."
                            else "البحث المباشر في Modrinth يتطلب اتصالاً بالإنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is ModrinthUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = RmaCyberBlue, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("جاري البحث المباشر في Modrinth...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is ModrinthUiState.Error -> {
                        Text(state.message, color = RmaAlertRed, style = MaterialTheme.typography.bodySmall)
                    }
                    is ModrinthUiState.Success -> {
                        val visibleItems = remember(state.items, activeServer?.plugins, onlyMissing) {
                            if (!onlyMissing || activeServer == null) {
                                state.items
                            } else {
                                state.items.filterNot { project ->
                                    hasPluginInstalled(activeServer.plugins, project.title, project.slug)
                                }
                            }
                        }
                        if (onlyMissing && activeServer != null && state.items.isNotEmpty()) {
                            Text(
                                text = "يعرض ${visibleItems.size} إضافة غير موجودة بالسيرفر من أصل ${state.items.size} نتيجة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = RmaOnlineGreen
                            )
                        }
                        if (visibleItems.isEmpty()) {
                            Text(
                                text = if (onlyMissing && state.items.isNotEmpty()) {
                                    "كل نتائج هذا البحث مضافة مسبقاً على ${activeServer?.name ?: "السيرفر"}! جرّب البحث عن اسم آخر أو عطّل فلتر «غير المثبتة فقط»."
                                } else {
                                    "لم يتم العثور على نتائج مطابقة."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(visibleItems, key = { it.id }) { project ->
                                    val alreadyAdded = activeServer != null &&
                                        hasPluginInstalled(activeServer.plugins, project.title, project.slug)
                                    ModrinthResultCard(
                                        project = project,
                                        alreadyAdded = alreadyAdded,
                                        canInstall = canInstall && activeServer != null,
                                        onInstall = {
                                            activeServer?.let { onInstallPlugin(it, project.title) }
                                        },
                                        onOpenPage = {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(project.pageUrl)))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (query.isNotBlank() && canInstall && activeServer != null) {
                Button(
                    onClick = { onInstallPlugin(activeServer, query.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = RmaNeonPurple)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إضافة يدوية")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModrinthResultCard(
    project: ModrinthProject,
    alreadyAdded: Boolean,
    canInstall: Boolean,
    onInstall: () -> Unit,
    onOpenPage: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = RmaVoidBlack.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, if (alreadyAdded) RmaOnlineGreen.copy(alpha = 0.5f) else RmaOutline)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        project.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "بواسطة ${project.author} • ${formatDownloads(project.downloads)} تحميل",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue
                    )
                }
                IconButton(onClick = onOpenPage) {
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "فتح صفحة Modrinth",
                        tint = RmaNeonPurple,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (project.description.isNotBlank()) {
                Text(
                    project.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (project.categories.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    project.categories.forEach { cat ->
                        Surface(shape = RoundedCornerShape(6.dp), color = RmaSurfaceHigh) {
                            Text(
                                cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = RmaNeonPurple,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onInstall,
                enabled = canInstall && !alreadyAdded,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (alreadyAdded) RmaSurfaceHigh else RmaOnlineGreen,
                    contentColor = if (alreadyAdded) RmaOnlineGreen else Color.Black
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("install_modrinth_${project.slug}")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when {
                        alreadyAdded -> "مضاف مسبقاً للسيرفر"
                        !canInstall -> "يتطلب صلاحية إدارة الإضافات"
                        else -> "إضافة للسيرفر"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatDownloads(count: Long): String = when {
    count >= 1_000_000 -> "${count / 1_000_000}M+"
    count >= 1_000 -> "${count / 1_000}K+"
    else -> count.toString()
}
