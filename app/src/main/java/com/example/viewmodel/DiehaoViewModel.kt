package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LiveAuthResult
import com.example.data.LiveChatReply
import com.example.data.LocalEncryptedStore
import com.example.data.MaamBackupCodec
import com.example.data.RealProtocolClient
import com.example.data.WebViewCookieVault
import com.example.model.ActiveScreen
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.AppThemeMode
import com.example.model.ApprovalHistoryItem
import com.example.model.ApprovalKind
import com.example.model.ApprovalStatus
import com.example.model.ArtifactItem
import com.example.model.ArtifactSource
import com.example.model.ArtifactType
import com.example.model.CloudSyncConfig
import com.example.model.CustomSite
import com.example.model.DiehaoUiState
import com.example.model.ExternalAgent
import com.example.model.GroupChat
import com.example.model.GroupMessage
import com.example.model.GroupSubAgent
import com.example.model.HomeMode
import com.example.model.LocalBrainConfig
import com.example.model.MainTab
import com.example.model.MuseSpaceItem
import com.example.model.PendingApproval
import com.example.model.PromptTemplate
import com.example.model.ProxyPool
import com.example.model.QuickNote
import com.example.model.SettingsCategory
import com.example.model.SettingsState
import com.example.model.SharedSkill
import com.example.model.WorkflowMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DiehaoViewModel(application: Application) : AndroidViewModel(application) {

    private val localStore = LocalEncryptedStore(application)
    val cookieVault = WebViewCookieVault(localStore)
    private val lastVerifyMs = ConcurrentHashMap<String, Long>()
    private var persistJob: Job? = null

    private val _uiState = MutableStateFlow(loadOrMigrateInitialState())
    val uiState: StateFlow<DiehaoUiState> = _uiState.asStateFlow()

    private fun loadOrMigrateInitialState(): DiehaoUiState {
        val loaded = localStore.loadState() ?: return emptyProductionState()
        val legacySeedAccountIds = setOf("acc-1", "acc-2", "acc-3", "acc-4", "acc-5", "acc-6")
        val legacySeedEmails = setOf(
            "pro@muse.ai",
            "studio@muse.ai",
            "riset@muse.ai",
            "backup@muse.ai",
            "dev@hark.com",
            "analyst@cue.im",
        )
        val isUntouchedLegacyPreview = loaded.accounts.isNotEmpty() &&
            loaded.accounts.all { acc ->
                acc.id in legacySeedAccountIds &&
                    acc.emailHint in legacySeedEmails &&
                    !acc.sessionVerified &&
                    cookieVault.getCookieCount(acc.id) == 0
            }
        return if (isUntouchedLegacyPreview) {
            val clean = emptyProductionState().copy(settings = loaded.settings)
            localStore.saveState(clean)
            clean
        } else {
            loaded
        }
    }

    init {
        viewModelScope.launch {
            _uiState.drop(1).collect { snapshot ->
                persistJob?.cancel()
                persistJob = launch(Dispatchers.IO) {
                    delay(250)
                    localStore.saveState(snapshot)
                }
            }
        }
    }

    // ---- Navigation ----

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab, activeScreen = ActiveScreen.Tabs) }
    }

    fun selectHomeMode(mode: HomeMode) {
        _uiState.update {
            it.copy(
                homeMode = mode,
                multiSelectMode = false,
                selectedAccountIds = emptySet(),
            )
        }
    }

    fun toggleCompactHomeGrid() {
        _uiState.update {
            val next = !it.compactHomeGrid
            it.copy(
                compactHomeGrid = next,
                snackbarMessage = if (next) "Tampilan grid 5 kolom padat" else "Tampilan grid 3 kolom kartu",
            )
        }
    }

    fun openMuseSpaces(accountId: String? = null) {
        _uiState.update {
            it.copy(
                selectedTab = MainTab.SPACES,
                selectedSpaceAccountId = accountId ?: it.selectedSpaceAccountId,
                activeScreen = ActiveScreen.Tabs,
            )
        }
    }

    fun openApprovalsTab() {
        _uiState.update {
            it.copy(
                selectedTab = MainTab.APPROVALS,
                activeScreen = ActiveScreen.Tabs,
            )
        }
    }

    fun openGroup(groupId: String) {
        _uiState.update { it.copy(activeScreen = ActiveScreen.GroupDetail(groupId)) }
    }

    fun openGroupProfile(groupId: String) {
        _uiState.update { it.copy(activeScreen = ActiveScreen.GroupProfile(groupId)) }
    }

    fun openAccount(accountId: String, targetUrl: String? = null, spaceTitle: String? = null) {
        _uiState.update { state ->
            state.copy(
                activeScreen = ActiveScreen.AccountWeb(
                    accountId = accountId,
                    targetUrl = targetUrl,
                    spaceTitle = spaceTitle,
                ),
                accounts = state.accounts.map { acc ->
                    if (acc.id == accountId) acc.copy(unreadCount = 0) else acc
                },
            )
        }
    }

    fun openWorkspace() {
        _uiState.update { it.copy(activeScreen = ActiveScreen.Workspace) }
    }

    fun openSettings(category: SettingsCategory? = null) {
        _uiState.update { it.copy(activeScreen = ActiveScreen.Settings(category)) }
    }

    fun navigateBackToTabs() {
        _uiState.update { it.copy(activeScreen = ActiveScreen.Tabs) }
    }

    // ---- .maam Backup Import / Export ----

    fun importMaamBackup(
        rawContent: String,
        passphrase: String,
        onComplete: (Result<String>) -> Unit = {},
    ) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                MaamBackupCodec.decryptAndParse(rawContent, passphrase)
            }
            parsed.onSuccess { data ->
                // Persist restored real cookies into the hardware-encrypted WebViewCookieVault
                withContext(Dispatchers.IO) {
                    data.accounts.forEach { acc ->
                        val entries = data.accountCookies[acc.id]
                        if (!entries.isNullOrEmpty()) {
                            cookieVault.saveImportedEntries(acc.id, acc.platform, entries)
                        }
                    }
                }
                _uiState.update { state ->
                    val mergedAccounts = (data.accounts + state.accounts).distinctBy { it.id }
                    val mergedAccountGroups = (state.accountGroups + data.accounts.map { it.groupTag }).distinct()
                    val mergedGroups = (data.groups + state.groups).distinctBy { it.id }
                    val mergedNotes = (data.notes + state.notes).distinctBy { it.id }
                    val mergedTemplates = (data.templates + state.templates).distinctBy { it.id }
                    val mergedSites = (data.customSites + state.customSites).distinctBy { it.id }
                    val mergedAgents = (data.externalAgents + state.externalAgents).distinctBy { it.id }
                    val mergedPools = (data.proxyPools + state.proxyPools).distinctBy { it.id }

                    val summary = buildString {
                        append("Berhasil impor dari backup ")
                        append(data.sourcePlatform)
                        append(": ${data.accounts.size} akun")
                        if (data.cookieAccountCount > 0) append(" (${data.cookieAccountCount} sesi cookie aktif)")
                        append(", ${data.groups.size} grup, ${data.notes.size} catatan, ${data.templates.size} template")
                        if (data.proxyPools.isNotEmpty()) append(", ${data.proxyPools.size} proxy pool")
                    }
                    state.copy(
                        accounts = mergedAccounts,
                        accountGroups = mergedAccountGroups,
                        groups = mergedGroups,
                        notes = mergedNotes,
                        templates = mergedTemplates,
                        customSites = mergedSites,
                        externalAgents = mergedAgents,
                        proxyPools = mergedPools,
                        lastBackupImportSummary = summary,
                        snackbarMessage = summary,
                    )
                }
                withContext(Dispatchers.IO) {
                    localStore.saveState(_uiState.value)
                }
                // Live-verify imported accounts that carry real cookies
                data.accounts.forEach { acc ->
                    if (!data.accountCookies[acc.id].isNullOrEmpty()) {
                        verifyAccountSession(acc.id, silent = true)
                    }
                }
                onComplete(Result.success(_uiState.value.lastBackupImportSummary.orEmpty()))
            }.onFailure { err ->
                val message = err.message ?: "Gagal membuka berkas backup .maam"
                _uiState.update { it.copy(snackbarMessage = message) }
                onComplete(Result.failure(err))
            }
        }
    }

    fun exportMaamBackup(
        passphrase: String,
        onComplete: (Result<String>) -> Unit,
    ) {
        val snapshot = _uiState.value
        viewModelScope.launch {
            val exported = withContext(Dispatchers.Default) {
                MaamBackupCodec.exportEncrypted(
                    state = snapshot,
                    passphrase = passphrase,
                    cookieProvider = { acc -> cookieVault.getEntriesForExport(acc.id, acc.platform) },
                )
            }
            exported.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.message ?: "Gagal mengekspor backup .maam") }
            }
            onComplete(exported)
        }
    }

    // ---- Real Live Session Verification, Cookie Capture & Clean Workspace ----

    fun onWebViewSessionCaptured(accountId: String, cookieCount: Int) {
        if (cookieCount <= 0) return
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id != accountId) acc else acc.copy(
                        cookieSummary = "$cookieCount cookie aktif · Terenkripsi Keystore",
                    )
                },
            )
        }
        val now = System.currentTimeMillis()
        val prev = lastVerifyMs[accountId] ?: 0L
        if (now - prev >= 12_000L) {
            lastVerifyMs[accountId] = now
            verifyAccountSession(accountId, silent = true)
        }
    }

    fun verifyAccountSession(accountId: String, silent: Boolean = false) {
        val snapshot = _uiState.value
        val account = snapshot.accounts.find { it.id == accountId } ?: return
        val proxySpec = resolveProxySpec(account, snapshot.settings.upstreamProxyUrl)
        viewModelScope.launch {
            val cookieHeader = withContext(Dispatchers.IO) {
                cookieVault.getCookieHeader(account.id, account.platform)
            }
            val result = RealProtocolClient.verifyAccountLive(account, cookieHeader, proxySpec)
            applyLiveAuthResult(account, result, silent)
        }
    }

    fun syncAllLiveSessions() {
        val snapshot = _uiState.value
        if (snapshot.accounts.isEmpty()) {
            showMessage("Belum ada akun untuk disinkronkan. Tambahkan akun terlebih dahulu.")
            return
        }
        showMessage("Memeriksa sesi & kuota asli untuk ${snapshot.accounts.size} akun...")
        viewModelScope.launch {
            var verifiedCount = 0
            var needsLoginCount = 0
            var takeoverCount = 0
            snapshot.accounts.forEach { acc ->
                val cookieHeader = withContext(Dispatchers.IO) {
                    cookieVault.getCookieHeader(acc.id, acc.platform)
                }
                val proxySpec = resolveProxySpec(acc, snapshot.settings.upstreamProxyUrl)
                val res = RealProtocolClient.verifyAccountLive(acc, cookieHeader, proxySpec)
                when (res) {
                    is LiveAuthResult.Authenticated -> verifiedCount++
                    is LiveAuthResult.NeedsLogin -> needsLoginCount++
                    is LiveAuthResult.NeedsTakeOver -> takeoverCount++
                    is LiveAuthResult.NetworkError -> Unit
                }
                applyLiveAuthResult(acc, res, silent = true)
            }
            val msg = buildString {
                append("Sinkronisasi selesai: $verifiedCount aktif")
                if (takeoverCount > 0) append(", $takeoverCount butuh Take Over")
                if (needsLoginCount > 0) append(", $needsLoginCount belum login")
            }
            showMessage(msg)
        }
    }

    fun clearDemoDataForFreshStart() {
        val existingIds = _uiState.value.accounts.map { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            existingIds.forEach { cookieVault.clearAccountCookies(it) }
        }
        _uiState.update { state ->
            emptyProductionState().copy(
                settings = state.settings,
                snackbarMessage = "Semua data lokal & sesi dibersihkan.",
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            localStore.saveState(_uiState.value)
        }
    }

    private fun applyLiveAuthResult(account: AiAccount, result: LiveAuthResult, silent: Boolean) {
        when (result) {
            is LiveAuthResult.Authenticated -> {
                _uiState.update { state ->
                    state.copy(
                        accounts = state.accounts.map { acc ->
                            if (acc.id != account.id) acc else acc.copy(
                                quotaPercent = result.quotaRemainingPercent ?: acc.quotaPercent,
                                resetHint = result.resetHint ?: acc.resetHint,
                                emailHint = result.emailHint ?: acc.emailHint,
                                sessionVerified = true,
                                cookieSummary = "Terverifikasi · ${cookieVault.getCookieCount(acc.id)} cookie",
                                lastMessage = result.detailMessage,
                                lastTime = "Live",
                            )
                        },
                        pendingApprovals = state.pendingApprovals.filterNot {
                            it.accountId == account.id && it.kind == ApprovalKind.TAKEOVER
                        },
                        snackbarMessage = if (silent) state.snackbarMessage else result.detailMessage,
                    )
                }
            }

            is LiveAuthResult.NeedsTakeOver -> {
                val approval = PendingApproval(
                    id = "to-${account.id}",
                    accountId = account.id,
                    accountName = account.name,
                    platform = account.platform,
                    kind = ApprovalKind.TAKEOVER,
                    title = "Perlu Take Over Sesi ${account.platform.displayName}",
                    detail = result.reason,
                    timeLabel = "Baru saja",
                )
                _uiState.update { state ->
                    state.copy(
                        accounts = state.accounts.map { acc ->
                            if (acc.id != account.id) acc else acc.copy(
                                sessionVerified = false,
                                cookieSummary = "Perlu Take Over di WebView",
                            )
                        },
                        pendingApprovals = listOf(approval) + state.pendingApprovals.filterNot { it.id == approval.id },
                        snackbarMessage = if (silent) state.snackbarMessage else result.reason,
                    )
                }
            }

            is LiveAuthResult.NeedsLogin -> {
                _uiState.update { state ->
                    state.copy(
                        accounts = state.accounts.map { acc ->
                            if (acc.id != account.id) acc else acc.copy(
                                sessionVerified = false,
                                cookieSummary = "Belum masuk · Ketuk untuk login",
                            )
                        },
                        snackbarMessage = if (silent) state.snackbarMessage else result.reason,
                    )
                }
            }

            is LiveAuthResult.NetworkError -> {
                if (!silent) showMessage(result.reason)
            }
        }
    }

    fun resolveProxyUrlForAccount(account: AiAccount): String? {
        val state = _uiState.value
        return resolveProxySpec(account, state.settings.upstreamProxyUrl, state.proxyPools)
    }

    private fun resolveProxySpec(
        account: AiAccount,
        upstreamProxy: String,
        pools: List<ProxyPool> = _uiState.value.proxyPools,
    ): String? {
        val direct = account.proxyLabel?.trim()
        if (!direct.isNullOrEmpty()) {
            if (RealProtocolClient.isValidProxyUrl(direct)) {
                return direct
            }
            val matchedPool = pools.find { it.name.equals(direct, ignoreCase = true) || it.id == direct }
            val validPoolEndpoints = matchedPool?.endpoints?.filter { RealProtocolClient.isValidProxyUrl(it) }.orEmpty()
            if (validPoolEndpoints.isNotEmpty()) {
                return if (matchedPool?.rotating == true) {
                    val idx = ((System.currentTimeMillis() / 1_000L) % validPoolEndpoints.size).toInt()
                    validPoolEndpoints[idx]
                } else {
                    validPoolEndpoints.first()
                }
            }
        }
        return upstreamProxy.trim().takeIf { RealProtocolClient.isValidProxyUrl(it) }
    }

    // ---- Search, Filters & Multi-Select ----

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectPlatformFilter(filter: String) {
        _uiState.update { it.copy(selectedPlatformFilter = filter) }
    }

    fun selectAccountGroupFilter(groupName: String) {
        _uiState.update { it.copy(selectedAccountGroup = groupName) }
    }

    fun toggleMultiSelect() {
        _uiState.update {
            it.copy(
                multiSelectMode = !it.multiSelectMode,
                selectedAccountIds = emptySet(),
            )
        }
    }

    fun toggleAccountSelection(accountId: String) {
        _uiState.update { state ->
            val next = if (accountId in state.selectedAccountIds) {
                state.selectedAccountIds - accountId
            } else {
                state.selectedAccountIds + accountId
            }
            state.copy(selectedAccountIds = next)
        }
    }

    fun batchDeleteSelected() {
        val toClear = _uiState.value.selectedAccountIds
        if (toClear.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                toClear.forEach { cookieVault.clearAccountCookies(it) }
            }
        }
        _uiState.update { state ->
            val targets = state.selectedAccountIds
            if (targets.isEmpty()) return@update state
            state.copy(
                accounts = state.accounts.filterNot { it.id in targets },
                museSpaces = state.museSpaces.filterNot { it.accountId in targets },
                groups = state.groups.map { g ->
                    g.copy(
                        memberIds = g.memberIds.filterNot { it in targets },
                        selectedTargetIds = g.selectedTargetIds.filterNot { it in targets },
                    )
                },
                selectedAccountIds = emptySet(),
                multiSelectMode = false,
                selectedPlatformFilter = "Semua",
                snackbarMessage = "${targets.size} akun dihapus",
            )
        }
    }

    fun batchSetGroupSelected(groupTag: String) {
        _uiState.update { state ->
            val targets = state.selectedAccountIds
            if (targets.isEmpty()) return@update state
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id in targets) acc.copy(groupTag = groupTag) else acc
                },
                selectedAccountIds = emptySet(),
                multiSelectMode = false,
                snackbarMessage = "${targets.size} akun dipindahkan ke grup \"$groupTag\"",
            )
        }
    }

    fun batchToggleLightweightSelected() {
        _uiState.update { state ->
            val targets = state.selectedAccountIds
            if (targets.isEmpty()) return@update state
            val anyWeb = state.accounts.any { it.id in targets && !it.lightweightMode }
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id in targets) acc.copy(lightweightMode = anyWeb) else acc
                },
                selectedAccountIds = emptySet(),
                multiSelectMode = false,
                snackbarMessage = if (anyWeb) {
                    "${targets.size} akun diubah ke Mode Direct Ringan"
                } else {
                    "${targets.size} akun diubah ke Mode WebView Penuh"
                },
            )
        }
    }

    fun toggleSortOrder() {
        _uiState.update {
            val next = !it.sortRecentFirst
            it.copy(
                sortRecentFirst = next,
                snackbarMessage = if (next) "Urutan: Terbaru di atas" else "Urutan: Sesuai pin & kuota",
            )
        }
    }

    // ---- Approvals & Take Over Notifications ----

    fun approveRequest(approvalId: String) {
        _uiState.update { state ->
            val target = state.pendingApprovals.find { it.id == approvalId } ?: return@update state
            val record = ApprovalHistoryItem(
                id = "hist-${UUID.randomUUID().toString().take(6)}",
                accountName = target.accountName,
                platform = target.platform,
                kind = target.kind,
                title = target.title,
                status = ApprovalStatus.APPROVED,
                timeLabel = "Baru saja",
            )
            state.copy(
                pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                approvalHistory = listOf(record) + state.approvalHistory,
                snackbarMessage = "Disetujui: ${target.title} (${target.accountName})",
            )
        }
    }

    fun rejectRequest(approvalId: String) {
        _uiState.update { state ->
            val target = state.pendingApprovals.find { it.id == approvalId } ?: return@update state
            val record = ApprovalHistoryItem(
                id = "hist-${UUID.randomUUID().toString().take(6)}",
                accountName = target.accountName,
                platform = target.platform,
                kind = target.kind,
                title = target.title,
                status = ApprovalStatus.REJECTED,
                timeLabel = "Baru saja",
            )
            state.copy(
                pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                approvalHistory = listOf(record) + state.approvalHistory,
                snackbarMessage = "Ditolak: ${target.title}",
            )
        }
    }

    fun takeOverRequest(approvalId: String) {
        val target = _uiState.value.pendingApprovals.find { it.id == approvalId } ?: return
        val record = ApprovalHistoryItem(
            id = "hist-${UUID.randomUUID().toString().take(6)}",
            accountName = target.accountName,
            platform = target.platform,
            kind = target.kind,
            title = target.title,
            status = ApprovalStatus.TAKEN_OVER,
            timeLabel = "Baru saja",
        )
        _uiState.update { state ->
            state.copy(
                pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                approvalHistory = listOf(record) + state.approvalHistory,
                activeScreen = ActiveScreen.AccountWeb(accountId = target.accountId),
                snackbarMessage = "Take Over sesi ${target.accountName}",
            )
        }
    }

    fun clearApprovalHistory() {
        _uiState.update {
            it.copy(
                approvalHistory = emptyList(),
                snackbarMessage = "Riwayat approval dibersihkan",
            )
        }
    }

    // ---- Muse Spaces ----

    fun addMuseSpace(accountId: String, title: String, rawSlugOrUrl: String, kind: String = "TS") {
        val cleanInput = rawSlugOrUrl.trim()
        if (cleanInput.isEmpty()) return
        val slug = cleanInput
            .removePrefix("https://muse.ai/spaces/")
            .removePrefix("http://muse.ai/spaces/")
            .trim('/')
            .ifBlank { title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-") }
        val url = if (cleanInput.startsWith("http://") || cleanInput.startsWith("https://")) {
            cleanInput
        } else {
            "https://muse.ai/spaces/$slug"
        }
        val cleanTitle = title.trim().ifEmpty { slug.replace("-", " ").replaceFirstChar { it.uppercase() } }
        val item = MuseSpaceItem(
            id = "sp-${UUID.randomUUID().toString().take(6)}",
            accountId = accountId,
            title = cleanTitle,
            slug = slug,
            url = url,
            kind = kind.ifBlank { "Static" },
            updatedLabel = "Baru ditambahkan",
        )
        _uiState.update { state ->
            state.copy(
                museSpaces = listOf(item) + state.museSpaces.filterNot { it.accountId == accountId && it.slug == slug },
                snackbarMessage = "Space \"$cleanTitle\" ditambahkan",
            )
        }
    }

    fun syncMuseSpacesFromWeb(accountId: String, discovered: List<Pair<String, String>>) {
        if (discovered.isEmpty()) {
            showMessage("Belum ada tautan /spaces/ terdeteksi di halaman ini. Pastikan Anda sudah login di Muse.")
            return
        }
        _uiState.update { state ->
            val existingSlugs = state.museSpaces.filter { it.accountId == accountId }.map { it.slug }.toSet()
            val newItems = discovered.mapNotNull { (rawTitle, rawUrl) ->
                val slug = rawUrl.substringAfter("/spaces/", "").substringBefore("?").substringBefore("#").trim('/')
                if (slug.isBlank() || slug in existingSlugs) return@mapNotNull null
                MuseSpaceItem(
                    id = "sp-${UUID.randomUUID().toString().take(6)}",
                    accountId = accountId,
                    title = rawTitle.trim().ifBlank { slug.replace("-", " ").replaceFirstChar { it.uppercase() } },
                    slug = slug,
                    url = if (rawUrl.startsWith("http")) rawUrl else "https://muse.ai/spaces/$slug",
                    kind = "TS",
                    updatedLabel = "Disinkronkan dari Web",
                )
            }
            state.copy(
                museSpaces = newItems + state.museSpaces,
                snackbarMessage = if (newItems.isNotEmpty()) {
                    "${newItems.size} Space baru ditemukan & disinkronkan!"
                } else {
                    "Semua Space dari halaman ini sudah tersinkron."
                },
            )
        }
    }

    fun deleteMuseSpace(spaceId: String) {
        _uiState.update {
            it.copy(
                museSpaces = it.museSpaces.filterNot { sp -> sp.id == spaceId },
                snackbarMessage = "Space dihapus dari daftar lokal",
            )
        }
    }

    // ---- Artifacts Vault ----

    fun addArtifact(
        title: String,
        fileName: String,
        type: ArtifactType,
        source: ArtifactSource,
        senderName: String,
        groupName: String,
        content: String,
        imageUri: String? = null,
    ) {
        val cleanTitle = title.trim().ifEmpty { fileName.ifBlank { "Artifact Baru" } }
        val item = ArtifactItem(
            id = "art-${UUID.randomUUID().toString().take(6)}",
            title = cleanTitle,
            fileName = fileName.trim().ifEmpty { "artifact.txt" },
            type = type,
            source = source,
            senderName = senderName,
            groupName = groupName,
            content = content,
            imageUri = imageUri,
            timeLabel = "Baru saja",
        )
        _uiState.update {
            it.copy(
                artifacts = listOf(item) + it.artifacts,
                snackbarMessage = "Tersimpan ke Artifacts: $cleanTitle",
            )
        }
    }

    fun saveMessageAsArtifact(groupName: String, message: GroupMessage) {
        val isUser = message.senderPlatform == null && message.senderName == "Anda"
        val isCode = "```" in message.content || "{" in message.content && "}" in message.content
        val type = when {
            "diehao-workflow" in message.content || "workflow" in message.content.lowercase() -> ArtifactType.WORKFLOW
            isCode -> ArtifactType.CODE
            else -> ArtifactType.DOCUMENT
        }
        val ext = when (type) {
            ArtifactType.WORKFLOW -> "json"
            ArtifactType.CODE -> "txt"
            else -> "md"
        }
        val title = message.attachmentName ?: "${message.senderName} · ${message.content.take(28).replace("\n", " ")}"
        addArtifact(
            title = title,
            fileName = "${message.senderName.lowercase().replace(" ", "_")}_${message.id}.$ext",
            type = type,
            source = if (isUser) ArtifactSource.USER else ArtifactSource.BOT,
            senderName = message.senderName,
            groupName = groupName,
            content = message.content,
        )
    }

    fun deleteArtifact(artifactId: String) {
        _uiState.update {
            it.copy(
                artifacts = it.artifacts.filterNot { a -> a.id == artifactId },
                snackbarMessage = "Artifact dihapus",
            )
        }
    }

    // ---- Account CRUD & Groups ----

    fun addAccount(
        name: String,
        platform: AiPlatform,
        proxyLabel: String?,
        groupTag: String = "Utama",
        timezone: String = "Auto",
        avatarUri: String? = null,
        openImmediately: Boolean = true,
    ) {
        val cleanName = name.trim().ifEmpty { "${platform.displayName} #${_uiState.value.accounts.size + 1}" }
        val newAcc = AiAccount(
            id = "acc-${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            platform = platform,
            entryUrl = platform.defaultUrl,
            quotaPercent = 100,
            resetHint = "Belum login",
            proxyLabel = proxyLabel?.trim()?.takeIf { it.isNotEmpty() },
            lightweightMode = false,
            lastMessage = "Ketuk untuk masuk ke ${platform.shortDomain}",
            lastTime = "Baru",
            groupTag = groupTag.ifBlank { "Utama" },
            timezone = timezone.ifBlank { "Auto" },
            cookieSummary = "Belum masuk · Login di WebView",
            avatarUri = avatarUri,
            sessionVerified = false,
        )
        _uiState.update {
            it.copy(
                accounts = listOf(newAcc) + it.accounts,
                activeScreen = if (openImmediately) ActiveScreen.AccountWeb(accountId = newAcc.id) else it.activeScreen,
                snackbarMessage = "Akun $cleanName dibuat — silakan login di WebView",
            )
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        groupTag: String,
        proxyLabel: String?,
        timezone: String,
        lightweightMode: Boolean,
        avatarUri: String? = null,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id != accountId) acc else acc.copy(
                        name = cleanName,
                        groupTag = groupTag.ifBlank { "Utama" },
                        proxyLabel = proxyLabel?.trim()?.takeIf { it.isNotEmpty() },
                        timezone = timezone.ifBlank { "Auto" },
                        lightweightMode = lightweightMode,
                        avatarUri = avatarUri ?: acc.avatarUri,
                    )
                },
                snackbarMessage = "Pengaturan akun \"$cleanName\" disimpan",
            )
        }
    }

    fun importAccountCookie(accountId: String, cookieRaw: String) {
        val trimmed = cookieRaw.trim()
        if (trimmed.isEmpty()) return
        val acc = _uiState.value.accounts.find { it.id == accountId } ?: return
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                cookieVault.importRawCookieString(accountId, acc.platform, trimmed)
            }
            if (count <= 0) {
                showMessage("Format cookie tidak valid. Gunakan header Cookie (nama=nilai; ...) atau array JSON.")
                return@launch
            }
            _uiState.update { state ->
                state.copy(
                    accounts = state.accounts.map { item ->
                        if (item.id != accountId) item else item.copy(
                            cookieSummary = "$count cookie diimpor · Memverifikasi...",
                        )
                    },
                    snackbarMessage = "$count cookie dienkripsi di Keystore. Memverifikasi sesi...",
                )
            }
            verifyAccountSession(accountId, silent = false)
        }
    }

    fun clearAccountSession(accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            cookieVault.clearAccountCookies(accountId)
        }
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id != accountId) acc else acc.copy(
                        sessionVerified = false,
                        cookieSummary = "Belum masuk · Sesi dibersihkan",
                    )
                },
                snackbarMessage = "Cookie & sesi lokal akun dibersihkan",
            )
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            cookieVault.clearAccountCookies(accountId)
        }
        _uiState.update { state ->
            val target = state.accounts.find { it.id == accountId } ?: return@update state
            val nextScreen = if (state.activeScreen is ActiveScreen.AccountWeb &&
                state.activeScreen.accountId == accountId
            ) {
                ActiveScreen.Tabs
            } else {
                state.activeScreen
            }
            val remainingAccounts = state.accounts.filterNot { it.id == accountId }
            val validFilter = if (state.selectedPlatformFilter == "Semua" ||
                remainingAccounts.any { it.platform.displayName == state.selectedPlatformFilter }
            ) {
                state.selectedPlatformFilter
            } else {
                "Semua"
            }
            state.copy(
                activeScreen = nextScreen,
                accounts = remainingAccounts,
                museSpaces = state.museSpaces.filterNot { it.accountId == accountId },
                selectedPlatformFilter = validFilter,
                groups = state.groups.map { g ->
                    g.copy(
                        memberIds = g.memberIds.filterNot { it == accountId },
                        selectedTargetIds = g.selectedTargetIds.filterNot { it == accountId },
                    )
                },
                snackbarMessage = "Akun \"${target.name}\" dihapus",
            )
        }
    }

    fun toggleAccountMode(accountId: String) {
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id == accountId) acc.copy(lightweightMode = !acc.lightweightMode) else acc
                },
            )
        }
    }

    fun toggleAccountPin(accountId: String) {
        _uiState.update { state ->
            state.copy(
                accounts = state.accounts.map { acc ->
                    if (acc.id == accountId) acc.copy(pinned = !acc.pinned) else acc
                },
            )
        }
    }

    fun addAccountGroup(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            if (clean in state.accountGroups) return@update state
            state.copy(
                accountGroups = state.accountGroups + clean,
                snackbarMessage = "Grup akun \"$clean\" ditambahkan",
            )
        }
    }

    fun deleteAccountGroup(name: String) {
        if (name == "Utama") return
        _uiState.update { state ->
            state.copy(
                accountGroups = state.accountGroups.filterNot { it == name },
                selectedAccountGroup = if (state.selectedAccountGroup == name) "Semua" else state.selectedAccountGroup,
                accounts = state.accounts.map { acc ->
                    if (acc.groupTag == name) acc.copy(groupTag = "Utama") else acc
                },
                snackbarMessage = "Grup akun \"$name\" dihapus",
            )
        }
    }

    // ---- Group Chat CRUD & Collaboration ----

    fun createGroup(name: String, memberIds: List<String>, avatarUri: String? = null, accentIndex: Int = 0) {
        val cleanName = name.trim().ifEmpty { "Grup Kolaborasi Baru" }
        val chosen = memberIds.ifEmpty { _uiState.value.accounts.take(3).map { it.id } }
        val newGroup = GroupChat(
            id = "grp-${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            memberIds = chosen,
            selectedTargetIds = emptyList(),
            workflowMode = WorkflowMode.PARALLEL,
            commanderMemberId = chosen.firstOrNull(),
            sharedContext = "Konteks bersama untuk $cleanName.",
            sharedSkills = listOf(
                SharedSkill("sk-${UUID.randomUUID().toString().take(4)}", "Jawaban Ringkas", "Fokus pada poin langsung yang bisa dieksekusi.", true),
            ),
            sharedFilesCount = 0,
            avatarUri = avatarUri,
            accentIndex = accentIndex,
            messages = listOf(
                GroupMessage(
                    id = "m-${UUID.randomUUID().toString().take(6)}",
                    senderName = "Sistem",
                    senderPlatform = null,
                    roleBadge = "Info",
                    content = "Grup dibuat dengan ${chosen.size} bot. Ketuk foto grup di atas untuk mengatur mode gantian/pemimpin, atau tekan @ untuk men-tag bot.",
                    timeLabel = "Baru saja",
                ),
            ),
        )
        _uiState.update {
            it.copy(
                groups = listOf(newGroup) + it.groups,
                activeScreen = ActiveScreen.GroupDetail(newGroup.id),
                snackbarMessage = "Grup \"$cleanName\" siap digunakan",
            )
        }
    }

    fun editGroup(groupId: String, newName: String, memberIds: List<String>, avatarUri: String? = null, accentIndex: Int? = null) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty() || memberIds.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        name = cleanName,
                        memberIds = memberIds,
                        selectedTargetIds = g.selectedTargetIds.filter { it in memberIds },
                        commanderMemberId = if (g.commanderMemberId in memberIds) g.commanderMemberId else memberIds.firstOrNull(),
                        avatarUri = avatarUri ?: g.avatarUri,
                        accentIndex = accentIndex ?: g.accentIndex,
                    )
                },
                snackbarMessage = "Profil grup \"$cleanName\" diperbarui",
            )
        }
    }

    fun updateGroupAvatar(groupId: String, avatarUri: String?, accentIndex: Int? = null) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        avatarUri = avatarUri,
                        accentIndex = accentIndex ?: g.accentIndex,
                    )
                },
                snackbarMessage = "Foto profil grup diperbarui",
            )
        }
    }

    fun deleteGroup(groupId: String) {
        _uiState.update { state ->
            val target = state.groups.find { it.id == groupId } ?: return@update state
            state.copy(
                activeScreen = ActiveScreen.Tabs,
                groups = state.groups.filterNot { it.id == groupId },
                snackbarMessage = "Grup \"${target.name}\" dihapus",
            )
        }
    }

    fun updateGroupWorkflow(
        groupId: String,
        mode: WorkflowMode? = null,
        hops: Int? = null,
        rounds: Int? = null,
        seePeer: Boolean? = null,
        allowRevision: Boolean? = null,
        commanderMemberId: String? = null,
    ) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        workflowMode = mode ?: g.workflowMode,
                        relayHops = (hops ?: g.relayHops).coerceIn(1, 15),
                        commanderRounds = (rounds ?: g.commanderRounds).coerceIn(1, 15),
                        membersSeePeerReplies = seePeer ?: g.membersSeePeerReplies,
                        allowRevisionLoop = allowRevision ?: g.allowRevisionLoop,
                        commanderMemberId = commanderMemberId ?: g.commanderMemberId ?: g.memberIds.firstOrNull(),
                    )
                },
            )
        }
    }

    fun adjustGroupSubAgents(groupId: String, delta: Int) {
        if (delta == 0) return
        val catalog = listOf(
            "Muse UI" to AiPlatform.MUSE,
            "Muse Coder" to AiPlatform.MUSE,
            "Muse QA" to AiPlatform.MUSE,
            "Muse Data" to AiPlatform.MUSE,
            "Muse Copy" to AiPlatform.MUSE,
            "Muse Flow" to AiPlatform.MUSE,
            "Hark Ops" to AiPlatform.HARK,
            "Hark Sec" to AiPlatform.HARK,
            "Hark Infra" to AiPlatform.HARK,
            "Hark API" to AiPlatform.HARK,
            "Cue Growth" to AiPlatform.CUE,
            "Cue Docs" to AiPlatform.CUE,
            "Cue UX" to AiPlatform.CUE,
            "Cue Audit" to AiPlatform.CUE,
            "Muse Motion" to AiPlatform.MUSE,
            "Muse Space" to AiPlatform.MUSE,
            "Hark Build" to AiPlatform.HARK,
            "Cue Synth" to AiPlatform.CUE,
            "Muse Pixel" to AiPlatform.MUSE,
            "Hark Net" to AiPlatform.HARK,
            "Cue Metric" to AiPlatform.CUE,
            "Muse Core" to AiPlatform.MUSE,
            "Hark Edge" to AiPlatform.HARK,
            "Cue Pilot" to AiPlatform.CUE,
        )
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else {
                        val nextSubs = if (delta > 0) {
                            val roomLeft = (30 - g.totalAgentCount).coerceAtLeast(0)
                            val toAdd = delta.coerceAtMost(roomLeft)
                            val baseIndex = g.subAgents.size
                            val added = (0 until toAdd).map { offset ->
                                val (baseName, plat) = catalog[(baseIndex + offset) % catalog.size]
                                val numSuffix = if (baseIndex + offset >= catalog.size) " ${(baseIndex + offset) / catalog.size + 1}" else ""
                                GroupSubAgent(
                                    id = "sub-${UUID.randomUUID().toString().take(6)}",
                                    name = "$baseName$numSuffix",
                                    platform = plat,
                                )
                            }
                            g.subAgents + added
                        } else {
                            g.subAgents.dropLast((-delta).coerceAtMost(g.subAgents.size))
                        }
                        g.copy(subAgents = nextSubs)
                    }
                },
            )
        }
    }

    fun updateGroupSharedContext(groupId: String, contextText: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(sharedContext = contextText) else g
                },
                snackbarMessage = "Konteks bersama grup diperbarui",
            )
        }
    }

    fun addGroupSharedSkill(groupId: String, name: String, prompt: String) {
        val cleanName = name.trim()
        val cleanPrompt = prompt.trim()
        if (cleanName.isEmpty() || cleanPrompt.isEmpty()) return
        val skill = SharedSkill(
            id = "sk-${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            prompt = cleanPrompt,
            enabled = true,
        )
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(sharedSkills = g.sharedSkills + skill) else g
                },
                snackbarMessage = "Skill \"$cleanName\" ditambahkan ke grup",
            )
        }
    }

    fun toggleGroupSharedSkill(groupId: String, skillId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        sharedSkills = g.sharedSkills.map { sk ->
                            if (sk.id == skillId) sk.copy(enabled = !sk.enabled) else sk
                        },
                    )
                },
            )
        }
    }

    fun deleteGroupSharedSkill(groupId: String, skillId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        sharedSkills = g.sharedSkills.filterNot { it.id == skillId },
                    )
                },
            )
        }
    }

    fun toggleGroupTarget(groupId: String, accountId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else {
                        val next = if (accountId in g.selectedTargetIds) {
                            g.selectedTargetIds - accountId
                        } else {
                            g.selectedTargetIds + accountId
                        }
                        g.copy(selectedTargetIds = next)
                    }
                },
            )
        }
    }

    fun clearGroupTargets(groupId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(selectedTargetIds = emptyList()) else g
                },
            )
        }
    }

    fun sendGroupMessage(groupId: String, text: String, replyToPreview: String? = null, attachmentName: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachmentName == null) return

        val snapshot = _uiState.value
        val group = snapshot.groups.find { it.id == groupId } ?: return
        val finalContent = trimmed.ifEmpty { "Mengirim lampiran: $attachmentName" }
        val userMsg = GroupMessage(
            id = "msg-${UUID.randomUUID().toString().take(6)}",
            senderName = "Anda",
            senderPlatform = null,
            roleBadge = null,
            content = finalContent,
            timeLabel = "Baru saja",
            replyToPreview = replyToPreview,
            attachmentName = attachmentName,
        )

        val mentionedIds = group.memberIds.filter { id ->
            val acc = snapshot.accounts.find { it.id == id }
            acc != null && finalContent.contains("@${acc.name}", ignoreCase = true)
        }
        val targetIds = (mentionedIds + group.selectedTargetIds).distinct().ifEmpty { group.memberIds }
        val targetAccounts = targetIds.mapNotNull { id -> snapshot.accounts.find { it.id == id } }

        val updatedArtifacts = if (attachmentName != null) {
            val newArt = ArtifactItem(
                id = "art-${UUID.randomUUID().toString().take(6)}",
                title = attachmentName,
                fileName = attachmentName,
                type = ArtifactType.DOCUMENT,
                source = ArtifactSource.USER,
                senderName = "Anda",
                groupName = group.name,
                content = finalContent,
                timeLabel = "Baru saja",
            )
            listOf(newArt) + snapshot.artifacts
        } else {
            snapshot.artifacts
        }

        _uiState.update { state ->
            state.copy(
                artifacts = updatedArtifacts,
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(messages = g.messages + userMsg) else g
                },
            )
        }

        // Real async dispatch: verify real target account sessions + call configured OpenAI-compatible endpoints
        viewModelScope.launch {
            val activeSkills = group.sharedSkills.filter { it.enabled }.joinToString("\n") { "- ${it.name}: ${it.prompt}" }
            val systemPrompt = buildString {
                if (group.sharedContext.isNotBlank()) append("Konteks Grup:\n${group.sharedContext}\n\n")
                if (activeSkills.isNotBlank()) append("Skill Aktif:\n$activeSkills")
            }.trim()

            // 1. Live session verification for targeted accounts (flags real Take Over / Login alerts into 3D office)
            val readyAccounts = mutableListOf<String>()
            val needsActionAccounts = mutableListOf<String>()
            for (acc in targetAccounts) {
                val cookieHeader = withContext(Dispatchers.IO) {
                    cookieVault.getCookieHeader(acc.id, acc.platform)
                }
                val proxySpec = resolveProxySpec(acc, snapshot.settings.upstreamProxyUrl)
                val authRes = RealProtocolClient.verifyAccountLive(acc, cookieHeader, proxySpec)
                applyLiveAuthResult(acc, authRes, silent = true)
                when (authRes) {
                    is LiveAuthResult.Authenticated -> readyAccounts += acc.name
                    is LiveAuthResult.NeedsTakeOver -> needsActionAccounts += "${acc.name} (butuh Take Over)"
                    is LiveAuthResult.NeedsLogin -> {
                        needsActionAccounts += "${acc.name} (belum login)"
                        val loginAlert = PendingApproval(
                            id = "to-${acc.id}",
                            accountId = acc.id,
                            accountName = acc.name,
                            platform = acc.platform,
                            kind = ApprovalKind.TAKEOVER,
                            title = "Login Akun ${acc.name}",
                            detail = "Akun ${acc.name} dituju di grup \"${group.name}\" tetapi belum memiliki sesi aktif. Ketuk Ambil Alih untuk login.",
                            timeLabel = "Baru saja",
                        )
                        _uiState.update { st ->
                            st.copy(
                                pendingApprovals = listOf(loginAlert) + st.pendingApprovals.filterNot { it.id == loginAlert.id },
                            )
                        }
                    }
                    is LiveAuthResult.NetworkError -> needsActionAccounts += "${acc.name} (jaringan error)"
                }
            }

            // 2. Real OpenAI-compatible External Agent or Local Brain HTTP dispatch if mentioned or enabled
            val mentionedExtAgents = snapshot.externalAgents.filter { ext ->
                finalContent.contains("@${ext.name}", ignoreCase = true)
            }
            val dispatchExtAgents = if (mentionedExtAgents.isNotEmpty()) {
                mentionedExtAgents
            } else if (snapshot.localBrain.enabled && snapshot.localBrain.endpointUrl.isNotBlank() &&
                RealProtocolClient.isAllowedHttpUrl(snapshot.localBrain.endpointUrl)
            ) {
                listOf(
                    ExternalAgent(
                        id = "local-brain",
                        name = snapshot.localBrain.providerLabel.ifBlank { "Local Brain" },
                        baseUrl = snapshot.localBrain.endpointUrl,
                        modelId = "default",
                        protocol = "OpenAI API",
                    ),
                )
            } else {
                emptyList()
            }

            var anyLiveExternalReply = false
            for (ext in dispatchExtAgents) {
                val reply = RealProtocolClient.sendOpenAiCompatibleChat(
                    agent = ext,
                    systemPrompt = systemPrompt,
                    userPrompt = finalContent,
                    apiKey = ext.apiKey.takeIf { it.isNotBlank() },
                    proxySpec = snapshot.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) },
                )
                if (reply is LiveChatReply.Success) {
                    anyLiveExternalReply = true
                    appendGroupReply(
                        groupId = groupId,
                        senderName = ext.name,
                        platform = AiPlatform.CHATGPT,
                        roleBadge = ext.modelId.take(14),
                        content = reply.text,
                    )
                }
            }

            // 3. Report live session & routing status cleanly without fabricating fake provider replies
            if (!anyLiveExternalReply) {
                val statusLines = buildString {
                    val modeText = group.workflowMode.fullLabel
                    append("Mode $modeText")
                    if (readyAccounts.isNotEmpty()) {
                        append(" · Sesi aktif terverifikasi: ${readyAccounts.joinToString(", ")}.")
                        append(" Ketuk profil akun di Beranda untuk membuka WebView terisolasi langsung dengan sesi tersebut.")
                    }
                    if (needsActionAccounts.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append("Menunggu aksi: ${needsActionAccounts.joinToString(", ")} — agen sudah mengangkat tangan di tab Approval / kantor 3D.")
                    }
                }
                if (statusLines.isNotBlank()) {
                    appendGroupReply(
                        groupId = groupId,
                        senderName = "Muse-R Router",
                        platform = AiPlatform.MUSE,
                        roleBadge = group.workflowMode.shortLabel,
                        content = statusLines,
                    )
                }
            }
        }
    }

    private fun appendGroupReply(
        groupId: String,
        senderName: String,
        platform: AiPlatform?,
        roleBadge: String?,
        content: String,
    ) {
        val msg = GroupMessage(
            id = "msg-${UUID.randomUUID().toString().take(6)}",
            senderName = senderName,
            senderPlatform = platform,
            roleBadge = roleBadge,
            content = content,
            timeLabel = "Live",
        )
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(messages = g.messages + msg) else g
                },
            )
        }
    }

    fun pinMessageToContext(groupId: String, messageId: String) {
        _uiState.update { state ->
            val group = state.groups.find { it.id == groupId } ?: return@update state
            val msg = group.messages.find { it.id == messageId } ?: return@update state
            val snippet = "${msg.senderName}: ${msg.content.take(140)}"
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        sharedContext = (g.sharedContext + "\n• $snippet").trim(),
                        messages = g.messages.map { m ->
                            if (m.id == messageId) m.copy(pinnedToContext = true) else m
                        },
                    )
                },
                snackbarMessage = "Pesan disematkan ke Konteks Bersama",
            )
        }
    }

    fun startNewGroupTopic(groupId: String, keepContext: Boolean) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        messages = emptyList(),
                        sharedContext = if (keepContext) g.sharedContext else "",
                    )
                },
                snackbarMessage = if (keepContext) "Topik baru dimulai (konteks dipertahankan)" else "Topik baru dimulai bersih",
            )
        }
    }

    fun clearGroupMessages(groupId: String) {
        _uiState.update { state ->
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id == groupId) g.copy(messages = emptyList()) else g
                },
                snackbarMessage = "Riwayat pesan lokal dibersihkan",
            )
        }
    }

    fun pinLatestConclusion(groupId: String) {
        _uiState.update { state ->
            val group = state.groups.find { it.id == groupId } ?: return@update state
            val latest = group.messages.lastOrNull()?.content?.take(140) ?: return@update state
            state.copy(
                groups = state.groups.map { g ->
                    if (g.id != groupId) g else g.copy(
                        sharedContext = (g.sharedContext + "\n• Kesimpulan: " + latest).trim(),
                    )
                },
                snackbarMessage = "Kesimpulan ronde terakhir disimpan ke Konteks Bersama",
            )
        }
    }

    // ---- Workspace CRUD ----

    fun addNote(title: String, body: String) {
        val cleanTitle = title.trim().ifEmpty { "Catatan Baru" }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return
        val note = QuickNote("n-${UUID.randomUUID().toString().take(6)}", cleanTitle, cleanBody, "Baru saja")
        _uiState.update { it.copy(notes = listOf(note) + it.notes, snackbarMessage = "Catatan \"$cleanTitle\" disimpan") }
    }

    fun deleteNote(noteId: String) {
        _uiState.update { it.copy(notes = it.notes.filterNot { n -> n.id == noteId }, snackbarMessage = "Catatan dihapus") }
    }

    fun addTemplate(shortcut: String, title: String, body: String) {
        val sc = shortcut.trim().let { if (it.startsWith("/")) it else "/$it" }
        val cleanTitle = title.trim().ifEmpty { "Template Baru" }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return
        val tpl = PromptTemplate("tpl-${UUID.randomUUID().toString().take(6)}", sc, cleanTitle, cleanBody)
        _uiState.update { it.copy(templates = listOf(tpl) + it.templates, snackbarMessage = "Template $sc disimpan") }
    }

    fun deleteTemplate(templateId: String) {
        _uiState.update { it.copy(templates = it.templates.filterNot { t -> t.id == templateId }, snackbarMessage = "Template dihapus") }
    }

    fun addCustomSite(name: String, url: String, description: String) {
        val cleanName = name.trim()
        val cleanUrl = url.trim().let { if (it.startsWith("http")) it else "https://$it" }
        if (cleanName.isEmpty() || cleanUrl.length < 10) return
        val site = CustomSite("site-${UUID.randomUUID().toString().take(6)}", cleanName, cleanUrl, description.trim().ifEmpty { "Container WebView terisolasi" })
        _uiState.update { it.copy(customSites = listOf(site) + it.customSites, snackbarMessage = "Situs kustom \"$cleanName\" ditambahkan") }
    }

    fun deleteCustomSite(siteId: String) {
        _uiState.update { it.copy(customSites = it.customSites.filterNot { s -> s.id == siteId }, snackbarMessage = "Situs kustom dihapus") }
    }

    fun addExternalAgent(name: String, baseUrl: String, modelId: String, protocol: String, apiKey: String = "") {
        val cleanName = name.trim()
        val cleanUrl = baseUrl.trim()
        if (cleanName.isEmpty() || !RealProtocolClient.isAllowedHttpUrl(cleanUrl)) {
            showMessage("URL agen eksternal wajib diawali http:// atau https://")
            return
        }
        val agent = ExternalAgent(
            id = "ext-${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            baseUrl = cleanUrl,
            modelId = modelId.trim().ifEmpty { "gpt-4o-mini" },
            protocol = protocol.ifBlank { "OpenAI API" },
            apiKey = apiKey.trim(),
        )
        _uiState.update { it.copy(externalAgents = listOf(agent) + it.externalAgents, snackbarMessage = "Agen \"$cleanName\" ditambahkan") }
    }

    fun deleteExternalAgent(agentId: String) {
        _uiState.update { it.copy(externalAgents = it.externalAgents.filterNot { a -> a.id == agentId }, snackbarMessage = "Agen eksternal dihapus") }
    }

    fun testExternalAgentConnection(agentId: String) {
        val snapshot = _uiState.value
        val agent = snapshot.externalAgents.find { it.id == agentId } ?: return
        showMessage("Menguji koneksi nyata ke ${agent.name}...")
        viewModelScope.launch {
            val proxySpec = snapshot.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
            val probe = RealProtocolClient.testOpenAiEndpoint(
                baseUrl = agent.baseUrl,
                apiKey = agent.apiKey.takeIf { it.isNotBlank() },
                proxySpec = proxySpec,
            )
            showMessage("${agent.name}: ${probe.detail}")
        }
    }

    fun updateLocalBrain(transform: (LocalBrainConfig) -> LocalBrainConfig) {
        _uiState.update { it.copy(localBrain = transform(it.localBrain)) }
    }

    fun testLocalBrainConnection() {
        val snapshot = _uiState.value
        val url = snapshot.localBrain.endpointUrl.trim()
        showMessage("Menguji endpoint Local Brain ($url)...")
        viewModelScope.launch {
            val proxySpec = snapshot.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
            val probe = RealProtocolClient.testOpenAiEndpoint(baseUrl = url, proxySpec = proxySpec)
            showMessage("Local Brain: ${probe.detail}")
        }
    }

    // ---- Real Proxy Pools & WebDAV Cloud Sync ----

    fun addProxyPool(name: String, region: String, rawEndpoints: String, rotating: Boolean) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val parsedEndpoints = rawEndpoints
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        val validEndpoints = parsedEndpoints.filter { RealProtocolClient.isValidProxyUrl(it) }
        if (validEndpoints.isEmpty()) {
            showMessage("Masukkan minimal 1 URL proxy valid (contoh: http://1.2.3.4:8080 atau socks5://127.0.0.1:1080)")
            return
        }
        val pool = ProxyPool(
            id = "pool-${UUID.randomUUID().toString().take(6)}",
            name = cleanName,
            nodeCount = validEndpoints.size,
            healthyCount = 0,
            regionSummary = region.trim().ifEmpty { "Custom" },
            latencyMs = -1,
            rotating = rotating,
            endpoints = validEndpoints,
        )
        _uiState.update {
            it.copy(
                proxyPools = listOf(pool) + it.proxyPools,
                snackbarMessage = "Proxy Pool \"$cleanName\" (${validEndpoints.size} node) disimpan — menguji koneksi...",
            )
        }
        testProxyPoolLatency(pool.id)
    }

    fun deleteProxyPool(poolId: String) {
        _uiState.update { it.copy(proxyPools = it.proxyPools.filterNot { p -> p.id == poolId }, snackbarMessage = "Proxy Pool dihapus") }
    }

    fun testProxyPoolLatency(poolId: String) {
        val target = _uiState.value.proxyPools.find { it.id == poolId } ?: return
        showMessage("Menguji koneksi TCP asli ke ${target.endpoints.size} server di ${target.name}...")
        viewModelScope.launch {
            val res = RealProtocolClient.testProxyPool(target)
            _uiState.update { state ->
                state.copy(
                    proxyPools = state.proxyPools.map { pool ->
                        if (pool.id != poolId) pool else pool.copy(
                            nodeCount = res.totalCount,
                            healthyCount = res.healthyCount,
                            latencyMs = res.averageLatencyMs,
                        )
                    },
                    snackbarMessage = res.summary,
                )
            }
        }
    }

    fun testUpstreamProxy() {
        val raw = _uiState.value.settings.upstreamProxyUrl.trim()
        if (raw.isEmpty()) {
            showMessage("Isi alamat proxy upstream terlebih dahulu (contoh: socks5://127.0.0.1:7890).")
            return
        }
        showMessage("Menguji koneksi TCP ke proxy upstream...")
        viewModelScope.launch {
            val res = RealProtocolClient.testProxyEndpoint(raw)
            showMessage("Proxy Upstream: ${res.detail}")
        }
    }

    fun updateCloudSync(transform: (CloudSyncConfig) -> CloudSyncConfig) {
        _uiState.update { it.copy(cloudSync = transform(it.cloudSync)) }
    }

    fun testWebDavConnection() {
        val snap = _uiState.value
        val cfg = snap.cloudSync
        showMessage("Menguji koneksi HTTP ke WebDAV...")
        viewModelScope.launch {
            val proxySpec = snap.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
            val probe = RealProtocolClient.testWebDavConnection(cfg.webDavUrl, cfg.webDavUser, cfg.webDavPassword, proxySpec)
            showMessage(probe.detail)
        }
    }

    fun uploadBackupToWebDav(passphrase: String, onDone: () -> Unit = {}) {
        val snap = _uiState.value
        val cfg = snap.cloudSync
        if (passphrase.trim().length < 4) {
            showMessage("Isi sandi enkripsi backup (.maam) minimal 4 karakter sebelum unggah ke WebDAV.")
            onDone()
            return
        }
        showMessage("Mengenkripsi & mengunggah backup ke WebDAV...")
        viewModelScope.launch {
            val exported = withContext(Dispatchers.Default) {
                MaamBackupCodec.exportEncrypted(
                    state = snap,
                    passphrase = passphrase,
                    cookieProvider = { acc -> cookieVault.getEntriesForExport(acc.id, acc.platform) },
                )
            }
            exported.onSuccess { encryptedJson ->
                val proxySpec = snap.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
                val putRes = RealProtocolClient.uploadWebDavBackup(
                    baseUrl = cfg.webDavUrl,
                    user = cfg.webDavUser,
                    password = cfg.webDavPassword,
                    encryptedPayload = encryptedJson,
                    proxySpec = proxySpec,
                )
                putRes.onSuccess { code ->
                    _uiState.update {
                        it.copy(
                            cloudSync = it.cloudSync.copy(lastSyncedLabel = "Unggah sukses (HTTP $code)"),
                            snackbarMessage = "Backup terenkripsi .maam berhasil diunggah ke WebDAV (HTTP $code).",
                        )
                    }
                }.onFailure { err ->
                    showMessage(err.message ?: "Gagal unggah ke WebDAV")
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Gagal mengenkripsi backup .maam")
            }
            onDone()
        }
    }

    fun downloadBackupFromWebDav(passphrase: String, onDone: () -> Unit = {}) {
        val snap = _uiState.value
        val cfg = snap.cloudSync
        if (passphrase.trim().length < 4) {
            showMessage("Isi sandi enkripsi backup (.maam) minimal 4 karakter untuk mendekripsi berkas WebDAV.")
            onDone()
            return
        }
        showMessage("Mengunduh backup dari WebDAV...")
        viewModelScope.launch {
            val proxySpec = snap.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
            val getRes = RealProtocolClient.downloadWebDavBackup(
                baseUrl = cfg.webDavUrl,
                user = cfg.webDavUser,
                password = cfg.webDavPassword,
                proxySpec = proxySpec,
            )
            getRes.onSuccess { rawBody ->
                importMaamBackup(rawBody, passphrase) { impRes ->
                    if (impRes.isSuccess) {
                        _uiState.update {
                            it.copy(cloudSync = it.cloudSync.copy(lastSyncedLabel = "Pulih dari WebDAV"))
                        }
                    }
                    onDone()
                }
            }.onFailure { err ->
                showMessage(err.message ?: "Gagal mengunduh dari WebDAV")
                onDone()
            }
        }
    }

    fun runRealBroadcast(prompt: String, onResult: (String) -> Unit = {}) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        val snap = _uiState.value
        val targets = buildList {
            addAll(snap.externalAgents)
            if (snap.localBrain.enabled && RealProtocolClient.isAllowedHttpUrl(snap.localBrain.endpointUrl)) {
                add(
                    ExternalAgent(
                        id = "local-brain",
                        name = snap.localBrain.providerLabel.ifBlank { "Local Brain" },
                        baseUrl = snap.localBrain.endpointUrl,
                        modelId = "default",
                        protocol = "OpenAI API",
                    ),
                )
            }
        }
        if (targets.isEmpty()) {
            val msg = "Belum ada Agen API / Local Brain aktif untuk broadcast HTTP. Tambahkan di Saya → AI Tools → Agen API / Local Brain."
            showMessage(msg)
            onResult(msg)
            return
        }
        showMessage("Mengirim broadcast HTTP asli ke ${targets.size} agen...")
        viewModelScope.launch {
            val proxySpec = snap.settings.upstreamProxyUrl.takeIf { RealProtocolClient.isValidProxyUrl(it) }
            val responses = mutableListOf<String>()
            var okCount = 0
            for (agent in targets) {
                when (val reply = RealProtocolClient.sendOpenAiCompatibleChat(
                    agent = agent,
                    systemPrompt = "",
                    userPrompt = cleanPrompt,
                    apiKey = agent.apiKey.takeIf { it.isNotBlank() },
                    proxySpec = proxySpec,
                )) {
                    is LiveChatReply.Success -> {
                        okCount++
                        responses += "## ${agent.name} (${reply.modelLabel})\n${reply.text}"
                    }
                    is LiveChatReply.NeedsTakeOver -> responses += "## ${agent.name}\n[Take Over]: ${reply.reason}"
                    is LiveChatReply.Error -> responses += "## ${agent.name}\n[Error]: ${reply.reason}"
                }
            }
            val combined = responses.joinToString("\n\n---\n\n")
            if (okCount > 0) {
                addArtifact(
                    title = "Broadcast: ${cleanPrompt.take(28)}",
                    fileName = "broadcast_${System.currentTimeMillis() % 10000}.md",
                    type = ArtifactType.DOCUMENT,
                    source = ArtifactSource.BOT,
                    senderName = "Broadcast ($okCount/${targets.size})",
                    groupName = "Broadcast",
                    content = "# Prompt\n$cleanPrompt\n\n$combined",
                )
            }
            val summary = if (okCount > 0) {
                "Broadcast selesai: $okCount/${targets.size} agen membalas (disimpan ke tab Artifacts)."
            } else {
                "Broadcast gagal: 0/${targets.size} agen merespons.\n$combined"
            }
            showMessage(summary)
            onResult(combined.ifBlank { summary })
        }
    }

    // ---- Settings & Theme ----

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
    }

    fun cycleThemeMode() {
        _uiState.update { state ->
            val next = when (state.settings.themeMode) {
                AppThemeMode.SYSTEM -> AppThemeMode.DARK
                AppThemeMode.DARK -> AppThemeMode.LIGHT
                AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
            }
            state.copy(
                settings = state.settings.copy(themeMode = next),
                snackbarMessage = "Tema: ${next.label}",
            )
        }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun emptyProductionState(): DiehaoUiState {
        return DiehaoUiState(
            accounts = emptyList(),
            groups = emptyList(),
            museSpaces = emptyList(),
            artifacts = emptyList(),
            pendingApprovals = emptyList(),
            approvalHistory = emptyList(),
            proxyPools = emptyList(),
            templates = emptyList(),
            notes = emptyList(),
            customSites = emptyList(),
            externalAgents = emptyList(),
            localBrain = LocalBrainConfig(enabled = false),
        )
    }
}
