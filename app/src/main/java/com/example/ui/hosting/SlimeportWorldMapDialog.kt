package com.example.ui.hosting

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.HostingServer
import com.example.data.ServerWorldProps
import com.example.data.SlimeportHelpers
import com.example.ui.theme.RmaCyberBlue
import com.example.ui.theme.RmaElectricBlue
import com.example.ui.theme.RmaNeonPurple
import com.example.ui.theme.RmaOnlineGreen
import com.example.ui.theme.RmaOutline
import com.example.ui.theme.RmaSurfaceHigh
import com.example.ui.theme.RmaVoidBlack

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SlimeportWorldMapDialog(
    servers: List<HostingServer>,
    worldPropsMap: Map<String, ServerWorldProps>,
    canEdit: Boolean,
    onSaveProps: (ServerWorldProps) -> Unit,
    onInstallBlueMap: (HostingServer) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedServerId by remember(servers) { mutableStateOf(servers.firstOrNull()?.id.orEmpty()) }
    val activeServer = servers.firstOrNull { it.id == selectedServerId } ?: servers.firstOrNull()
    val currentProps = activeServer?.let { worldPropsMap[it.id] } ?: ServerWorldProps(serverId = activeServer?.id.orEmpty())
    var urlInput by remember(activeServer?.id, currentProps.worldMapUrl) {
        mutableStateOf(currentProps.worldMapUrl)
    }
    var safeActiveUrl by remember(currentProps.worldMapUrl) {
        mutableStateOf(SlimeportHelpers.sanitizeMapUrl(currentProps.worldMapUrl))
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, tint = RmaCyberBlue)
                Column {
                    Text("خريطة العالم الحية", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "دعم مباشر لـ BlueMap / Dynmap / Squaremap",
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
                if (servers.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        servers.forEach { srv ->
                            FilterChip(
                                selected = srv.id == activeServer?.id,
                                onClick = { selectedServerId = srv.id },
                                label = { Text(srv.name, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (canEdit && activeServer != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("رابط الخريطة (https://...)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("world_map_url_input")
                        )
                        IconButton(
                            onClick = {
                                val sanitized = if (urlInput.isBlank()) "" else SlimeportHelpers.sanitizeMapUrl(urlInput)
                                if (urlInput.isNotBlank() && sanitized == null) {
                                    Toast.makeText(context, "أدخل رابطاً صحيحاً يبدأ بـ https:// أو http://", Toast.LENGTH_SHORT).show()
                                } else {
                                    safeActiveUrl = sanitized
                                    onSaveProps(currentProps.copy(serverId = activeServer.id, worldMapUrl = sanitized.orEmpty()))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "حفظ رابط الخريطة", tint = RmaOnlineGreen)
                        }
                    }
                }

                val mapUrl = safeActiveUrl
                if (mapUrl == null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = RmaVoidBlack,
                        border = BorderStroke(1.dp, RmaOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.Map,
                                contentDescription = null,
                                tint = RmaCyberBlue.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "لم يتم ربط رابط خريطة حية بعد",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "ثبّت إضافة BlueMap أو Dynmap على خادمك، ثم ضع رابط الخريطة بالأعلى لعرض العالم مباشرة داخل التطبيق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (activeServer != null && canEdit) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { onInstallBlueMap(activeServer) },
                                    border = BorderStroke(1.dp, RmaOnlineGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("إضافة BlueMap للسيرفر", color = RmaOnlineGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = RmaVoidBlack,
                        border = BorderStroke(1.dp, RmaCyberBlue.copy(alpha = 0.45f))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.setGeolocationEnabled(false)
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?
                                            ): Boolean {
                                                val target = request?.url ?: return true
                                                return if (target.scheme == "https" || target.scheme == "http") {
                                                    false
                                                } else {
                                                    true
                                                }
                                            }
                                        }
                                        loadUrl(mapUrl)
                                        webViewRef = this
                                    }
                                },
                                update = { webView ->
                                    if (webView.url != mapUrl) {
                                        webView.loadUrl(mapUrl)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { webViewRef?.reload() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تحديث")
                        }
                        Button(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapUrl)))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RmaElectricBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فتح خارجياً")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = RmaNeonPurple) }
        }
    )
}
