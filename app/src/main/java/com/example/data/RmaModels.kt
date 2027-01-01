package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val RMA_DISCORD_INVITE_URL = "https://discord.gg/pucc3pZV9"
const val RMA_OWNER_EMAIL = "nkn661646@gmail.com"
const val RMA_DEFAULT_JAVA_IP = "play.rma-network.local"
const val RMA_DEFAULT_JAVA_PORT = 25565L
const val RMA_DEFAULT_BEDROCK_IP = "play.rma-network.local"
const val RMA_DEFAULT_BEDROCK_PORT = 19132L
const val RMA_ALL_VERSIONS_LABEL = "يدعم كل التحديثات: Java 1.8–26.4.1 + Bedrock Latest"
const val RMA_HIGH_CAPACITY_PLAYERS = 100_000L
val RMA_ALL_VERSIONS_PLUGINS: List<String> = listOf(
    "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"
)
val RMA_OPTIMIZATION_PLUGINS: List<String> = listOf(
    "spark", "Chunky", "LuckPerms", "ViaVersion", "ViaBackwards", "ViaRewind", "Geyser", "Floodgate"
)

const val RMA_MAX_PLUGINS_PER_SERVER = 25

data class SlimeportAddonSpec(
    val name: String,
    val slug: String,
    val categoryAr: String,
    val descriptionAr: String
)

val RMA_SLIMEPORT_ADDONS: List<SlimeportAddonSpec> = listOf(
    SlimeportAddonSpec("ViaVersion", "viaversion", "تحديثات", "دخول الإصدارات الأحدث تلقائياً"),
    SlimeportAddonSpec("ViaBackwards", "viabackwards", "تحديثات", "دخول الإصدارات الأقدم 1.9–1.20"),
    SlimeportAddonSpec("ViaRewind", "viarewind", "تحديثات", "دعم إصدار 1.8 الكلاسيكي"),
    SlimeportAddonSpec("Geyser", "geyser", "كروس بلاي", "دخول لاعبي Bedrock من الجوال"),
    SlimeportAddonSpec("Floodgate", "floodgate", "كروس بلاي", "دخول Bedrock بدون حساب Java"),
    SlimeportAddonSpec("BlueMap", "bluemap", "خريطة حية", "خريطة عالم ثلاثية الأبعاد مباشرة"),
    SlimeportAddonSpec("OpenInv", "openinv", "اللاعبون", "فحص حقائب اللاعبين مثل Slimeport"),
    SlimeportAddonSpec("spark", "spark", "أداء", "مراقبة الـ TPS واستهلاك الموارد"),
    SlimeportAddonSpec("Chunky", "chunky", "أداء", "توليد العالم مسبقاً لمنع اللاق"),
    SlimeportAddonSpec("LuckPerms", "luckperms", "إدارة", "نظام الرتب والصلاحيات"),
    SlimeportAddonSpec("WorldGuard", "worldguard", "حماية", "حماية المناطق من التخريب"),
    SlimeportAddonSpec("Vault", "vault", "أساسيات", "ربط الاقتصاد والرتب بين الإضافات"),
    SlimeportAddonSpec("EssentialsX", "essentialsx", "أساسيات", "الأوامر الأساسية والبيوت والانتقال"),
    SlimeportAddonSpec("GrimAC", "grimac", "حماية", "مكافحة الغش والهاكات"),
    SlimeportAddonSpec("Slimefun", "slimefun4", "محتوى", "آلات ومغامرات ومحتوى إضافي ضخم")
)

fun hasPluginInstalled(existingPlugins: List<String>, candidateName: String, candidateSlug: String = candidateName): Boolean {
    val normName = candidateName.trim().lowercase().replace("-", "").replace("_", "")
    val normSlug = candidateSlug.trim().lowercase().replace("-", "").replace("_", "")
    return existingPlugins.any { installed ->
        val normInstalled = installed.trim().lowercase().replace("-", "").replace("_", "")
        normInstalled == normName || normInstalled == normSlug ||
            (normSlug.isNotBlank() && (normInstalled.contains(normSlug) || normSlug.contains(normInstalled) && normInstalled.length >= 4))
    }
}

