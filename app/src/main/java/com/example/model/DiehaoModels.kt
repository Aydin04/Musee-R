package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ToneColors

enum class MainTab(val label: String) {
    HOME("Beranda"),
    SPACES("Space"),
    APPROVALS("Approval"),
    ARTIFACTS("Artifacts"),
    ME("Hub"),
}

enum class HomeMode(val label: String) {
    CHATS("Chat Biasa"),
    GROUPS("Grup"),
}

enum class AppThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Terang"),
    DARK("Gelap"),
}

enum class AiPlatform(
    val displayName: String,
    val badge: String,
    val defaultUrl: String,
    val shortDomain: String,
    val accent: Color,
    val cookieOrigins: List<String>,
) {
    MUSE(
        displayName = "Muse",
        badge = "MU",
        defaultUrl = "https://muse.ai/",
        shortDomain = "muse.ai",
        accent = ToneColors.Purple,
        cookieOrigins = listOf("https://muse.ai", "https://www.muse.ai", "https://hatch.metaaivm.com"),
    ),
    HARK(
        displayName = "Hark",
        badge = "HK",
        defaultUrl = "https://app.hark.com/",
        shortDomain = "app.hark.com",
        accent = ToneColors.Blue,
        cookieOrigins = listOf("https://app.hark.com", "https://hark.com"),
    ),
    CUE(
        displayName = "Cue",
        badge = "CU",
        defaultUrl = "https://cue.im/",
        shortDomain = "cue.im",
        accent = ToneColors.Cyan,
        cookieOrigins = listOf("https://cue.im", "https://www.cue.im", "https://manus.im", "https://api.manus.im"),
    ),
    GEMINI(
        displayName = "Gemini",
        badge = "GM",
        defaultUrl = "https://gemini.google.com/",
        shortDomain = "gemini.google",
        accent = ToneColors.Emerald,
        cookieOrigins = listOf("https://gemini.google.com", "https://google.com"),
    ),
    XIAODOU(
        displayName = "Xiaodou",
        badge = "XD",
        defaultUrl = "https://www.doubao.com/",
        shortDomain = "doubao.com",
        accent = ToneColors.Amber,
        cookieOrigins = listOf("https://www.doubao.com", "https://doubao.com"),
    ),
    DOT(
        displayName = "Dot",
        badge = "DT",
        defaultUrl = "https://chatgpt.com/dots",
        shortDomain = "chatgpt.com",
        accent = ToneColors.Rose,
        cookieOrigins = listOf("https://chatgpt.com", "https://chat.openai.com"),
    ),
    CHATGPT(
        displayName = "ChatGPT",
        badge = "GP",
        defaultUrl = "https://chatgpt.com/",
        shortDomain = "chatgpt.com",
        accent = ToneColors.Slate,
        cookieOrigins = listOf("https://chatgpt.com", "https://chat.openai.com"),
    ),
}

enum class WorkflowMode(val shortLabel: String, val fullLabel: String, val description: String) {
    PARALLEL("Paralel", "Broadcast Paralel", "Semua anggota terpilih menjawab serentak secara paralel."),
    SEQUENTIAL("Gantian", "Gantian Berurutan", "Bot bergantian meninjau dan melengkapi jawaban sebelumnya."),
    RELAY("Estafet A2A", "Estafet A2A", "Anggota saling oper tugas otomatis hingga batas hop tercapai."),
    COMMANDER("Pemimpin", "Mode Pemimpin", "Satu bot pemimpin membagi tugas & merangkum hasil akhir."),
}

enum class SettingsCategory(
    val title: String,
    val shortTitle: String,
    val groupTitle: String,
) {
    GENERAL("Umum & Bahasa", "Umum", "Umum & Tampilan"),
    APPEARANCE("Tampilan & Skala", "Tampilan", "Umum & Tampilan"),
    NOTIFICATIONS("Notifikasi & Suara", "Notifikasi", "Umum & Tampilan"),
    AUTOMATION("Otomasi & Protokol", "Otomasi", "Otomasi, Broadcast & Jaringan"),
    BROADCAST("Broadcast Cepat", "Broadcast", "Otomasi, Broadcast & Jaringan"),
    NETWORK("Jaringan & Diagnostik", "Jaringan", "Otomasi, Broadcast & Jaringan"),
}

