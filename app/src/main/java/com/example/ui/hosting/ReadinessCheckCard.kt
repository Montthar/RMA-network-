package com.example.ui.hosting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CheckSeverity
import com.example.ui.components.RmaNeonCard
import com.example.ui.components.RmaStatusPill
import com.example.ui.theme.RmaAlertContainer
import com.example.ui.theme.RmaAlertRed
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaOnlineContainer
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaWarningAmber
import com.example.ui.theme.RmaWarningContainer
import com.example.viewmodel.DiagnosticsUiState

@Composable
fun ReadinessCheckCard(
    state: DiagnosticsUiState,
    onRunCheck: () -> Unit
) {
    val summaryPill = when (state) {
        is DiagnosticsUiState.Checking -> Triple("يفحص...", RmaCyberBlue, RmaElectricBlue.copy(alpha = 0.18f))
        is DiagnosticsUiState.Done -> {
            val errors = state.items.count { it.severity == CheckSeverity.ERROR }
            val warns = state.items.count { it.severity == CheckSeverity.WARNING }
            when {
                errors > 0 -> Triple("$errors خطأ", RmaAlertRed, RmaAlertContainer)
                warns > 0 -> Triple("$warns تنبيه", RmaWarningAmber, RmaWarningContainer)
                else -> Triple("جاهز", RmaOnlineGreen, RmaOnlineContainer)
            }
        }
        else -> Triple("فحص حي", RmaCyberBlue, RmaElectricBlue.copy(alpha = 0.18f))
    }

    RmaNeonCard(accentBorder = summaryPill.second.copy(alpha = 0.55f)) {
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
                Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = summaryPill.second, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        "فحص التشغيل ودخول اللاعبين والبوت",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "اختبار فعلي للـ IP، بورت Java/Bedrock، VPS، Modrinth، وDiscord",
                        style = MaterialTheme.typography.labelSmall,
                        color = RmaCyberBlue
                    )
                }
            }
            RmaStatusPill(summaryPill.first, summaryPill.second, summaryPill.third)
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onRunCheck,
            enabled = state !is DiagnosticsUiState.Checking,
            colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("run_readiness_check_button")
        ) {
            if (state is DiagnosticsUiState.Checking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("جاري الفحص الفعلي...")
            } else {
                Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("فحص الجاهزية الآن", fontWeight = FontWeight.Bold)
            }
        }

        if (state is DiagnosticsUiState.Done) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.items.forEach { item ->
                    val (icon, color, bg) = when (item.severity) {
                        CheckSeverity.OK -> Triple(Icons.Rounded.CheckCircle, RmaOnlineGreen, RmaOnlineContainer)
                        CheckSeverity.WARNING -> Triple(Icons.Rounded.WarningAmber, RmaWarningAmber, RmaWarningContainer)
                        CheckSeverity.ERROR -> Triple(Icons.Rounded.ErrorOutline, RmaAlertRed, RmaAlertContainer)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = bg.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE2E8F0))
                            }
                        }
                    }
                }
            }
        }
    }
}