fun missingSlimeportAddonsFor(server: HostingServer): List<SlimeportAddonSpec> =
    RMA_SLIMEPORT_ADDONS.filterNot { addon ->
        hasPluginInstalled(server.plugins, addon.name, addon.slug)
    }

data class RmaPermissionSpec(
    val key: String,
    val labelAr: String,
    val descriptionAr: String,
    val defaultForAll: Boolean = false
)

object RmaPermissions {
    const val START_SERVER = "START_SERVER"
    const val HOST_NODE = "HOST_NODE"
    const val STOP_SERVER = "STOP_SERVER"
    const val BACKUP_SERVER = "BACKUP_SERVER"
    const val CREATE_SERVER = "CREATE_SERVER"
    const val DELETE_SERVER = "DELETE_SERVER"
    const val MANAGE_SCHEDULE = "MANAGE_SCHEDULE"
    const val MANAGE_PLUGINS = "MANAGE_PLUGINS"
    const val TRIGGER_FAILOVER = "TRIGGER_FAILOVER"
    const val MANAGE_RANKS = "MANAGE_RANKS"
    const val MANAGE_BOTS = "MANAGE_BOTS"
    const val VIEW_AUDIT = "VIEW_AUDIT"
    const val FULL_ADMIN = "FULL_ADMIN"

    val defaultHostPermissions: List<String> = listOf(START_SERVER, HOST_NODE)

    val allSpecs: List<RmaPermissionSpec> = listOf(
        RmaPermissionSpec(START_SERVER, "تشغيل السيرفر", "مسموح افتراضياً لجميع الحسابات", true),
        RmaPermissionSpec(HOST_NODE, "مشاركة جهازه للاستضافة", "مسموح افتراضياً عند الانتقال (Failover)", true),
        RmaPermissionSpec(STOP_SERVER, "إطفاء وإعادة تشغيل السيرفر", "إيقاف أو إعادة تشغيل أي سيرفر مشترك"),
        RmaPermissionSpec(BACKUP_SERVER, "نسخ احتياطية", "أخذ نسخة احتياطية من السيرفرات"),
        RmaPermissionSpec(CREATE_SERVER, "إنشاء سيرفرات", "إضافة سيرفر Minecraft جديد للشبكة"),
        RmaPermissionSpec(DELETE_SERVER, "حذف سيرفرات", "حذف سيرفر من RMA Hosting"),
        RmaPermissionSpec(MANAGE_SCHEDULE, "تعديل الجدولة", "تعديل أوقات التشغيل والإطفاء التلقائي"),
        RmaPermissionSpec(MANAGE_PLUGINS, "إضافة Plugins", "تثبيت إضافات في قائمة السيرفر"),
        RmaPermissionSpec(TRIGGER_FAILOVER, "تشغيل الانتقال التلقائي", "نقل السيرفرات بين أجهزة الاستضافة"),
        RmaPermissionSpec(MANAGE_RANKS, "إدارة الرتب", "تعديل مزامنة رتب الشبكة مع Discord"),
        RmaPermissionSpec(MANAGE_BOTS, "إدارة البوتات", "تشغيل فحص وتقارير RMA Manager Bot"),
        RmaPermissionSpec(VIEW_AUDIT, "عرض سجل التدقيق", "مشاهدة جميع عمليات النظام والأمان"),
        RmaPermissionSpec(FULL_ADMIN, "مشرف عام", "كل الصلاحيات عدا تعديل صلاحيات الرئيس/المالك")
    )

    val grantableSpecs: List<RmaPermissionSpec> = allSpecs.filter { !it.defaultForAll }

    fun labelFor(key: String): String = allSpecs.firstOrNull { it.key == key }?.labelAr ?: key
}