enum class ArtifactType(val label: String) {
    CODE("Kode"),
    DOCUMENT("Dokumen"),
    IMAGE("Gambar"),
    WORKFLOW("Workflow"),
}

enum class ArtifactSource(val label: String) {
    BOT("Bot"),
    USER("Saya"),
}

enum class ApprovalKind(val label: String) {
    APPROVAL("Approval"),
    TAKEOVER("Take Over"),
    CAPTCHA("Verifikasi"),
}

enum class ApprovalStatus(val label: String) {
    APPROVED("Disetujui"),
    REJECTED("Ditolak"),
    TAKEN_OVER("Diambil Alih"),
}

data class AiAccount(
    val id: String,
    val name: String,
    val platform: AiPlatform,
    val entryUrl: String,
    val quotaPercent: Int,
    val resetHint: String,
    val proxyLabel: String?,
    val lightweightMode: Boolean,
    val pinned: Boolean = false,
    val unreadCount: Int = 0,
    val lastMessage: String,
    val lastTime: String,
    val groupTag: String = "Utama",
    val timezone: String = "Auto",
    val cookieSummary: String = "Belum login · Ketuk untuk masuk",
    val avatarUri: String? = null,
    val emailHint: String? = null,
    val sessionVerified: Boolean = false,
)

data class MuseSpaceItem(
    val id: String,
    val accountId: String,
    val title: String,
    val slug: String,
    val url: String,
    val kind: String = "Static",
    val updatedLabel: String = "Tersinkron",
)

data class ArtifactItem(
    val id: String,
    val title: String,
    val fileName: String,
    val type: ArtifactType,
    val source: ArtifactSource,
    val senderName: String,
    val groupName: String,
    val content: String,
    val imageUri: String? = null,
    val timeLabel: String = "Baru saja",
)

data class PendingApproval(
    val id: String,
    val accountId: String,
    val accountName: String,
    val platform: AiPlatform,
    val kind: ApprovalKind,
    val title: String,
    val detail: String,
    val timeLabel: String,
)

data class ApprovalHistoryItem(
    val id: String,
    val accountName: String,
    val platform: AiPlatform,
    val kind: ApprovalKind,
    val title: String,
    val status: ApprovalStatus,
    val timeLabel: String,
)

data class SharedSkill(
    val id: String,
    val name: String,
    val prompt: String,
    val enabled: Boolean = true,
)

data class GroupMessage(
    val id: String,
    val senderName: String,
    val senderPlatform: AiPlatform?,
    val roleBadge: String?,
    val content: String,
    val timeLabel: String,
    val pinnedToContext: Boolean = false,
    val replyToPreview: String? = null,
    val attachmentName: String? = null,
)

data class GroupSubAgent(
    val id: String,
    val name: String,
    val platform: AiPlatform,
    val roleLabel: String = "Worker",
)

data class GroupChat(
    val id: String,
    val name: String,
    val memberIds: List<String>,
    val subAgents: List<GroupSubAgent> = emptyList(),
    val selectedTargetIds: List<String>,
    val workflowMode: WorkflowMode,
    val commanderMemberId: String? = null,
    val relayHops: Int = 3,
    val commanderRounds: Int = 2,
    val membersSeePeerReplies: Boolean = true,
    val allowRevisionLoop: Boolean = false,
    val sharedContext: String,
    val sharedSkills: List<SharedSkill> = emptyList(),
    val sharedFilesCount: Int = 3,
    val messages: List<GroupMessage>,
    val pinned: Boolean = true,
    val avatarUri: String? = null,
    val accentIndex: Int = 0,
) {
    val activeSkillsCount: Int
        get() = sharedSkills.count { it.enabled }

    val totalAgentCount: Int
        get() = memberIds.size + subAgents.size
}

data class ProxyPool(
    val id: String,
    val name: String,
    val nodeCount: Int,
    val healthyCount: Int,
    val regionSummary: String,
    val latencyMs: Int,
    val rotating: Boolean,
    val endpoints: List<String> = emptyList(),
)

