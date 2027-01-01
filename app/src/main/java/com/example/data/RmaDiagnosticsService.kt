package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

enum class CheckSeverity { OK, WARNING, ERROR }

data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val severity: CheckSeverity
)

class RmaDiagnosticsService(
    private val discordWebhookService: DiscordWebhookService = DiscordWebhookService()
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /** Dispatches a real power command to the owner's HTTPS RMA Engine VPS if configured. */
    suspend fun sendEnginePowerCommand(
        engineEndpoint: String,
        serverId: String,
        serverName: String,
        action: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = engineEndpoint.trim().trimEnd('/')
        if (!base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("رابط RMA Engine غير صالح (يجب أن يبدأ بـ https://)."))
        }
        try {
            val payload = JSONObject().apply {
                put("serverId", serverId)
                put("serverName", serverName)
                put("action", action)
                put("requestedAt", System.currentTimeMillis())
            }
            val request = Request.Builder()
                .url("$base/api/power")
                .header("User-Agent", "RMA-Network-App/1.0")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(request).execute().use { res ->
                if (res.isSuccessful) {
                    Result.success("HTTP ${res.code}")
                } else {
                    Result.failure(Exception("رد خادم VPS بحالة HTTP ${res.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception("تعذر الاتصال بـ VPS (${e.javaClass.simpleName})"))
        }
    }

    /** Runs real live checks for server reachability, player join readiness, Modrinth store, and bots. */
    suspend fun runDiagnostics(
        isOnline: Boolean,
        engineEndpoint: String?,
        javaIp: String,
        javaPort: Int,
        bedrockIp: String,
        bedrockPort: Int,
        allVersions: Boolean,
        webhookUrl: String,
        announcementWebhookUrl: String,
        servers: List<HostingServer>
    ): List<DiagnosticCheckItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<DiagnosticCheckItem>()

        // 1. Internet connectivity
        results += if (isOnline) {
            DiagnosticCheckItem("net", "اتصال الإنترنت", "متصل وجاهز للوصول للخدمات السحابية.", CheckSeverity.OK)
        } else {
            DiagnosticCheckItem("net", "اتصال الإنترنت", "لا يوجد اتصال بالإنترنت حالياً.", CheckSeverity.ERROR)
        }

        // 2. Java server TCP reachability (honest real Socket check)
        val cleanJavaIp = javaIp.trim()
        val isPlaceholderHost = cleanJavaIp.isBlank() || cleanJavaIp.endsWith(".local", ignoreCase = true)
        if (isPlaceholderHost) {
            results += DiagnosticCheckItem(
                "java_tcp",
                "دخول لاعبي Java ($cleanJavaIp:$javaPort)",
                "العنوان الحالي افتراضي (.local) وليس IP عاماً؛ لن يتمكن اللاعبون من الدخول حتى تضع IP/دومين خادمك الحقيقي.",
                CheckSeverity.WARNING
            )
        } else if (!isOnline) {
            results += DiagnosticCheckItem(
                "java_tcp",
                "دخول لاعبي Java ($cleanJavaIp:$javaPort)",
                "تعذر الفحص لعدم وجود إنترنت.",
                CheckSeverity.ERROR
            )
        } else {
            val tcpOk = tryTcpConnect(cleanJavaIp, javaPort)
            results += if (tcpOk) {
                DiagnosticCheckItem(
                    "java_tcp",
                    "دخول لاعبي Java ($cleanJavaIp:$javaPort)",
                    "البورت $javaPort مفتوح ويستجيب فعلياً لاستقبال اللاعبين.",
                    CheckSeverity.OK
                )
            } else {
                DiagnosticCheckItem(
                    "java_tcp",
                    "دخول لاعبي Java ($cleanJavaIp:$javaPort)",
                    "لا يوجد خادم Minecraft يستجيب على $cleanJavaIp:$javaPort (تأكد أن السيرفر مشغّل والبورت مفتوح بالجدار الناري).",
                    CheckSeverity.ERROR
                )
            }
        }

        // 3. Bedrock crossplay configuration check
        val cleanBeIp = bedrockIp.trim()
        val bePlaceholder = cleanBeIp.isBlank() || cleanBeIp.endsWith(".local", ignoreCase = true)
        results += if (bePlaceholder) {
            DiagnosticCheckItem(
                "bedrock_cfg",
                "دخول لاعبي Bedrock (UDP $bedrockPort)",
                "مضبوط على عنوان افتراضي؛ ضع IP/دومين حقيقي وافتح UDP $bedrockPort مع Geyser + Floodgate.",
                CheckSeverity.WARNING
            )
        } else {
            DiagnosticCheckItem(
                "bedrock_cfg",
                "دخول لاعبي Bedrock ($cleanBeIp:$bedrockPort)",
                "الإعدادات جاهزة (تحقق من فتح UDP $bedrockPort في استضافتك). كل التحديثات: ${if (allVersions) "مفعّلة" else "إصدار واحد"}.",
                CheckSeverity.OK
            )
        }

        // 4. RMA Engine VPS HTTPS endpoint check
        val cleanEngine = engineEndpoint?.trim().orEmpty()
        if (cleanEngine.isEmpty()) {
            results += DiagnosticCheckItem(
                "vps_engine",
                "تشغيل السيرفر عبر VPS (RMA Engine)",
                "غير مربوط حالياً؛ أزرار التشغيل تغيّر حالة لوحة التحكم فقط. اربط رابط HTTPS لـ VPS في تبويب الإدارة للتشغيل الفعلي داخل Docker.",
                CheckSeverity.WARNING
            )
        } else if (!cleanEngine.startsWith("https://")) {
            results += DiagnosticCheckItem(
                "vps_engine",
                "تشغيل السيرفر عبر VPS (RMA Engine)",
                "الرابط لا يبدأ بـ https:// ولن يُقبل لأسباب أمنية.",
                CheckSeverity.ERROR
            )
        } else if (isOnline) {
            val health = checkHttpsReachable("${cleanEngine.trimEnd('/')}/health")
            results += if (health.first) {
                DiagnosticCheckItem(
                    "vps_engine",
                    "تشغيل السيرفر عبر VPS (RMA Engine)",
                    "الخادم يستجيب (${health.second}).",
                    CheckSeverity.OK
                )
            } else {
                DiagnosticCheckItem(
                    "vps_engine",
                    "تشغيل السيرفر عبر VPS (RMA Engine)",
                    "تعذر الوصول إلى $cleanEngine (${health.second}).",
                    CheckSeverity.ERROR
                )
            }
        }

        // 5. Live Modrinth API v2 check (real plugin/mod store)
        if (isOnline) {
            val modrinthCheck = checkHttpsReachable("https://api.modrinth.com/v2/search?query=ViaVersion&limit=1")
            results += if (modrinthCheck.first) {
                DiagnosticCheckItem(
                    "modrinth",
                    "متجر الإضافات Modrinth",
                    "متصل ويعمل مباشرةً (${modrinthCheck.second}).",
                    CheckSeverity.OK
                )
            } else {
                DiagnosticCheckItem(
                    "modrinth",
                    "متجر الإضافات Modrinth",
                    "تعذر الوصول لمتجر Modrinth (${modrinthCheck.second}).",
                    CheckSeverity.ERROR
                )
            }
        }

        // 6. Discord Webhook configuration (for AI announcements & server logs)
        val effectiveWebhook = announcementWebhookUrl.ifBlank { webhookUrl }
        results += when {
            effectiveWebhook.isBlank() -> DiagnosticCheckItem(
                "discord_bot",
                "بوت التبليغات في Discord",
                "لم يتم ربط رابط Webhook بعد؛ الصق الرابط في تبويب الإدارة ليتمكن RMA AI من إرسال التبليغات الرسمية.",
                CheckSeverity.WARNING
            )
            !discordWebhookService.isValidWebhookUrl(effectiveWebhook) -> DiagnosticCheckItem(
                "discord_bot",
                "بوت التبليغات في Discord",
                "رابط Webhook غير صحيح؛ يجب أن يبدأ بـ https://discord.com/api/webhooks/",
                CheckSeverity.ERROR
            )
            else -> DiagnosticCheckItem(
                "discord_bot",
                "بوت التبليغات في Discord",
                "رابط Webhook صالح وجاهز للإرسال (يمكنك الضغط على «اختبار السجل» في تبويب الإدارة للتأكد).",
                CheckSeverity.OK
            )
        }

        // 7. Servers count check (for plugin-adding AI bot)
        results += if (servers.isEmpty()) {
            DiagnosticCheckItem(
                "servers_list",
                "قائمة السيرفرات لبوت الإضافات",
                "لا توجد سيرفرات بعد؛ أنشئ سيرفراً أو هيّئ الحزمة ليتمكن بوت RMA AI من إضافة الإضافات له.",
                CheckSeverity.WARNING
            )
        } else {
            val runningCount = servers.count { it.status == "RUNNING" }
            DiagnosticCheckItem(
                "servers_list",
                "قائمة السيرفرات (${servers.size} سيرفر)",
                "قيد التشغيل بلوحة التحكم: $runningCount • جاهز لتثبيت إضافات Modrinth وأوامر RMA AI.",
                CheckSeverity.OK
            )
        }

        results
    }

    private fun tryTcpConnect(host: String, port: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port.coerceIn(1, 65535)), 3500)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun checkHttpsReachable(url: String): Pair<Boolean, String> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RMA-Network-App/1.0 (https://discord.gg/pucc3pZV9)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res ->
                (res.code in 200..399) to "HTTP ${res.code}"
            }
        } catch (e: Exception) {
            false to e.javaClass.simpleName
        }
    }
}