@Keep
@IgnoreExtraProperties
data class RmaMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val role: String = "HOST_PLAYER",
    val permissions: List<String> = RmaPermissions.defaultHostPermissions,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPermission(perm: String, isSuperOwner: Boolean): Boolean {
        if (isSuperOwner) return true
        if (perm == RmaPermissions.START_SERVER || perm == RmaPermissions.HOST_NODE) return true
        return permissions.contains(RmaPermissions.FULL_ADMIN) || permissions.contains(perm)
    }

    val shortTag: String
        get() = "#${userId.takeLast(4).ifEmpty { "0000" }}"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredEdition: String = "CROSSPLAY",
    val engineEndpoint: String? = null,
    val vpsConnected: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HostingServer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val gameMode: String = "SURVIVAL",
    val edition: String = "CROSSPLAY",
    val mcVersion: String = "26.4.1",
    val software: String = "PURPUR",
    val ramMb: Long = 4096L,
    val cpuCores: Long = 2L,
    val storageGb: Long = 25L,
    val port: Long = RMA_DEFAULT_JAVA_PORT,
    val hostAddress: String = RMA_DEFAULT_JAVA_IP,
    val bedrockAddress: String = RMA_DEFAULT_BEDROCK_IP,
    val bedrockPort: Long = RMA_DEFAULT_BEDROCK_PORT,
    val supportAllVersions: Boolean = true,
    val maxPlayers: Long = RMA_HIGH_CAPACITY_PLAYERS,
    val status: String = "STOPPED",
    val autoStartEnabled: Boolean = false,
    val autoStartTime: String = "14:00",
    val autoStopEnabled: Boolean = false,
    val autoStopTime: String = "02:00",
    val assignedNodeId: String? = null,
    val plugins: List<String> = emptyList(),
    val backupCount: Long = 0L,
    val lastConsoleLine: String = "[RMA Engine] بانتظار ربط عقدة VPS أو تشغيل الأمر.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HostingNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nodeName: String = "",
    val ownerUsername: String = "RMA Operator",
    val platform: String = "LINUX_VPS",
    val ramTotalGb: Long = 16L,
    val ramSharedGb: Long = 8L,
    val cpuTotalCores: Long = 8L,
    val cpuSharedCores: Long = 4L,
    val storageSharedGb: Long = 100L,
    val sharingEnabled: Boolean = false,
    val consentAccepted: Boolean = false,
    val healthStatus: String = "STANDBY",
    val failoverPriority: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RankConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "MEMBER",
    val displayName: String = "Member",
    val colorHex: String = "#94A3B8",
    val priority: Long = 10L,
    val permissions: List<String> = emptyList(),
    val gameScopes: List<String> = listOf("ALL"),
    val discordSynced: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorName: String = "RMA Operator",
    val category: String = "SERVER",
    val title: String = "",
    val detail: String = "",
    val severity: String = "INFO",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val actionType: String? = null,
    val planJson: String? = null,
    val approvalState: String = "NONE",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BotConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val botKey: String = "NETWORK_BOT",
    val botName: String = "RMA NETWORK BOT",
    val connectionState: String = "READY_FOR_TOKEN",
    val monitoredChannels: List<String> = emptyList(),
    val auditSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RmaAiPlan(
    val actionType: String = "NONE",
    val summary: String = "",
    val steps: List<String> = emptyList(),
    val requiresApproval: Boolean = false,
    val serverName: String = "",
    val gameMode: String = "SURVIVAL",
    val software: String = "PURPUR",
    val edition: String = "CROSSPLAY",
    val ramMb: Int = 4096,
    val cpuCores: Int = 2,
    val pluginName: String = "",
    val autoStartTime: String = "",
    val autoStopTime: String = "",
    val announcementTitle: String = "",
    val announcementBody: String = ""
)

data class RmaGameRealm(
    val id: String,
    val name: String,
    val spawnTitle: String,
    val software: String,
    val description: String,
    val features: List<String>,
    val spawnHighlights: List<String>,
    @DrawableRes val imageRes: Int,
    val accentHex: String
)

