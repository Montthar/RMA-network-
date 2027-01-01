package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.AiMessage
import com.example.data.RmaAiPlan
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
import com.example.ui.theme.RmaRoyalPurple
import com.example.ui.theme.RmaSurfaceElevated
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer
import com.example.viewmodel.AiComposerState

@Composable
fun RmaAiScreen(
    isOnline: Boolean,
    discordWebhookConfigured: Boolean,
    messages: List<AiMessage>,
    composerState: AiComposerState,
    isBusy: Boolean,
    onSendPrompt: (String) -> Unit,
    parsePlan: (String?) -> RmaAiPlan?,
    onApprovePlan: (AiMessage, RmaAiPlan) -> Unit,
    onRejectPlan: (AiMessage) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "أضف إضافة Economy لسيرفر Survival وبلغ الديسكورد إعلان رسمي",
        "بلغ الديسكورد تبليغ رسمي بتحديث جديد ويدعم كل الإصدارات",
        "أضف إضافة ViaVersion لسيرفر PvP وبلغ الديسكورد",
        "أنشئ سيرفر Survival جديد 6GB RAM",
        "ثبت LuckPerms على سيرفر RMA-Survival",
        "اضبط تشغيل تلقائي 14:00 وإطفاء 02:00",
        "حلل خطأ OutOfMemoryError في Console"
    )

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            RmaConnectionBanner(isOnline = isOnline)
        }

        // Quick Action Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = { input = prompt },
                    label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = RmaNeonPurple,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = RmaSurfaceElevated
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    RmaNeonCard(accentBorder = RmaNeonPurple.copy(alpha = 0.6f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = RmaNeonPurple)
                            Text("مساعد RMA AI الحقيقي", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "اكتب طلبك بالعربية أو الإنجليزية. سأفهمه، أجهز خطة تنفيذ آمنة عبر RMA Engine، وأطلب موافقتك قبل إنشاء أو تعديل أي بيانات مهمة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    AiMessageBubble(
                        message = msg,
                        plan = parsePlan(msg.planJson),
                        discordWebhookConfigured = discordWebhookConfigured,
                        isBusy = isBusy,
                        onApprove = { plan -> onApprovePlan(msg, plan) },
                        onReject = { onRejectPlan(msg) }
                    )
                }
            }

            if (composerState is AiComposerState.Thinking) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = RmaRoyalPurple.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, RmaNeonPurple.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = RmaNeonPurple, strokeWidth = 2.dp)
                            Text("RMA AI يحلل الطلب ويعد الخطة...", style = MaterialTheme.typography.bodySmall, color = RmaNeonPurple)
                        }
                    }
                }
            }

            if (composerState is AiComposerState.Error) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RmaAlertContainer,
                        border = BorderStroke(1.dp, RmaAlertRed.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = RmaAlertRed)
                            Text(composerState.message, style = MaterialTheme.typography.bodySmall, color = RmaAlertRed)
                        }
                    }
                }
            }
        }

        // Bottom Composer
        Surface(
            color = RmaSurfaceElevated,
            border = BorderStroke(1.dp, RmaOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("اكتب طلبك لـ RMA AI...", style = MaterialTheme.typography.bodySmall) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (input.isNotBlank() && composerState !is AiComposerState.Thinking) {
                            onSendPrompt(input)
                            input = ""
                        }
                    },
                    enabled = isOnline && input.isNotBlank() && composerState !is AiComposerState.Thinking,
                    modifier = Modifier
                        .background(
                            color = if (isOnline && input.isNotBlank()) RmaNeonPurple else RmaOutline,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiMessage,
    plan: RmaAiPlan?,
    discordWebhookConfigured: Boolean,
    isBusy: Boolean,
    onApprove: (RmaAiPlan) -> Unit,
    onReject: () -> Unit
) {
    val isUser = message.sender == "USER"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) RmaElectricBlue.copy(alpha = 0.28f) else RmaSurfaceElevated,
            border = BorderStroke(
                1.dp,
                if (isUser) RmaCyberBlue.copy(alpha = 0.6f) else RmaNeonPurple.copy(alpha = 0.45f)
            ),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = if (isUser) "أنت" else "RMA AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) RmaCyberBlue else RmaNeonPurple,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (plan != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0A0E1C),
                        border = BorderStroke(1.dp, RmaOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("خطة التنفيذ: ${plan.actionType}", style = MaterialTheme.typography.labelMedium, color = RmaCyberBlue)
                                when (message.approvalState) {
                                    "EXECUTED" -> RmaStatusPill("تم التنفيذ", RmaOnlineGreen, RmaOnlineContainer)
                                    "REJECTED" -> RmaStatusPill("مرفوضة", RmaAlertRed, RmaAlertContainer)
                                    "PENDING" -> RmaStatusPill("بانتظار الموافقة", RmaWarningAmber, RmaWarningContainer)
                                }
                            }
                            if (plan.summary.isNotBlank()) {
                                Text(plan.summary, style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                            plan.steps.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            val hasAnnouncement = plan.announcementTitle.isNotBlank() || plan.announcementBody.isNotBlank() ||
                                plan.actionType == "DISCORD_ANNOUNCEMENT" || plan.actionType == "INSTALL_AND_ANNOUNCE"
                            if (hasAnnouncement) {
                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = RmaRoyalPurple.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, RmaNeonPurple.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = RmaNeonPurple, modifier = Modifier.size(16.dp))
                                            Text(
                                                "معاينة التبليغ الرسمي للديسكورد",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RmaNeonPurple,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (plan.announcementTitle.isNotBlank()) {
                                            Text(
                                                plan.announcementTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (plan.announcementBody.isNotBlank()) {
                                            Text(
                                                plan.announcementBody,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFE2E8F0)
                                            )
                                        }
                                        if (!discordWebhookConfigured) {
                                            Text(
                                                "تنبيه: لم يتم ربط رابط Webhook للديسكورد بعد في تبويب الإدارة؛ لن يُرسل التبليغ حتى تقوم بلصق الرابط.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RmaWarningAmber
                                            )
                                        }
                                    }
                                }
                            }

                            if (message.approvalState == "PENDING") {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onApprove(plan) },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = RmaOnlineGreen, contentColor = Color.Black),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("approve_ai_plan_${message.id}")
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("موافقة وتنفيذ", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onReject,
                                        enabled = !isBusy,
                                        border = BorderStroke(1.dp, RmaAlertRed),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("reject_ai_plan_${message.id}")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, tint = RmaAlertRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("رفض", color = RmaAlertRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
