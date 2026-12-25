package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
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
import com.example.model.LocalBrainConfig
import com.example.model.MuseSpaceItem
import com.example.model.PendingApproval
import com.example.model.PromptTemplate
import com.example.model.ProxyPool
import com.example.model.QuickNote
import com.example.model.SettingsState
import com.example.model.SharedSkill
import com.example.model.WorkflowMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AndroidKeyStore AES-256-GCM encrypted local storage confined strictly to
 * `context.filesDir`. Persists all real Muse-R user data across restarts with zero plaintext leaks.
 */
class LocalEncryptedStore(context: Context) {
    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "muse_r_state_v1.enc")
    private val cookieFile = File(appContext.filesDir, "muse_r_cookies_v1.enc")
    private val ioLock = Any()

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "muse_r_device_master_aes256_v1"
        private const val GCM_IV_LEN = 12
        private const val GCM_TAG_BITS = 128
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun writeEncryptedText(target: File, plainJson: String) {
        synchronized(ioLock) {
            val key = getOrCreateMasterKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainJson.toByteArray(StandardCharsets.UTF_8))

            val payload = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, payload, 0, iv.size)
            System.arraycopy(ciphertext, 0, payload, iv.size, ciphertext.size)

            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeBytes(payload)
            if (!tmp.renameTo(target)) {
                target.writeBytes(payload)
                tmp.delete()
            }
        }
    }

    private fun readEncryptedText(target: File): String? {
        synchronized(ioLock) {
            if (!target.exists() || target.length() <= GCM_IV_LEN) return null
            return runCatching {
                val raw = target.readBytes()
                val iv = raw.copyOfRange(0, GCM_IV_LEN)
                val ciphertext = raw.copyOfRange(GCM_IV_LEN, raw.size)
                val key = getOrCreateMasterKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
            }.getOrNull()
        }
    }

    // ---- Cookie Vault Storage (AccountId -> StoredCookieBundle) ----

    fun loadCookieMap(): Map<String, StoredAccountCookies> {
        val text = readEncryptedText(cookieFile) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(text)
            val out = mutableMapOf<String, StoredAccountCookies>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val accId = keys.next()
                val obj = root.optJSONObject(accId) ?: continue
                val originMap = mutableMapOf<String, String>()
                val originsObj = obj.optJSONObject("origins")
                if (originsObj != null) {
                    val oKeys = originsObj.keys()
                    while (oKeys.hasNext()) {
                        val origin = oKeys.next()
                        val cookieStr = originsObj.optString(origin)
                        if (cookieStr.isNotBlank()) originMap[origin] = cookieStr
                    }
                }
                val rawEntries = mutableListOf<StoredCookieEntry>()
                val arr = obj.optJSONArray("entries")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val eo = arr.optJSONObject(i) ?: continue
                        val name = eo.optString("name").trim()
                        val value = eo.optString("value")
                        if (name.isNotEmpty()) {
                            rawEntries += StoredCookieEntry(
                                name = name,
                                value = value,
                                domain = eo.optString("domain"),
                                path = eo.optString("path", "/"),
                                secure = eo.optBoolean("secure", true),
                                httpOnly = eo.optBoolean("httpOnly", false),
                            )
                        }
                    }
                }
                out[accId] = StoredAccountCookies(
                    originCookieHeaders = originMap,
                    entries = rawEntries,
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveCookieMap(map: Map<String, StoredAccountCookies>) {
        runCatching {
            val root = JSONObject()
            map.forEach { (accId, bundle) ->
                val originsObj = JSONObject()
                bundle.originCookieHeaders.forEach { (origin, hdr) ->
                    originsObj.put(origin, hdr)
                }
                val entriesArr = JSONArray()
                bundle.entries.forEach { e ->
                    entriesArr.put(
                        JSONObject().apply {
                            put("name", e.name)
                            put("value", e.value)
                            put("domain", e.domain)
                            put("path", e.path)
                            put("secure", e.secure)
                            put("httpOnly", e.httpOnly)
                        },
                    )
                }
                root.put(
                    accId,
                    JSONObject().apply {
                        put("origins", originsObj)
                        put("entries", entriesArr)
                        put("updatedAtMs", bundle.updatedAtMs)
                    },
                )
            }
            writeEncryptedText(cookieFile, root.toString())
        }
    }

    // ---- Full App State Persistence ----

    fun hasSavedState(): Boolean = stateFile.exists() && stateFile.length() > GCM_IV_LEN

    fun saveState(state: DiehaoUiState) {
        runCatching {
            val root = JSONObject().apply {
                put("version", 1)
                put("compactHomeGrid", state.compactHomeGrid)
                put("sortRecentFirst", state.sortRecentFirst)
                put("accountGroups", JSONArray(state.accountGroups))
                put("accounts", encodeAccounts(state.accounts))
                put("groups", encodeGroups(state.groups))
                put("museSpaces", encodeSpaces(state.museSpaces))
                put("artifacts", encodeArtifacts(state.artifacts))
                put("pendingApprovals", encodePendingApprovals(state.pendingApprovals))
                put("approvalHistory", encodeApprovalHistory(state.approvalHistory))
                put("proxyPools", encodeProxyPools(state.proxyPools))
                put("templates", encodeTemplates(state.templates))
                put("notes", encodeNotes(state.notes))
                put("customSites", encodeCustomSites(state.customSites))
                put("externalAgents", encodeExternalAgents(state.externalAgents))
                put("localBrain", encodeLocalBrain(state.localBrain))
                put("cloudSync", encodeCloudSync(state.cloudSync))
                put("settings", encodeSettings(state.settings))
                if (state.lastBackupImportSummary != null) {
                    put("lastBackupImportSummary", state.lastBackupImportSummary)
                }
            }
            writeEncryptedText(stateFile, root.toString())
        }
    }

    fun loadState(): DiehaoUiState? {
        val text = readEncryptedText(stateFile) ?: return null
        return runCatching {
            val root = JSONObject(text)
            val accGroupsArr = root.optJSONArray("accountGroups")
            val accGroups = if (accGroupsArr != null && accGroupsArr.length() > 0) {
                List(accGroupsArr.length()) { accGroupsArr.optString(it) }.filter { it.isNotBlank() }
            } else {
                listOf("Utama", "Kerja", "Riset")
            }

            DiehaoUiState(
                compactHomeGrid = root.optBoolean("compactHomeGrid", false),
                sortRecentFirst = root.optBoolean("sortRecentFirst", true),
                accountGroups = accGroups,
                accounts = decodeAccounts(root.optJSONArray("accounts")),
                groups = decodeGroups(root.optJSONArray("groups")),
                museSpaces = decodeSpaces(root.optJSONArray("museSpaces")),
                artifacts = decodeArtifacts(root.optJSONArray("artifacts")),
                pendingApprovals = decodePendingApprovals(root.optJSONArray("pendingApprovals")),
                approvalHistory = decodeApprovalHistory(root.optJSONArray("approvalHistory")),
                proxyPools = decodeProxyPools(root.optJSONArray("proxyPools")),
                templates = decodeTemplates(root.optJSONArray("templates")),
                notes = decodeNotes(root.optJSONArray("notes")),
                customSites = decodeCustomSites(root.optJSONArray("customSites")),
                externalAgents = decodeExternalAgents(root.optJSONArray("externalAgents")),
                localBrain = decodeLocalBrain(root.optJSONObject("localBrain")),
                cloudSync = decodeCloudSync(root.optJSONObject("cloudSync")),
                settings = decodeSettings(root.optJSONObject("settings")),
                lastBackupImportSummary = root.optString("lastBackupImportSummary").takeIf { it.isNotBlank() },
            )
        }.getOrNull()
    }

    // ---- Encoders / Decoders ----

    private fun encodeAccounts(list: List<AiAccount>) = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("platform", a.platform.name)
                    put("entryUrl", a.entryUrl)
                    put("quotaPercent", a.quotaPercent)
                    put("resetHint", a.resetHint)
                    if (a.proxyLabel != null) put("proxyLabel", a.proxyLabel)
                    put("lightweightMode", a.lightweightMode)
                    put("pinned", a.pinned)
                    put("unreadCount", a.unreadCount)
                    put("lastMessage", a.lastMessage)
                    put("lastTime", a.lastTime)
                    put("groupTag", a.groupTag)
                    put("timezone", a.timezone)
                    put("cookieSummary", a.cookieSummary)
                    if (a.avatarUri != null) put("avatarUri", a.avatarUri)
                    if (a.emailHint != null) put("emailHint", a.emailHint)
                    put("sessionVerified", a.sessionVerified)
                },
            )
        }
    }

    private fun decodeAccounts(arr: JSONArray?): List<AiAccount> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val platform = runCatching { AiPlatform.valueOf(o.optString("platform", "MUSE")) }.getOrDefault(AiPlatform.MUSE)
            AiAccount(
                id = o.optString("id"),
                name = o.optString("name"),
                platform = platform,
                entryUrl = o.optString("entryUrl").ifBlank { platform.defaultUrl },
                quotaPercent = o.optInt("quotaPercent", 100),
                resetHint = o.optString("resetHint"),
                proxyLabel = o.optString("proxyLabel").takeIf { it.isNotBlank() },
                lightweightMode = o.optBoolean("lightweightMode", false),
                pinned = o.optBoolean("pinned", false),
                unreadCount = o.optInt("unreadCount", 0),
                lastMessage = o.optString("lastMessage"),
                lastTime = o.optString("lastTime"),
                groupTag = o.optString("groupTag", "Utama"),
                timezone = o.optString("timezone", "Auto"),
                cookieSummary = o.optString("cookieSummary"),
                avatarUri = o.optString("avatarUri").takeIf { it.isNotBlank() },
                emailHint = o.optString("emailHint").takeIf { it.isNotBlank() },
                sessionVerified = o.optBoolean("sessionVerified", false),
            )
        }
    }

    private fun encodeGroups(list: List<GroupChat>) = JSONArray().apply {
        list.forEach { g ->
            put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("memberIds", JSONArray(g.memberIds))
                    put(
                        "subAgents",
                        JSONArray().apply {
                            g.subAgents.forEach { s ->
                                put(
                                    JSONObject().apply {
                                        put("id", s.id)
                                        put("name", s.name)
                                        put("platform", s.platform.name)
                                        put("roleLabel", s.roleLabel)
                                    },
                                )
                            }
                        },
                    )
                    put("selectedTargetIds", JSONArray(g.selectedTargetIds))
                    put("workflowMode", g.workflowMode.name)
                    if (g.commanderMemberId != null) put("commanderMemberId", g.commanderMemberId)
                    put("relayHops", g.relayHops)
                    put("commanderRounds", g.commanderRounds)
                    put("membersSeePeerReplies", g.membersSeePeerReplies)
                    put("allowRevisionLoop", g.allowRevisionLoop)
                    put("sharedContext", g.sharedContext)
                    put(
                        "sharedSkills",
                        JSONArray().apply {
                            g.sharedSkills.forEach { sk ->
                                put(
                                    JSONObject().apply {
                                        put("id", sk.id)
                                        put("name", sk.name)
                                        put("prompt", sk.prompt)
                                        put("enabled", sk.enabled)
                                    },
                                )
                            }
                        },
                    )
                    put("sharedFilesCount", g.sharedFilesCount)
                    put(
                        "messages",
                        JSONArray().apply {
                            g.messages.takeLast(80).forEach { m ->
                                put(
                                    JSONObject().apply {
                                        put("id", m.id)
                                        put("senderName", m.senderName)
                                        if (m.senderPlatform != null) put("senderPlatform", m.senderPlatform.name)
                                        if (m.roleBadge != null) put("roleBadge", m.roleBadge)
                                        put("content", m.content)
                                        put("timeLabel", m.timeLabel)
                                        put("pinnedToContext", m.pinnedToContext)
                                        if (m.replyToPreview != null) put("replyToPreview", m.replyToPreview)
                                        if (m.attachmentName != null) put("attachmentName", m.attachmentName)
                                    },
                                )
                            }
                        },
                    )
                    put("pinned", g.pinned)
                    if (g.avatarUri != null) put("avatarUri", g.avatarUri)
                    put("accentIndex", g.accentIndex)
                },
            )
        }
    }

    private fun decodeGroups(arr: JSONArray?): List<GroupChat> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val mArr = o.optJSONArray("memberIds") ?: JSONArray()
            val tArr = o.optJSONArray("selectedTargetIds") ?: JSONArray()
            val sArr = o.optJSONArray("subAgents") ?: JSONArray()
            val skArr = o.optJSONArray("sharedSkills") ?: JSONArray()
            val msgArr = o.optJSONArray("messages") ?: JSONArray()

            GroupChat(
                id = o.optString("id"),
                name = o.optString("name"),
                memberIds = List(mArr.length()) { mArr.optString(it) },
                subAgents = List(sArr.length()) { idx ->
                    val so = sArr.getJSONObject(idx)
                    GroupSubAgent(
                        id = so.optString("id"),
                        name = so.optString("name"),
                        platform = runCatching { AiPlatform.valueOf(so.optString("platform", "MUSE")) }.getOrDefault(AiPlatform.MUSE),
                        roleLabel = so.optString("roleLabel", "Worker"),
                    )
                },
                selectedTargetIds = List(tArr.length()) { tArr.optString(it) },
                workflowMode = runCatching { WorkflowMode.valueOf(o.optString("workflowMode", "PARALLEL")) }.getOrDefault(WorkflowMode.PARALLEL),
                commanderMemberId = o.optString("commanderMemberId").takeIf { it.isNotBlank() },
                relayHops = o.optInt("relayHops", 3),
                commanderRounds = o.optInt("commanderRounds", 2),
                membersSeePeerReplies = o.optBoolean("membersSeePeerReplies", true),
                allowRevisionLoop = o.optBoolean("allowRevisionLoop", false),
                sharedContext = o.optString("sharedContext"),
                sharedSkills = List(skArr.length()) { idx ->
                    val sko = skArr.getJSONObject(idx)
                    SharedSkill(sko.optString("id"), sko.optString("name"), sko.optString("prompt"), sko.optBoolean("enabled", true))
                },
                sharedFilesCount = o.optInt("sharedFilesCount", 0),
                messages = List(msgArr.length()) { idx ->
                    val mo = msgArr.getJSONObject(idx)
                    GroupMessage(
                        id = mo.optString("id"),
                        senderName = mo.optString("senderName"),
                        senderPlatform = mo.optString("senderPlatform").takeIf { it.isNotBlank() }?.let {
                            runCatching { AiPlatform.valueOf(it) }.getOrNull()
                        },
                        roleBadge = mo.optString("roleBadge").takeIf { it.isNotBlank() },
                        content = mo.optString("content"),
                        timeLabel = mo.optString("timeLabel"),
                        pinnedToContext = mo.optBoolean("pinnedToContext", false),
                        replyToPreview = mo.optString("replyToPreview").takeIf { it.isNotBlank() },
                        attachmentName = mo.optString("attachmentName").takeIf { it.isNotBlank() },
                    )
                },
                pinned = o.optBoolean("pinned", true),
                avatarUri = o.optString("avatarUri").takeIf { it.isNotBlank() },
                accentIndex = o.optInt("accentIndex", 0),
            )
        }
    }

    private fun encodeSpaces(list: List<MuseSpaceItem>) = JSONArray().apply {
        list.forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("accountId", s.accountId)
                    put("title", s.title)
                    put("slug", s.slug)
                    put("url", s.url)
                    put("kind", s.kind)
                    put("updatedLabel", s.updatedLabel)
                },
            )
        }
    }

    private fun decodeSpaces(arr: JSONArray?): List<MuseSpaceItem> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            MuseSpaceItem(
                id = o.optString("id"),
                accountId = o.optString("accountId"),
                title = o.optString("title"),
                slug = o.optString("slug"),
                url = o.optString("url"),
                kind = o.optString("kind", "Static"),
                updatedLabel = o.optString("updatedLabel"),
            )
        }
    }

    private fun encodeArtifacts(list: List<ArtifactItem>) = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("fileName", a.fileName)
                    put("type", a.type.name)
                    put("source", a.source.name)
                    put("senderName", a.senderName)
                    put("groupName", a.groupName)
                    put("content", a.content)
                    if (a.imageUri != null) put("imageUri", a.imageUri)
                    put("timeLabel", a.timeLabel)
                },
            )
        }
    }

    private fun decodeArtifacts(arr: JSONArray?): List<ArtifactItem> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ArtifactItem(
                id = o.optString("id"),
                title = o.optString("title"),
                fileName = o.optString("fileName"),
                type = runCatching { ArtifactType.valueOf(o.optString("type", "DOCUMENT")) }.getOrDefault(ArtifactType.DOCUMENT),
                source = runCatching { ArtifactSource.valueOf(o.optString("source", "BOT")) }.getOrDefault(ArtifactSource.BOT),
                senderName = o.optString("senderName"),
                groupName = o.optString("groupName"),
                content = o.optString("content"),
                imageUri = o.optString("imageUri").takeIf { it.isNotBlank() },
                timeLabel = o.optString("timeLabel"),
            )
        }
    }

    private fun encodePendingApprovals(list: List<PendingApproval>) = JSONArray().apply {
        list.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("accountId", p.accountId)
                    put("accountName", p.accountName)
                    put("platform", p.platform.name)
                    put("kind", p.kind.name)
                    put("title", p.title)
                    put("detail", p.detail)
                    put("timeLabel", p.timeLabel)
                },
            )
        }
    }

    private fun decodePendingApprovals(arr: JSONArray?): List<PendingApproval> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PendingApproval(
                id = o.optString("id"),
                accountId = o.optString("accountId"),
                accountName = o.optString("accountName"),
                platform = runCatching { AiPlatform.valueOf(o.optString("platform", "MUSE")) }.getOrDefault(AiPlatform.MUSE),
                kind = runCatching { ApprovalKind.valueOf(o.optString("kind", "APPROVAL")) }.getOrDefault(ApprovalKind.APPROVAL),
                title = o.optString("title"),
                detail = o.optString("detail"),
                timeLabel = o.optString("timeLabel"),
            )
        }
    }

    private fun encodeApprovalHistory(list: List<ApprovalHistoryItem>) = JSONArray().apply {
        list.take(40).forEach { h ->
            put(
                JSONObject().apply {
                    put("id", h.id)
                    put("accountName", h.accountName)
                    put("platform", h.platform.name)
                    put("kind", h.kind.name)
                    put("title", h.title)
                    put("status", h.status.name)
                    put("timeLabel", h.timeLabel)
                },
            )
        }
    }

    private fun decodeApprovalHistory(arr: JSONArray?): List<ApprovalHistoryItem> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ApprovalHistoryItem(
                id = o.optString("id"),
                accountName = o.optString("accountName"),
                platform = runCatching { AiPlatform.valueOf(o.optString("platform", "MUSE")) }.getOrDefault(AiPlatform.MUSE),
                kind = runCatching { ApprovalKind.valueOf(o.optString("kind", "APPROVAL")) }.getOrDefault(ApprovalKind.APPROVAL),
                title = o.optString("title"),
                status = runCatching { ApprovalStatus.valueOf(o.optString("status", "APPROVED")) }.getOrDefault(ApprovalStatus.APPROVED),
                timeLabel = o.optString("timeLabel"),
            )
        }
    }

    private fun encodeProxyPools(list: List<ProxyPool>) = JSONArray().apply {
        list.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("nodeCount", p.nodeCount)
                    put("healthyCount", p.healthyCount)
                    put("regionSummary", p.regionSummary)
                    put("latencyMs", p.latencyMs)
                    put("rotating", p.rotating)
                    put("endpoints", JSONArray(p.endpoints))
                },
            )
        }
    }

    private fun decodeProxyPools(arr: JSONArray?): List<ProxyPool> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val epArr = o.optJSONArray("endpoints")
            val endpoints = if (epArr != null) {
                List(epArr.length()) { epArr.optString(it) }.filter { it.isNotBlank() }
            } else {
                emptyList()
            }
            ProxyPool(
                id = o.optString("id"),
                name = o.optString("name"),
                nodeCount = o.optInt("nodeCount", endpoints.size),
                healthyCount = o.optInt("healthyCount", 0),
                regionSummary = o.optString("regionSummary"),
                latencyMs = o.optInt("latencyMs", -1),
                rotating = o.optBoolean("rotating", false),
                endpoints = endpoints,
            )
        }
    }

    private fun encodeTemplates(list: List<PromptTemplate>) = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject().apply { put("id", t.id); put("shortcut", t.shortcut); put("title", t.title); put("body", t.body) })
        }
    }

    private fun decodeTemplates(arr: JSONArray?): List<PromptTemplate> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PromptTemplate(o.optString("id"), o.optString("shortcut"), o.optString("title"), o.optString("body"))
        }
    }

    private fun encodeNotes(list: List<QuickNote>) = JSONArray().apply {
        list.forEach { n ->
            put(JSONObject().apply { put("id", n.id); put("title", n.title); put("preview", n.preview); put("updatedAt", n.updatedAt) })
        }
    }

    private fun decodeNotes(arr: JSONArray?): List<QuickNote> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            QuickNote(o.optString("id"), o.optString("title"), o.optString("preview"), o.optString("updatedAt"))
        }
    }

    private fun encodeCustomSites(list: List<CustomSite>) = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply { put("id", s.id); put("name", s.name); put("url", s.url); put("description", s.description) })
        }
    }

    private fun decodeCustomSites(arr: JSONArray?): List<CustomSite> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            CustomSite(o.optString("id"), o.optString("name"), o.optString("url"), o.optString("description"))
        }
    }

    private fun encodeExternalAgents(list: List<ExternalAgent>) = JSONArray().apply {
        list.forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("name", e.name)
                    put("baseUrl", e.baseUrl)
                    put("modelId", e.modelId)
                    put("protocol", e.protocol)
                    if (e.apiKey.isNotBlank()) put("apiKey", e.apiKey)
                },
            )
        }
    }

    private fun decodeExternalAgents(arr: JSONArray?): List<ExternalAgent> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ExternalAgent(
                id = o.optString("id"),
                name = o.optString("name"),
                baseUrl = o.optString("baseUrl"),
                modelId = o.optString("modelId"),
                protocol = o.optString("protocol"),
                apiKey = o.optString("apiKey", ""),
            )
        }
    }

    private fun encodeLocalBrain(c: LocalBrainConfig) = JSONObject().apply {
        put("enabled", c.enabled)
        put("providerLabel", c.providerLabel)
        put("endpointUrl", c.endpointUrl)
        put("autoSummarizeContext", c.autoSummarizeContext)
    }

    private fun decodeLocalBrain(o: JSONObject?): LocalBrainConfig {
        if (o == null) return LocalBrainConfig()
        return LocalBrainConfig(
            enabled = o.optBoolean("enabled", false),
            providerLabel = o.optString("providerLabel", "OpenAI-Compatible Local"),
            endpointUrl = o.optString("endpointUrl", "http://127.0.0.1:11434/v1"),
            autoSummarizeContext = o.optBoolean("autoSummarizeContext", true),
        )
    }

    private fun encodeCloudSync(c: CloudSyncConfig) = JSONObject().apply {
        put("webDavUrl", c.webDavUrl)
        put("webDavUser", c.webDavUser)
        if (c.webDavPassword.isNotBlank()) put("webDavPassword", c.webDavPassword)
        put("autoSyncOnLaunch", c.autoSyncOnLaunch)
        put("lastSyncedLabel", c.lastSyncedLabel)
    }

    private fun decodeCloudSync(o: JSONObject?): CloudSyncConfig {
        if (o == null) return CloudSyncConfig()
        return CloudSyncConfig(
            webDavUrl = o.optString("webDavUrl", ""),
            webDavUser = o.optString("webDavUser", ""),
            webDavPassword = o.optString("webDavPassword", ""),
            autoSyncOnLaunch = o.optBoolean("autoSyncOnLaunch", false),
            lastSyncedLabel = o.optString("lastSyncedLabel", "Belum disinkronkan"),
        )
    }

    private fun encodeSettings(s: SettingsState) = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("dynamicColors", s.dynamicColors)
        put("fontScale", s.fontScale.toDouble())
        put("languageLabel", s.languageLabel)
        put("notificationsEnabled", s.notificationsEnabled)
        put("soundEnabled", s.soundEnabled)
        put("soundPreset", s.soundPreset)
        put("onlyNotifyBackground", s.onlyNotifyBackground)
        put("protocolDirectMode", s.protocolDirectMode)
        put("autoApproveTools", s.autoApproveTools)
        put("singleSessionPerProxy", s.singleSessionPerProxy)
        put("keepAliveIntervalMin", s.keepAliveIntervalMin)
        put("sameIpWarning", s.sameIpWarning)
        put("captureProtocolLogs", s.captureProtocolLogs)
        put("encryptLegacyCookies", s.encryptLegacyCookies)
        put("upstreamProxyUrl", s.upstreamProxyUrl)
    }

    private fun decodeSettings(o: JSONObject?): SettingsState {
        if (o == null) return SettingsState()
        return SettingsState(
            themeMode = runCatching { AppThemeMode.valueOf(o.optString("themeMode", "SYSTEM")) }.getOrDefault(AppThemeMode.SYSTEM),
            dynamicColors = o.optBoolean("dynamicColors", false),
            fontScale = o.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
            languageLabel = o.optString("languageLabel", "Bahasa Indonesia"),
            notificationsEnabled = o.optBoolean("notificationsEnabled", true),
            soundEnabled = o.optBoolean("soundEnabled", true),
            soundPreset = o.optString("soundPreset", "Crystal"),
            onlyNotifyBackground = o.optBoolean("onlyNotifyBackground", true),
            protocolDirectMode = o.optBoolean("protocolDirectMode", true),
            autoApproveTools = o.optBoolean("autoApproveTools", false),
            singleSessionPerProxy = o.optBoolean("singleSessionPerProxy", true),
            keepAliveIntervalMin = o.optInt("keepAliveIntervalMin", 15),
            sameIpWarning = o.optBoolean("sameIpWarning", true),
            captureProtocolLogs = o.optBoolean("captureProtocolLogs", false),
            encryptLegacyCookies = o.optBoolean("encryptLegacyCookies", true),
            upstreamProxyUrl = o.optString("upstreamProxyUrl", ""),
        )
    }
}