data class RmaCommandSpec(
    val command: String,
    val description: String,
    val games: String,
    val minRank: String,
    val category: String
)

data class RmaDiscordCategory(
    val name: String,
    val channels: List<String>,
    val accessNote: String
)

object RmaCatalog {
    val spawnsAndRealms: List<RmaGameRealm> = listOf(
        RmaGameRealm(
            id = "LOBBY",
            name = "RMA MAIN LOBBY",
            spawnTitle = "RMA MAIN LOBBY",
            software = "Velocity Proxy + Paper",
            description = "الردهة الرئيسية للانتقال بين جميع ألعاب الشبكة مع دعم Java و Bedrock عبر Geyser و Floodgate.",
            features = listOf("بوابات انتقال للألعاب الخمس", "NPCs تفاعلية", "لوحات إحصائيات ورتب", "منصة فعاليات ودعم"),
            spawnHighlights = listOf("شعار RMA المضيء", "منطقة الاستقبال", "بوابات نيون زرقاء وبنفسجية", "مكتب الإدارة والدعم"),
            imageRes = R.drawable.img_rma_lobby,
            accentHex = "#38BDF8"
        ),
        RmaGameRealm(
            id = "SURVIVAL",
            name = "RMA SURVIVAL",
            spawnTitle = "RMA SURVIVAL SPAWN",
            software = "Purpur 26.4.1",
            description = "عالم Survival مستقل مع اقتصاد متكامل، حماية أراضي، منازل وWarps، مهام يومية، وتطوير المعدات.",
            features = listOf("اقتصاد ومتجر", "حماية الأراضي", "منازل و Warps", "مهام يومية", "تطوير الأدوات", "أصدقاء وفعاليات"),
            spawnHighlights = listOf("جزيرة ليلية بجسور أوبسيديان", "أشجار كريستال بنفسجية", "منطقة السوق والبنك", "منصة المهام اليومية"),
            imageRes = R.drawable.img_realm_survival,
            accentHex = "#22D3EE"
        ),
        RmaGameRealm(
            id = "SMP",
            name = "RMA SMP",
            spawnTitle = "RMA SMP SPAWN",
            software = "Paper 26.4.1",
            description = "عالم SMP اجتماعي مستقل للبناء والتحالفات والتجارة بين اللاعبين والمهام الجماعية والمستويات.",
            features = listOf("نظام بناء ومنازل", "تحالفات", "تجارة بين اللاعبين", "حماية ممتلكات", "مهام جماعية", "مستويات وتقدم"),
            spawnHighlights = listOf("ساحة تحالفات مستقلة", "لوحة عقود التجارة", "مبنى المجلس المركزي", "بوابات العشائر"),
            imageRes = R.drawable.img_rma_lobby,
            accentHex = "#A855F7"
        ),
        RmaGameRealm(
            id = "PVP",
            name = "RMA PVP",
            spawnTitle = "RMA PVP SPAWN",
            software = "Purpur PvP Tuned",
            description = "عالم قتال تنافسي بساحات متعددة ومباريات 1v1 وفرق ونظام نقاط وترتيب وإحصائيات يومية.",
            features = listOf("ساحات متعددة", "مباريات 1v1", "مباريات فرق", "تصنيف ونقاط", "إحصائيات ومكافآت"),
            spawnHighlights = listOf("مدرج قتال عائم", "لوحة المتصدرين", "بوابات الدخول السريع", "منطقة التدريب والإحماء"),
            imageRes = R.drawable.img_realm_pvp,
            accentHex = "#60A5FA"
        ),
        RmaGameRealm(
            id = "CRYSTAL_BOX",
            name = "RMA CRYSTAL BOX",
            spawnTitle = "RMA CRYSTAL SPAWN",
            software = "Purpur Low-Latency",
            description = "عالم Crystal PvP مستقل بساحات كريستال وتجهيزات وصناديق ومباريات فردية وجماعية.",
            features = listOf("ساحات Crystal PvP", "صناديق وتجهيزات", "مباريات فردية وجماعية", "تصنيف ومكافآت", "مناطق تحدي"),
            spawnHighlights = listOf("منصات أوبسيديان مضيئة", "بلورات End Crystal بنفسجية", "منطقة تجهيز الكيتات", "أقواس طاقة زرقاء"),
            imageRes = R.drawable.img_realm_pvp,
            accentHex = "#C084FC"
        ),
        RmaGameRealm(
            id = "MINING",
            name = "RMA RESOURCE / MINING",
            spawnTitle = "RMA MINING SPAWN",
            software = "Paper 26.4.1",
            description = "عالم موارد وتعدين مستقل بمناطق متعددة وتطوير أدوات ومستويات وقتال ومتجر بيع الموارد.",
            features = listOf("مناطق تعدين متنوعة", "تطوير أدوات التعدين", "مستويات ومهام", "نظام قتال", "متجر بيع موارد"),
            spawnHighlights = listOf("كهف ديـب سـليت مضاء", "عروق ألماس سماوية", "عناقيد أميثيست بنفسجية", "محطة البيع والتطوير"),
            imageRes = R.drawable.img_realm_mining,
            accentHex = "#38BDF8"
        )
    )

