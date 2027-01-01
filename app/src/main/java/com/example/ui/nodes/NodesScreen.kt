package com.example.ui.nodes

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.HostingNode
import com.example.ui.components.EmptyBlueprintPlaceholder
import com.example.ui.components.RmaConnectionBanner
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaAlertContainer
import com.example.ui.theme.RmaAlertRed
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

@Composable
fun NodesScreen(
    isOnline: Boolean,
    currentUserId: String,
    isSuperOwner: Boolean,
    canTriggerFailover: Boolean,
    nodes: List<HostingNode>,
    lastFailoverSteps: List<String>,
    isBusy: Boolean,
    onRegisterNode: (HostingNode) -> Unit,
    onToggleSharing: (HostingNode, Boolean) -> Unit,
    onTriggerFailover: (HostingNode) -> Unit,
    onDeleteNode: (HostingNode) -> Unit
) {
    var showAddNode by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            RmaConnectionBanner(isOnline = isOnline)
        }

        item {
            RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.6f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = RmaCyberBlue)
                    Text("أجهزة الاستضافة الموزعة (Hosting Nodes)", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "يمكن لأي عضو تسجيل جهازه كمستضيف بديل بموافقته الصريحة، بحيث ينتقل إليه السيرفر عند انقطاع الجهاز الأساسي. لا يتم استخدام موارد أي جهاز بدون موافقة صاحبه.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showAddNode = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_add_node_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("اجعل جهازك عقدة استضافة بموافقتك")
                }
            }
        }

        if (lastFailoverSteps.isNotEmpty()) {
            item {
                RmaNeonCard(accentBorder = RmaWarningAmber.copy(alpha = 0.7f)) {
                    Text("تقرير آخر عملية انتقال تلقائي (Failover)", style = MaterialTheme.typography.titleMedium, color = RmaWarningAmber)
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RmaVoidBlack,
                        border = BorderStroke(1.dp, RmaOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            lastFailoverSteps.forEach { step ->
                                Text(step, style = MaterialTheme.typography.bodySmall, color = RmaCyberBlue)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "تنويه تقني: الانتقال التلقائي ليس فورياً ويعتمد على سلامة آخر نسخة احتياطية وتوفر الإنترنت في الجهاز البديل.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (nodes.isEmpty()) {
            item {
                EmptyBlueprintPlaceholder(
                    title = "لا توجد أجهزة استضافة مسجلة",
                    description = "سجّل جهازك الأساسي أو ساهم بجهاز احتياطي لاستقبال السيرفر عند الانتقال التلقائي."
                )
            }
        } else {
            items(nodes, key = { it.id }) { node ->
                val isMine = node.userId == currentUserId
                NodeItemCard(
                    node = node,
                    isMine = isMine,
                    canManageNode = isMine || isSuperOwner,
                    canTriggerFailover = canTriggerFailover,
                    isOnline = isOnline,
                    isBusy = isBusy,
                    onToggleSharing = { enabled -> onToggleSharing(node, enabled) },
                    onTriggerFailover = { onTriggerFailover(node) },
                    onDelete = { onDeleteNode(node) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddNode) {
        AddNodeDialog(
            onDismiss = { showAddNode = false },
            onAdd = { node ->
                showAddNode = false
                onRegisterNode(node)
            }
        )
    }
}

@Composable
private fun NodeItemCard(
    node: HostingNode,
    isMine: Boolean,
    canManageNode: Boolean,
    canTriggerFailover: Boolean,
    isOnline: Boolean,
    isBusy: Boolean,
    onToggleSharing: (Boolean) -> Unit,
    onTriggerFailover: () -> Unit,
    onDelete: () -> Unit
) {
    val (color, bg) = when (node.healthStatus) {
        "ONLINE" -> RmaOnlineGreen to RmaOnlineContainer
        "OFFLINE" -> RmaAlertRed to RmaAlertContainer
        else -> RmaWarningAmber to RmaWarningContainer
    }
    RmaNeonCard(accentBorder = color.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(node.nodeName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    "${if (isMine) "جهازك" else "المضيف: ${node.ownerUsername}"} • ${node.platform} • أولوية #${node.failoverPriority}",
                    style = MaterialTheme.typography.labelSmall,
                    color = RmaCyberBlue
                )
            }
            RmaStatusPill(node.healthStatus, color, bg)
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NodeMetric("RAM مشاركة", "${node.ramSharedGb}/${node.ramTotalGb} GB", Modifier.weight(1f))
            NodeMetric("CPU مشارك", "${node.cpuSharedCores}/${node.cpuTotalCores} C", Modifier.weight(1f))
            NodeMetric("التخزين", "${node.storageSharedGb} GB", Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = RmaOnlineGreen, modifier = Modifier.size(16.dp))
                Text(
                    if (node.consentAccepted) "موافقة المالك موثقة" else "بانتظار موافقة المالك",
                    style = MaterialTheme.typography.bodySmall,
                    color = RmaOnlineGreen
                )
            }
            Switch(
                checked = node.sharingEnabled,
                onCheckedChange = onToggleSharing,
                enabled = isOnline && node.consentAccepted && canManageNode,
                modifier = Modifier.testTag("toggle_node_${node.id}")
            )
        }

        if (canTriggerFailover || canManageNode) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canTriggerFailover) {
                    OutlinedButton(
                        onClick = onTriggerFailover,
                        enabled = isOnline && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RmaWarningAmber),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("failover_node_${node.id}")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = RmaWarningAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("نقل السيرفر (Failover)", color = RmaWarningAmber, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (canManageNode) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "إلغاء تسجيل الجهاز", tint = RmaAlertRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = RmaSurfaceHigh
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddNodeDialog(
    onDismiss: () -> Unit,
    onAdd: (HostingNode) -> Unit
) {
    var name by remember { mutableStateOf("RMA-Node-EU-1") }
    var platform by remember { mutableStateOf("LINUX_VPS") }
    var ramTotal by remember { mutableFloatStateOf(16f) }
    var ramShare by remember { mutableFloatStateOf(8f) }
    var cpuTotal by remember { mutableFloatStateOf(8f) }
    var cpuShare by remember { mutableFloatStateOf(4f) }
    var storageShare by remember { mutableFloatStateOf(80f) }
    var priority by remember { mutableFloatStateOf(1f) }
    var consent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val platforms = listOf("LINUX_VPS", "DOCKER_HOST", "WINDOWS_AGENT", "MONITOR_ONLY")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل عقدة استضافة جديدة") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الجهاز / العقدة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("النظام المتوافق", style = MaterialTheme.typography.labelLarge, color = RmaCyberBlue)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    platforms.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("إجمالي RAM: ${ramTotal.toInt()} GB | مشاركة: ${ramShare.toInt().coerceAtMost(ramTotal.toInt())} GB", style = MaterialTheme.typography.bodySmall)
                Slider(value = ramTotal, onValueChange = { ramTotal = it }, valueRange = 4f..128f)
                Slider(value = ramShare, onValueChange = { ramShare = it }, valueRange = 1f..ramTotal)

                Text("إجمالي CPU: ${cpuTotal.toInt()} Cores | مشاركة: ${cpuShare.toInt().coerceAtMost(cpuTotal.toInt())} Cores", style = MaterialTheme.typography.bodySmall)
                Slider(value = cpuTotal, onValueChange = { cpuTotal = it }, valueRange = 2f..64f)
                Slider(value = cpuShare, onValueChange = { cpuShare = it }, valueRange = 1f..cpuTotal)

                Text("التخزين المشارك: ${storageShare.toInt()} GB", style = MaterialTheme.typography.bodySmall)
                Slider(value = storageShare, onValueChange = { storageShare = it }, valueRange = 10f..500f)

                Text("أولوية الانتقال التلقائي (1 = أعلى): #${priority.toInt()}", style = MaterialTheme.typography.bodySmall)
                Slider(value = priority, onValueChange = { priority = it }, valueRange = 1f..10f, steps = 8)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text(
                        "أوافق صراحةً على مشاركة الموارد المحددة فقط مع إمكانية الإيقاف بأمان في أي وقت.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.trim().length < 2 -> error = "أدخل اسماً صالحاً للجهاز."
                        !consent -> error = "يجب الموافقة الصريحة على مشاركة الموارد."
                        else -> {
                            val totalR = ramTotal.toLong()
                            val totalC = cpuTotal.toLong()
                            onAdd(
                                HostingNode(
                                    nodeName = name.trim(),
                                    platform = platform,
                                    ramTotalGb = totalR,
                                    ramSharedGb = ramShare.toLong().coerceIn(0L, totalR),
                                    cpuTotalCores = totalC,
                                    cpuSharedCores = cpuShare.toLong().coerceIn(0L, totalC),
                                    storageSharedGb = storageShare.toLong(),
                                    sharingEnabled = true,
                                    consentAccepted = true,
                                    healthStatus = "ONLINE",
                                    failoverPriority = priority.toLong()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_add_node_button")
            ) {
                Text("تسجيل الجهاز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
