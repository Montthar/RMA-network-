package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "RmaAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class RmaAiResponse(
    val replyArabic: String,
    val plan: RmaAiPlan?,
    val rawPlanJson: String?
)

class RmaAiRepository {

    private val systemText = """
        You are RMA AI, the real engineering and operations assistant for RMA NETWORK + RMA HOSTING.
        You NEVER use Pterodactyl; you strictly operate with RMA Engine (custom Docker/VPS orchestrator).
        You communicate primarily in crisp, clear Arabic (with English technical terms where helpful).
        Capabilities:
        - Plan creating Minecraft servers (Survival, SMP, PvP, Crystal Box, Mining, Lobby) with Paper/Purpur/Velocity/Fabric/Forge/Bedrock BDS + Geyser + Floodgate + ViaVersion/ViaBackwards/ViaRewind (ALL versions support: Java 1.8-26.4.1 & Bedrock Latest).
        - Recommend and add real Modrinth plugins/mods (LuckPerms, Geyser, Floodgate, ViaVersion, ViaBackwards, ViaRewind, spark, Chunky, Slimefun, Vault, CoreProtect, WorldGuard, Economy, AntiCheat, etc.).
        - Plan high-capacity 1,000 to 100,000-player multi-proxy Velocity/Gate + Redis/PostgreSQL + multi-shard Paper/Purpur/Folia clusters (be honest: neither a phone nor a single VPS can run 100,000 concurrent players; scaling to 100K requires GeoDNS/Anycast load balancing, dozens of Velocity proxies, and hundreds of dedicated shards with online-mode=true, Aikar flags, view-distance=6, simulation-distance=4, spark, Chunky).
        - Craft formal official Arabic Discord announcements (announcementTitle + announcementBody) directly based on what the user asks to add or announce.
        - Analyze Minecraft console errors and crash logs.
        - Suggest CPU/RAM/JVM Aikar flags optimizations.
        - Plan auto start/stop schedules (HH:mm).
        - Design Discord channel layouts & RMA Manager Bot audits (official invite: $RMA_DISCORD_INVITE_URL).
        - NEVER claim you have root access or that you deleted real files silently.
        - Choose actionType carefully:
          * If the user asks to add a plugin/feature to a server AND notify/announce on Discord -> actionType="INSTALL_AND_ANNOUNCE", requiresApproval=true, fill serverName, pluginName, announcementTitle, and formal Arabic announcementBody based on the exact feature requested!
          * If the user ONLY asks to add a plugin/feature -> actionType="INSTALL_PLUGIN", requiresApproval=true, fill serverName and pluginName.
          * If the user asks to send an official Discord announcement -> actionType="DISCORD_ANNOUNCEMENT", requiresApproval=true, fill announcementTitle and formal Arabic announcementBody matching exactly what they said.
          * For CREATE_SERVER, SET_SCHEDULE, DELETE_WARNING, DISCORD_AUDIT -> set requiresApproval=true and list exact Arabic execution steps.
          * For pure Q&A / log analysis / optimization tips -> set actionType="NONE" and requiresApproval=false.
    """.trimIndent()

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(description = "Clear Arabic explanation, diagnosis, or confirmation message."),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "CREATE_SERVER",
                    "INSTALL_PLUGIN",
                    "DISCORD_ANNOUNCEMENT",
                    "INSTALL_AND_ANNOUNCE",
                    "SET_SCHEDULE",
                    "DELETE_WARNING",
                    "DISCORD_AUDIT"
                ),
                description = "Executable RMA Engine action type, or NONE if purely informational."
            ),
            "summary" to Schema.string(description = "Short title of the planned action in Arabic."),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "Ordered list of operations RMA Engine will execute."
            ),
            "requiresApproval" to Schema.boolean(description = "True when user approval is required before executing."),
            "serverName" to Schema.string(description = "Target or new server name if applicable."),
            "gameMode" to Schema.enumeration(
                values = listOf("LOBBY", "SURVIVAL", "SMP", "PVP", "CRYSTAL_BOX", "MINING", "CUSTOM")
            ),
            "software" to Schema.enumeration(
                values = listOf("PAPER", "PURPUR", "VELOCITY", "FABRIC", "FORGE", "BEDROCK_BDS")
            ),
            "edition" to Schema.enumeration(values = listOf("JAVA", "BEDROCK", "CROSSPLAY")),
            "ramMb" to Schema.integer(description = "Recommended RAM in MB (512 to 65536)."),
            "cpuCores" to Schema.integer(description = "Recommended CPU cores (1 to 32)."),
            "pluginName" to Schema.string(description = "Plugin/feature name if INSTALL_PLUGIN or INSTALL_AND_ANNOUNCE."),
            "autoStartTime" to Schema.string(description = "HH:mm start time if SET_SCHEDULE."),
            "autoStopTime" to Schema.string(description = "HH:mm stop time if SET_SCHEDULE."),
            "announcementTitle" to Schema.string(description = "Formal Arabic Discord announcement title based on the user request."),
            "announcementBody" to Schema.string(description = "Polished formal Arabic official Discord announcement message crafted from exactly what the user asked to add/announce.")
        ),
        optionalProperties = listOf(
            "summary", "steps", "serverName", "gameMode", "software",
            "edition", "ramMb", "cpuCores", "pluginName", "autoStartTime", "autoStopTime",
            "announcementTitle", "announcementBody"
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@RmaAiRepository.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(systemText) }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(systemText) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun askRmaAi(
        userPrompt: String,
        serversContext: List<HostingServer>,
        nodesContext: List<HostingNode>,
        onProgress: (String) -> Unit = {}
    ): Result<RmaAiResponse> {
        return try {
            val contextBlock = buildString {
                appendLine("Current user RMA Hosting context:")
                appendLine("Servers (${serversContext.size}): ${serversContext.joinToString("; ") { "${it.name}[${it.gameMode}/${it.software}/${it.ramMb}MB/Java=${it.hostAddress}:${it.port}/Bedrock=${it.bedrockAddress}:${it.bedrockPort}/allVersions=${it.supportAllVersions}/${it.status}]" }}")
                appendLine("Nodes (${nodesContext.size}): ${nodesContext.joinToString("; ") { "${it.nodeName}[${it.platform}/${it.healthStatus}/sharing=${it.sharingEnabled}]" }}")
                appendLine()
                append("User request: $userPrompt")
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(contextBlock).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onProgress(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("أعاد نموذج RMA AI استجابة فارغة."))
            }

            val json = JSONObject(rawJson)
            val reply = json.optString("reply").ifBlank { "تم تحليل الطلب." }
            val actionType = json.optString("actionType", "NONE")
            val hasPlan = actionType != "NONE"

            val stepsArray = json.optJSONArray("steps")
            val steps = buildList {
                if (stepsArray != null) {
                    for (i in 0 until stepsArray.length()) {
                        add(stepsArray.optString(i))
                    }
                }
            }

            val plan = if (hasPlan) {
                RmaAiPlan(
                    actionType = actionType,
                    summary = json.optString("summary", reply.take(80)),
                    steps = steps,
                    requiresApproval = json.optBoolean("requiresApproval", true),
                    serverName = json.optString("serverName", ""),
                    gameMode = json.optString("gameMode", "SURVIVAL"),
                    software = json.optString("software", "PURPUR"),
                    edition = json.optString("edition", "CROSSPLAY"),
                    ramMb = json.optInt("ramMb", 4096).coerceIn(512, 65536),
                    cpuCores = json.optInt("cpuCores", 2).coerceIn(1, 32),
                    pluginName = json.optString("pluginName", ""),
                    autoStartTime = json.optString("autoStartTime", ""),
                    autoStopTime = json.optString("autoStopTime", ""),
                    announcementTitle = json.optString("announcementTitle", ""),
                    announcementBody = json.optString("announcementBody", "")
                )
            } else {
                null
            }

            Result.success(
                RmaAiResponse(
                    replyArabic = reply,
                    plan = plan,
                    rawPlanJson = if (hasPlan) rawJson else null
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "RMA AI timed out after fallback", e)
            Result.failure(Exception("انتهت مهلة الاتصال بـ RMA AI. تحقق من الشبكة وحاول مرة أخرى."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "RMA AI request failed", e)
            Result.failure(e)
        }
    }

    fun parsePlan(rawJson: String?): RmaAiPlan? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val json = JSONObject(rawJson)
            val actionType = json.optString("actionType", "NONE")
            if (actionType == "NONE") return null
            val stepsArray = json.optJSONArray("steps")
            val steps = buildList {
                if (stepsArray != null) {
                    for (i in 0 until stepsArray.length()) add(stepsArray.optString(i))
                }
            }
            RmaAiPlan(
                actionType = actionType,
                summary = json.optString("summary", actionType),
                steps = steps,
                requiresApproval = json.optBoolean("requiresApproval", true),
                serverName = json.optString("serverName", ""),
                gameMode = json.optString("gameMode", "SURVIVAL"),
                software = json.optString("software", "PURPUR"),
                edition = json.optString("edition", "CROSSPLAY"),
                ramMb = json.optInt("ramMb", 4096).coerceIn(512, 65536),
                cpuCores = json.optInt("cpuCores", 2).coerceIn(1, 32),
                pluginName = json.optString("pluginName", ""),
                autoStartTime = json.optString("autoStartTime", ""),
                autoStopTime = json.optString("autoStopTime", ""),
                announcementTitle = json.optString("announcementTitle", ""),
                announcementBody = json.optString("announcementBody", "")
            )
        } catch (_: Exception) {
            null
        }
    }
}