    val defaultRanks: List<Triple<String, String, List<String>>> = listOf(
        Triple("OWNER", "#FF3B5C", listOf("*", "rma.engine.admin", "rma.rank.grant", "rma.discord.sync")),
        Triple("CO-OWNER", "#FF6B4A", listOf("rma.admin.*", "rma.rank.grant", "rma.discord.sync")),
        Triple("MANAGER", "#A855F7", listOf("rma.staff.*", "rma.server.manage", "rma.rank.grant")),
        Triple("HEAD ADMIN", "#8B5CF6", listOf("rma.admin.ban", "rma.admin.audit", "rma.server.restart")),
        Triple("ADMIN", "#3B82F6", listOf("rma.admin.kick", "rma.admin.mute", "rma.server.status")),
        Triple("MODERATOR", "#0EA5E9", listOf("rma.mod.mute", "rma.mod.warn", "rma.mod.reports")),
        Triple("HELPER", "#2DD4BF", listOf("rma.help.chat", "rma.help.tickets", "rma.help.mute.short")),
        Triple("DEVELOPER", "#22D3EE", listOf("rma.dev.plugins", "rma.dev.console.ro", "rma.dev.logs")),
        Triple("VIP", "#FACC15", listOf("rma.perk.home.5", "rma.perk.color", "rma.queue.priority")),
        Triple("MVP", "#38BDF8", listOf("rma.perk.home.10", "rma.perk.fly.lobby", "rma.perk.kits")),
        Triple("ELITE", "#C084FC", listOf("rma.perk.home.20", "rma.perk.nick", "rma.perk.vaults")),
        Triple("MEMBER", "#94A3B8", listOf("rma.core.spawn", "rma.core.home.2", "rma.core.shop"))
    )

