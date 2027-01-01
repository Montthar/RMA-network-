package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

const val RMA_DISCORD_GUILD_ID = "1587167755440750635"
const val RMA_DISCORD_ICON_URL = "https://cdn.discordapp.com/icons/1587167755440750635/518c3b20099f6d963cd55e656c0922b5.png?size=512"
const val RMA_DISCORD_LOG_CHANNEL_NAME = "#server-log"
const val RMA_WEB_APP_URL = "https://ais-pre-jzpe6kq52blrhhlhq6rlfs-774646823972.europe-west1.run.app"

class DiscordWebhookService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isValidWebhookUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://discord.com/api/webhooks/") ||
            trimmed.startsWith("https://discordapp.com/api/webhooks/") ||
            trimmed.startsWith("https://ptb.discord.com/api/webhooks/") ||
            trimmed.startsWith("https://canary.discord.com/api/webhooks/")
    }

    suspend fun sendEmbed(
        webhookUrl: String,
        title: String,
        description: String,
        colorDecimal: Int,
        fields: List<Pair<String, String>> = emptyList()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUrl = webhookUrl.trim()
        if (!isValidWebhookUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("رابط Webhook غير صالح. يجب أن يبدأ بـ https://discord.com/api/webhooks/")
            )
        }
        try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val fieldsArray = JSONArray().apply {
                fields.forEach { (k, v) ->
                    put(
                        JSONObject().apply {
                            put("name", k)
                            put("value", v.ifBlank { "-" })
                            put("inline", true)
                        }
                    )
                }
            }
            val embed = JSONObject().apply {
                put("title", title)
                put("description", description)
                put("color", colorDecimal)
                put("timestamp", isoFormat.format(Date()))
                put("thumbnail", JSONObject().put("url", RMA_DISCORD_ICON_URL))
                put("footer", JSONObject().put("text", "RMA NETWORK • Minecraft Bot Log"))
                if (fieldsArray.length() > 0) {
                    put("fields", fieldsArray)
                }
            }
            val payload = JSONObject().apply {
                put("username", "RMA Minecraft Bot")
                put("avatar_url", RMA_DISCORD_ICON_URL)
                put("embeds", JSONArray().put(embed))
            }

            val request = Request.Builder()
                .url(cleanUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        Exception("رفض Discord الإشعار (HTTP ${response.code}). تأكد من رابط Webhook وصلاحيات الروم.")
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendOfficialAnnouncement(
        webhookUrl: String,
        title: String,
        body: String,
        actorName: String,
        javaIp: String,
        javaPort: Int,
        bedrockIp: String,
        bedrockPort: Int,
        allVersions: Boolean,
        targetServer: String = "",
        pluginName: String = ""
    ): Result<Unit> {
        val fields = buildList {
            if (targetServer.isNotBlank()) add("السيرفر" to targetServer)
            if (pluginName.isNotBlank()) add("الإضافة المفعّلة" to pluginName)
            add("Java IP" to "$javaIp:$javaPort")
            add("Bedrock IP" to bedrockIp)
            add("Bedrock Port" to bedrockPort.toString())
            add("التحديثات المدعومة" to if (allVersions) "كل التحديثات (1.8–26.4.1 + Bedrock)" else "الإصدار الرسمي الحالي")
            add("بواسطة" to actorName.ifBlank { "إدارة RMA" })
        }
        return sendEmbed(
            webhookUrl = webhookUrl,
            title = "📢 تبليغ رسمي — ${title.ifBlank { "تحديث شبكة RMA NETWORK" }}",
            description = body.trim().ifBlank { "تم نشر تحديث رسمي جديد في شبكة RMA NETWORK." },
            colorDecimal = 0xA855F7,
            fields = fields
        )
    }
}