data class StoredCookieEntry(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val secure: Boolean = true,
    val httpOnly: Boolean = false,
)

data class StoredAccountCookies(
    val originCookieHeaders: Map<String, String> = emptyMap(),
    val entries: List<StoredCookieEntry> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    fun buildCookieHeaderFor(platform: AiPlatform): String {
        val parts = linkedMapOf<String, String>()
        // 1. Add structured entries (from .maam import or manual import)
        entries.forEach { e ->
            if (e.name.isNotBlank()) parts[e.name] = e.value
        }
        // 2. Overlay live origin headers captured from WebView
        platform.cookieOrigins.forEach { origin ->
            originCookieHeaders[origin]?.split(";")?.forEach { token ->
                val idx = token.indexOf('=')
                if (idx > 0) {
                    val k = token.substring(0, idx).trim()
                    val v = token.substring(idx + 1).trim()
                    if (k.isNotEmpty()) parts[k] = v
                }
            }
        }
        return parts.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun totalCookieCount(): Int {
        val names = mutableSetOf<String>()
        entries.forEach { if (it.name.isNotBlank()) names += it.name }
        originCookieHeaders.values.forEach { hdr ->
            hdr.split(";").forEach { token ->
                val idx = token.indexOf('=')
                if (idx > 0) names += token.substring(0, idx).trim()
            }
        }
        return names.size
    }
}