    val commands: List<RmaCommandSpec> = listOf(
        RmaCommandSpec("/spawn", "العودة لنقطة الظهور الخاصة باللعبة", "جميع الألعاب", "MEMBER", "تنقل"),
        RmaCommandSpec("/lobby", "الانتقال إلى الردهة الرئيسية RMA MAIN LOBBY", "جميع الألعاب", "MEMBER", "تنقل"),
        RmaCommandSpec("/server", "الانتقال المباشر لسيرفر محدد", "Velocity Proxy", "MEMBER", "تنقل"),
        RmaCommandSpec("/servers", "عرض حالة جميع الألعاب الخمس", "جميع الألعاب", "MEMBER", "تنقل"),
        RmaCommandSpec("/menu", "فتح القائمة التفاعلية لـ RMA", "جميع الألعاب", "MEMBER", "واجهة"),
        RmaCommandSpec("/help", "عرض المساعدة والأوامر حسب صلاحيتك", "جميع الألعاب", "MEMBER", "دعم"),
        RmaCommandSpec("/rules", "عرض قوانين الشبكة والحماية", "جميع الألعاب", "MEMBER", "دعم"),
        RmaCommandSpec("/msg", "إرسال رسالة خاصة للاعب", "جميع الألعاب", "MEMBER", "تواصل"),
        RmaCommandSpec("/friend", "إدارة قائمة الأصدقاء", "جميع الألعاب", "MEMBER", "تواصل"),
        RmaCommandSpec("/tpa", "طلب انتقال إلى لاعب آخر", "Survival, SMP, Mining", "MEMBER", "انتقال"),
        RmaCommandSpec("/tpaccept", "قبول طلب الانتقال الوارد", "Survival, SMP, Mining", "MEMBER", "انتقال"),
        RmaCommandSpec("/home", "الانتقال إلى منزلك المحفوظ", "Survival, SMP", "MEMBER", "منازل"),
        RmaCommandSpec("/sethome", "حفظ موقع منزل جديد حسب رتبتك", "Survival, SMP", "MEMBER", "منازل"),
        RmaCommandSpec("/warp", "الانتقال لنقاط الـ Warp الرسمية", "جميع الألعاب", "MEMBER", "انتقال"),
        RmaCommandSpec("/shop", "فتح متجر الاقتصاد أو بيع الموارد", "Survival, SMP, Mining", "MEMBER", "اقتصاد"),
        RmaCommandSpec("/balance", "عرض رصيدك الحالي", "Survival, SMP, Mining", "MEMBER", "اقتصاد"),
        RmaCommandSpec("/pay", "تحويل عملات للاعب آخر", "Survival, SMP, Mining", "MEMBER", "اقتصاد"),
        RmaCommandSpec("/stats", "عرض الإحصائيات والترتيب", "PvP, Crystal, Mining", "MEMBER", "معلومات"),
        RmaCommandSpec("/rank", "عرض رتبتك وصلاحياتك ومزامنة Discord", "جميع الألعاب", "MEMBER", "رتب"),
        RmaCommandSpec("/report", "الإبلاغ عن لاعب أو مخالفة", "جميع الألعاب", "MEMBER", "دعم"),
        RmaCommandSpec("/support", "فتح تذكرة دعم مرتبطة بـ Discord", "جميع الألعاب", "MEMBER", "دعم")
    )

    val discordCategories: List<RmaDiscordCategory> = listOf(
        RmaDiscordCategory(
            "INFORMATION",
            listOf("welcome", "announcements", "rules", "server-status", "updates"),
            "قراءة فقط للأعضاء • كتابة للبوتات والإدارة"
        ),
        RmaDiscordCategory(
            "COMMUNITY",
            listOf("general-chat", "minecraft-chat", "media", "suggestions"),
            "مفتوح لجميع اللاعبين مع حماية ضد السبام"
        ),
        RmaDiscordCategory(
            "GAMES",
            listOf("survival", "smp", "pvp", "crystal-box", "mining"),
            "قناة مخصصة لكل لعبة مع إشعارات الأحداث"
        ),
        RmaDiscordCategory(
            "SUPPORT",
            listOf("tickets", "player-reports", "technical-support"),
            "تذاكر خاصة مرئية فقط لصاحب التذكرة وفريق الدعم"
        ),
        RmaDiscordCategory(
            "STAFF",
            listOf("staff-chat", "admin-logs", "staff-reports"),
            "محصور على رتب HELPER فأعلى مع سجل تدقيق كامل"
        ),
        RmaDiscordCategory(
            "BOTS",
            listOf("bot-commands", "bot-logs", "hosting-status"),
            "مخصص لبوتات RMA Network و RMA Hosting و RMA Manager"
        )
    )
}
