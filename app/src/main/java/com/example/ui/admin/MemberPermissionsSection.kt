package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RmaMember
import com.example.data.RmaPermissions
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaRoyalPurple
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyIdentityAndPermissionsCard(
    myMember: RmaMember?,
    isSuperOwner: Boolean,
    fallbackName: String,
    onSaveUsername: (String) -> Unit
) {
    var usernameInput by remember(myMember?.username, fallbackName) {
        mutableStateOf(myMember?.username?.ifBlank { fallbackName } ?: fallbackName)
    }

    val (roleLabel, roleColor, roleBg) = when {
        isSuperOwner -> Triple("رئيس السيرفر (OWNER)", RmaNeonPurple, RmaNeonPurple.copy(alpha = 0.2f))
        myMember?.role == "DELEGATED" -> Triple("صلاحيات مخصصة", RmaWarningAmber, RmaWarningContainer)
        else -> Triple("مضيف / مشغّل", RmaCyberBlue, RmaElectricBlue.copy(alpha = 0.18f))
    }

    RmaNeonCard(accentBorder = roleColor.copy(alpha = 0.65f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Badge, contentDescription = null, tint = roleColor)
                Text("حسابي واسمي في RMA", style = MaterialTheme.typography.titleMedium)
            }
            RmaStatusPill(roleLabel, roleColor, roleBg)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isSuperOwner) {
                "حسابك هو الحساب الرئيسي الموثّق وله كل صلاحيات إدارة السيرفر واستبدال الحزم ومنح الصلاحيات للآخرين."
            } else {
                "ضع الاسم الذي تريده ليتمكن رئيس السيرفر من العثور عليك ومنحك صلاحيات إضافية. مُعرّفك المختصر: ${myMember?.shortTag ?: ""}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = usernameInput,
                onValueChange = { usernameInput = it },
                label = { Text("الاسم الخاص بك") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("my_username_input")
            )
            Button(
                onClick = { onSaveUsername(usernameInput) },
                enabled = usernameInput.trim().length >= 2,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("save_my_username_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("حفظ")
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("صلاحياتك الفعّالة:", style = MaterialTheme.typography.labelMedium, color = RmaCyberBlue)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isSuperOwner) {
                PermissionChip("كل الصلاحيات (رئيس السيرفر)", RmaNeonPurple)
            } else {
                val activePerms = (RmaPermissions.defaultHostPermissions + (myMember?.permissions.orEmpty())).distinct()
                activePerms.forEach { key ->
                    PermissionChip(
                        RmaPermissions.labelFor(key),
                        if (key in RmaPermissions.defaultHostPermissions) RmaOnlineGreen else RmaWarningAmber
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerPermissionGrantCard(
    allMembers: List<RmaMember>,
    onUpdatePermissions: (RmaMember, Set<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var editingMember by remember { mutableStateOf<RmaMember?>(null) }

    val otherMembers = remember(allMembers, search) {
        val q = search.trim().lowercase()
        allMembers
            .filter { it.role != "OWNER" }
            .filter { q.isEmpty() || it.usernameLower.contains(q) || it.shortTag.lowercase().contains(q) }
    }

    val totalOtherCount = allMembers.count { it.role != "OWNER" }

    RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.75f)) {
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
                Icon(Icons.Rounded.ManageAccounts, contentDescription = null, tint = RmaNeonPurple)
                Text("اللاعبون الداخلون ومنح الصلاحيات", style = MaterialTheme.typography.titleMedium)
            }
            RmaStatusPill(
                label = "$totalOtherCount داخل",
                color = if (totalOtherCount > 0) RmaOnlineGreen else RmaCyberBlue,
                containerColor = if (totalOtherCount > 0) RmaOnlineContainer else RmaElectricBlue.copy(alpha = 0.18f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "ابحث بالاسم الذي وضعه أي مستخدم داخل التطبيق لمنحه صلاحيات مخصصة (إيقاف، جدولة، إنشاء، حذف، انتقال تلقائي، إلخ). المعرّف المختصر يمنع تشابه الأسماء.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Rounded.PersonSearch, contentDescription = null, tint = RmaCyberBlue) },
            label = { Text("اكتب اسم المستخدم للبحث...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_member_username_input")
        )
        Spacer(Modifier.height(10.dp))

        if (otherMembers.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = RmaSurfaceHigh
            ) {
                Text(
                    text = if (allMembers.count { it.role != "OWNER" } == 0) {
                        "لا توجد حسابات أخرى مسجلة بعد. عند دخول أي شخص ووضع اسمه سيظهر هنا فوراً."
                    } else {
                        "لا يوجد حساب يطابق البحث."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                otherMembers.forEach { member ->
                    val extraPermsList = member.permissions.filter { it !in RmaPermissions.defaultHostPermissions }
                    val extraCount = extraPermsList.size
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = RmaSurfaceHigh,
                        border = BorderStroke(
                            1.dp,
                            if (extraCount > 0) RmaWarningAmber.copy(alpha = 0.5f) else RmaOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(member.username, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(member.shortTag, style = MaterialTheme.typography.labelSmall, color = RmaCyberBlue)
                                }
                                val extraPerms = member.permissions.filter { it !in RmaPermissions.defaultHostPermissions }
                                Text(
                                    text = if (extraPerms.isNotEmpty()) "${extraPerms.size} صلاحيات مخصصة مضافة" else "صلاحيات افتراضية (تشغيل + استضافة)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (extraPerms.isNotEmpty()) RmaWarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (extraPerms.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        extraPerms.forEach { permKey ->
                                            PermissionChip(RmaPermissions.labelFor(permKey), RmaWarningAmber)
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = { editingMember = member },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RmaRoyalPurple),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("manage_member_${member.userId}")
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("الصلاحيات")
                            }
                        }
                    }
                }
            }
        }
    }

    editingMember?.let { member ->
        PermissionGrantDialog(
            member = member,
            onDismiss = { editingMember = null },
            onSave = { selectedExtras ->
                editingMember = null
                onUpdatePermissions(member, selectedExtras)
            }
        )
    }
}

@Composable
private fun PermissionGrantDialog(
    member: RmaMember,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var selected by remember(member.userId) {
        mutableStateOf(
            member.permissions
                .filter { it !in RmaPermissions.defaultHostPermissions }
                .toSet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("صلاحيات ${member.username} ${member.shortTag}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "تشغيل السيرفر ومشاركة جهازه للاستضافة مفعّلة افتراضياً للجميع. اختر الصلاحيات الإضافية:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                RmaPermissions.grantableSpecs.forEach { spec ->
                    val checked = selected.contains(spec.key)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selected = if (isChecked) selected + spec.key else selected - spec.key
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.labelAr, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text(spec.descriptionAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { selected = RmaPermissions.grantableSpecs.map { it.key }.toSet() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("منح الكل")
                    }
                    OutlinedButton(
                        onClick = { selected = emptySet() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("إرجاع للافتراضي")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selected) },
                modifier = Modifier.testTag("confirm_grant_permissions_button")
            ) {
                Text("حفظ الصلاحيات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun PermissionChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