data class PromptTemplate(
    val id: String,
    val shortcut: String,
    val title: String,
    val body: String,
)

data class QuickNote(
    val id: String,
    val title: String,
    val preview: String,
    val updatedAt: String,
)

data class CustomSite(
    val id: String,
    val name: String,
    val url: String,
    val description: String,
)

data class ExternalAgent(
    val id: String,
    val name: String,
    val baseUrl: String,
    val modelId: String,
    val protocol: String,
    val apiKey: String = "",
)

data class LocalBrainConfig(
    val enabled: Boolean = false,
    val providerLabel: String = "OpenAI-Compatible Local",
    val endpointUrl: String = "http://127.0.0.1:11434/v1",
    val autoSummarizeContext: Boolean = true,
)

data class CloudSyncConfig(
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPassword: String = "",
    val autoSyncOnLaunch: Boolean = false,
    val lastSyncedLabel: String = "Belum disinkronkan",
)

data class SettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColors: Boolean = false,
    val fontScale: Float = 1.0f,
    val languageLabel: String = "Bahasa Indonesia",
    val notificationsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundPreset: String = "Crystal",
    val onlyNotifyBackground: Boolean = true,
    val protocolDirectMode: Boolean = true,
    val autoApproveTools: Boolean = false,
    val singleSessionPerProxy: Boolean = true,
    val keepAliveIntervalMin: Int = 15,
    val sameIpWarning: Boolean = true,
    val captureProtocolLogs: Boolean = false,
    val encryptLegacyCookies: Boolean = true,
    val upstreamProxyUrl: String = "",
)

sealed interface ActiveScreen {
    data object Tabs : ActiveScreen
    data class GroupDetail(val groupId: String) : ActiveScreen
    data class GroupProfile(val groupId: String) : ActiveScreen
    data class AccountWeb(
        val accountId: String,
        val targetUrl: String? = null,
        val spaceTitle: String? = null,
    ) : ActiveScreen
    data object Workspace : ActiveScreen
    data class Settings(val initialCategory: SettingsCategory? = null) : ActiveScreen
}

data class DiehaoUiState(
    val selectedTab: MainTab = MainTab.HOME,
    val homeMode: HomeMode = HomeMode.CHATS,
    val compactHomeGrid: Boolean = false,
    val selectedSpaceAccountId: String? = null,
    val activeScreen: ActiveScreen = ActiveScreen.Tabs,
    val accounts: List<AiAccount> = emptyList(),
    val accountGroups: List<String> = listOf("Utama", "Kerja", "Riset"),
    val selectedAccountGroup: String = "Semua",
    val groups: List<GroupChat> = emptyList(),
    val museSpaces: List<MuseSpaceItem> = emptyList(),
    val artifacts: List<ArtifactItem> = emptyList(),
    val pendingApprovals: List<PendingApproval> = emptyList(),
    val approvalHistory: List<ApprovalHistoryItem> = emptyList(),
    val proxyPools: List<ProxyPool> = emptyList(),
    val templates: List<PromptTemplate> = emptyList(),
    val notes: List<QuickNote> = emptyList(),
    val customSites: List<CustomSite> = emptyList(),
    val externalAgents: List<ExternalAgent> = emptyList(),
    val localBrain: LocalBrainConfig = LocalBrainConfig(),
    val cloudSync: CloudSyncConfig = CloudSyncConfig(),
    val settings: SettingsState = SettingsState(),
    val lastBackupImportSummary: String? = null,
    val searchQuery: String = "",
    val selectedPlatformFilter: String = "Semua",
    val multiSelectMode: Boolean = false,
    val selectedAccountIds: Set<String> = emptySet(),
    val sortRecentFirst: Boolean = true,
    val snackbarMessage: String? = null,
) {
    val pendingApprovalCount: Int
        get() = pendingApprovals.size

    val linkedPlatforms: List<AiPlatform>
        get() = AiPlatform.entries.filter { p -> accounts.any { it.platform == p } }
}
