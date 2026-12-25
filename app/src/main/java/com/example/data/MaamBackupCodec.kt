package com.example.data

import android.util.Base64
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.CustomSite
import com.example.model.DiehaoUiState
import com.example.model.ExternalAgent
import com.example.model.GroupChat
import com.example.model.GroupMessage
import com.example.model.PromptTemplate
import com.example.model.ProxyPool
import com.example.model.QuickNote
import com.example.model.SharedSkill
import com.example.model.WorkflowMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class MaamImportResult(
    val accounts: List<AiAccount>,
    val accountCookies: Map<String, List<StoredCookieEntry>>,
    val groups: List<GroupChat>,
    val notes: List<QuickNote>,
    val templates: List<PromptTemplate>,
    val customSites: List<CustomSite>,
    val externalAgents: List<ExternalAgent>,
    val proxyPools: List<ProxyPool>,
    val cookieAccountCount: Int,
    val sourcePlatform: String,
)

/**
 * Cryptographically compatible reader & writer for original Diehao / MAAM `.maam` encrypted backups.
 * Mirrors `src-tauri/src/sync_bundle.rs`:
 * - Envelope magic: `MAAM_SYNC`, version 1 (plain UTF-8) & version 2 (gzip)
 * - KDF: `pbkdf2-sha256` (120,000 iterations, 32-byte key)
 * - Cipher: `aes-256-gcm` (12-byte nonce, 128-bit auth tag)
 * Also accepts unencrypted raw `SyncBundlePayload` JSON exports as fallback.
 */
object MaamBackupCodec {
    private const val MAGIC = "MAAM_SYNC"
    private const val VERSION_PLAIN = 1
    private const val VERSION_GZIP = 2
    private const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun decryptAndParse(rawContent: String, passphrase: String): Result<MaamImportResult> = runCatching {
        val trimmed = rawContent.trim()
        require(trimmed.isNotEmpty()) { "Berkas backup kosong." }

        val root = JSONObject(trimmed)
        val payloadJson = if (root.optString("magic") == MAGIC) {
            val pass = passphrase.trim()
            require(pass.length >= 4) { "Sandi backup minimal 4 karakter." }

            val version = root.optInt("version", -1)
            require(version == VERSION_PLAIN || version == VERSION_GZIP) {
                "Versi backup .maam tidak didukung (v$version)."
            }
            require(root.optString("cipher") == "aes-256-gcm" && root.optString("kdf") == "pbkdf2-sha256") {
                "Algoritma enkripsi backup tidak dikenali."
            }
            val iterations = root.optInt("iterations", DEFAULT_ITERATIONS)
            require(iterations in 10_000..1_000_000) { "Parameter iterasi PBKDF2 tidak valid." }

            val salt = Base64.decode(root.getString("saltB64").trim(), Base64.DEFAULT)
            val nonce = Base64.decode(root.getString("nonceB64").trim(), Base64.DEFAULT)
            val ciphertext = Base64.decode(root.getString("ciphertextB64").trim(), Base64.DEFAULT)
            require(nonce.size == 12) { "Nonce AES-GCM tidak valid." }

            val keyBytes = deriveKey(pass, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
            val plaintext = try {
                cipher.doFinal(ciphertext)
            } catch (_: Exception) {
                throw IllegalArgumentException("Sandi backup salah atau berkas .maam rusak.")
            }

            val finalBytes = if (plaintext.size >= 2 &&
                plaintext[0] == 0x1f.toByte() &&
                plaintext[1] == 0x8b.toByte()
            ) {
                GZIPInputStream(ByteArrayInputStream(plaintext)).use { it.readBytes() }
            } else {
                plaintext
            }
            JSONObject(String(finalBytes, StandardCharsets.UTF_8))
        } else {
            // Unencrypted SyncBundlePayload JSON fallback
            require(root.has("accounts") || root.has("groupChats") || root.has("notes")) {
                "Format berkas tidak dikenali. Pilih berkas .maam dari aplikasi asli atau JSON Muse-R."
            }
            root
        }

        parsePayload(payloadJson)
    }

    fun exportEncrypted(
        state: DiehaoUiState,
        passphrase: String,
        cookieProvider: (AiAccount) -> List<StoredCookieEntry> = { emptyList() },
    ): Result<String> = runCatching {
        val pass = passphrase.trim()
        require(pass.length >= 4) { "Sandi enkripsi minimal 4 karakter." }

        val nowMs = System.currentTimeMillis()
        val payload = buildPayloadJson(state, nowMs, cookieProvider)
        val plainBytes = payload.toString().toByteArray(StandardCharsets.UTF_8)

        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val nonce = ByteArray(12).also { random.nextBytes(it) }
        val keyBytes = deriveKey(pass, salt, DEFAULT_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
        val ciphertext = cipher.doFinal(plainBytes)

        JSONObject().apply {
            put("magic", MAGIC)
            put("version", VERSION_PLAIN)
            put("kdf", "pbkdf2-sha256")
            put("iterations", DEFAULT_ITERATIONS)
            put("cipher", "aes-256-gcm")
            put("saltB64", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("nonceB64", Base64.encodeToString(nonce, Base64.NO_WRAP))
            put("ciphertextB64", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            put("createdAtMs", nowMs)
            put("sourcePlatform", "android-muse-r")
            put("accountCount", state.accounts.size)
        }.toString(2)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun parsePayload(root: JSONObject): MaamImportResult {
        val sourcePlatform = root.optString("sourcePlatform", "desktop")
        val cookiesObj = root.optJSONObject("accountCookies")
        val cookieAccountCount = cookiesObj?.length() ?: 0

        val proxyPoolMap = mutableMapOf<String, String>()
        val proxyPools = mutableListOf<ProxyPool>()
        val poolsArr = root.optJSONArray("proxyPools") ?: JSONArray()
        for (i in 0 until poolsArr.length()) {
            val o = poolsArr.optJSONObject(i) ?: continue
            val id = o.optString("id").ifBlank { "pool-${UUID.randomUUID().toString().take(6)}" }
            val name = o.optString("name").ifBlank { "Proxy Pool ${i + 1}" }
            proxyPoolMap[id] = name
            val proxies = o.optJSONArray("proxies")
            val subNodes = o.optJSONArray("subscriptionNodes")
            val endpoints = mutableListOf<String>()
            if (proxies != null) {
                for (pIdx in 0 until proxies.length()) {
                    val rawStr = proxies.optString(pIdx).trim()
                    if (rawStr.isNotEmpty() && !rawStr.startsWith("{")) {
                        endpoints += rawStr
                    } else {
                        val po = proxies.optJSONObject(pIdx)
                        val url = po?.optString("url")?.ifBlank { po.optString("proxyUrl") }?.trim()
                        if (!url.isNullOrEmpty()) endpoints += url
                    }
                }
            }
            if (subNodes != null) {
                for (sIdx in 0 until subNodes.length()) {
                    val so = subNodes.optJSONObject(sIdx)
                    val url = so?.optString("url")?.ifBlank { so.optString("proxyUrl") }?.trim()
                    if (!url.isNullOrEmpty()) endpoints += url
                }
            }
            val nodeCount = endpoints.size
            proxyPools += ProxyPool(
                id = id,
                name = name,
                nodeCount = nodeCount,
                healthyCount = 0,
                regionSummary = o.optString("timezone").ifBlank { "Diimpor" },
                latencyMs = -1,
                rotating = o.optBoolean("dynamicRotating", false),
                endpoints = endpoints.distinct(),
            )
        }

        val uuidToAccountId = mutableMapOf<String, String>()
        val extractedCookies = mutableMapOf<String, List<StoredCookieEntry>>()
        val accounts = mutableListOf<AiAccount>()
        val accArr = root.optJSONArray("accounts") ?: JSONArray()
        for (i in 0 until accArr.length()) {
            val o = accArr.optJSONObject(i) ?: continue
            val providerId = o.optString("providerId", "muse")
            val uuid = o.optString("uuid").ifBlank { UUID.randomUUID().toString().take(8) }
            val platform = mapPlatform(providerId)
            val alias = o.optString("alias").ifBlank { o.optString("accountEmail").ifBlank { "${platform.displayName} #${i + 1}" } }
            val poolId = o.optString("proxyPoolId").takeIf { it.isNotBlank() }
            val proxyUrl = o.optString("proxyUrl").takeIf { it.isNotBlank() }
            val proxyLabel = poolId?.let { proxyPoolMap[it] ?: it } ?: proxyUrl
            val cookieKey = "$providerId:$uuid"
            val cookieArr = cookiesObj?.optJSONArray(cookieKey)
            val accId = "imp-$uuid"
            uuidToAccountId[uuid] = accId
            uuidToAccountId[cookieKey] = accId

            val parsedCookieList = mutableListOf<StoredCookieEntry>()
            if (cookieArr != null) {
                val fallbackDomain = ".${platform.shortDomain}"
                for (cIdx in 0 until cookieArr.length()) {
                    val co = cookieArr.optJSONObject(cIdx) ?: continue
                    val cName = co.optString("name").trim()
                    val cVal = co.optString("value")
                    if (cName.isNotEmpty()) {
                        parsedCookieList += StoredCookieEntry(
                            name = cName,
                            value = cVal,
                            domain = co.optString("domain").ifBlank { fallbackDomain },
                            path = co.optString("path", "/"),
                            secure = co.optBoolean("secure", true),
                            httpOnly = co.optBoolean("httpOnly", false),
                        )
                    }
                }
            }
            if (parsedCookieList.isNotEmpty()) {
                extractedCookies[accId] = parsedCookieList
            }
            val cookieCount = parsedCookieList.size

            accounts += AiAccount(
                id = accId,
                name = alias,
                platform = platform,
                entryUrl = platform.defaultUrl,
                quotaPercent = if (o.has("quotaPercent") && !o.isNull("quotaPercent")) o.optInt("quotaPercent", 100) else 100,
                resetHint = o.optString("quotaText").ifBlank { "Diimpor dari .maam" },
                proxyLabel = proxyLabel,
                lightweightMode = o.optBoolean("lightweightChat", true),
                pinned = false,
                unreadCount = 0,
                lastMessage = o.optString("accountEmail").takeIf { it.isNotBlank() }
                    ?: "Sesi dipulihkan dari backup asli ($sourcePlatform)",
                lastTime = "Impor",
                groupTag = o.optString("groupName").ifBlank { "Utama" },
                timezone = o.optString("timezone").ifBlank { "Auto" },
                emailHint = o.optString("accountEmail").takeIf { it.isNotBlank() },
                cookieSummary = if (cookieCount > 0) {
                    "$cookieCount cookie dipulihkan · Siap dipakai"
                } else {
                    "Profil dipulihkan · Ketuk untuk login"
                },
                sessionVerified = cookieCount > 0,
            )
        }

        val groups = mutableListOf<GroupChat>()
        val grpArr = root.optJSONArray("groupChats") ?: JSONArray()
        for (i in 0 until grpArr.length()) {
            val o = grpArr.optJSONObject(i) ?: continue
            val gid = o.optString("id").ifBlank { "grp-${UUID.randomUUID().toString().take(6)}" }
            val name = o.optString("name").ifBlank { "Grup Impor ${i + 1}" }
            val membersArr = o.optJSONArray("members") ?: JSONArray()
            val memberIds = mutableListOf<String>()
            for (m in 0 until membersArr.length()) {
                val mo = membersArr.optJSONObject(m) ?: continue
                val mu = mo.optString("uuid")
                val mp = mo.optString("providerId")
                val resolved = uuidToAccountId["$mp:$mu"] ?: uuidToAccountId[mu]
                if (resolved != null) memberIds += resolved
            }
            val skills = mutableListOf<SharedSkill>()
            val skillsArr = o.optJSONArray("sharedSkills") ?: JSONArray()
            for (s in 0 until skillsArr.length()) {
                val so = skillsArr.optJSONObject(s) ?: continue
                skills += SharedSkill(
                    id = so.optString("id").ifBlank { "sk-$s" },
                    name = so.optString("name").ifBlank { "Skill ${s + 1}" },
                    prompt = so.optString("content").ifBlank { so.optString("prompt") },
                    enabled = so.optBoolean("enabled", true),
                )
            }
            val msgs = mutableListOf<GroupMessage>()
            val msgsArr = o.optJSONArray("messages") ?: JSONArray()
            val startIdx = (msgsArr.length() - 40).coerceAtLeast(0)
            for (k in startIdx until msgsArr.length()) {
                val mo = msgsArr.optJSONObject(k) ?: continue
                val role = mo.optString("role", "assistant")
                val isUser = role == "user"
                val sender = if (isUser) "Anda" else mo.optString("senderName").ifBlank { "AI" }
                val providerStr = mo.optString("providerId")
                msgs += GroupMessage(
                    id = mo.optString("id").ifBlank { "m-$gid-$k" },
                    senderName = sender,
                    senderPlatform = if (isUser) null else mapPlatform(providerStr),
                    roleBadge = mo.optString("roleLabel").takeIf { it.isNotBlank() },
                    content = mo.optString("content"),
                    timeLabel = "Impor",
                )
            }
            val wfMode = when (o.optString("workflowMode").lowercase()) {
                "review", "sequential" -> WorkflowMode.SEQUENTIAL
                "a2a_relay", "relay" -> WorkflowMode.RELAY
                "commander" -> WorkflowMode.COMMANDER
                else -> WorkflowMode.PARALLEL
            }
            groups += GroupChat(
                id = gid,
                name = name,
                memberIds = memberIds.distinct().ifEmpty { accounts.take(3).map { it.id } },
                selectedTargetIds = emptyList(),
                workflowMode = wfMode,
                relayHops = o.optInt("maxRelayHops", 3).coerceIn(1, 15),
                commanderRounds = o.optInt("maxRelayHops", 2).coerceIn(1, 15),
                membersSeePeerReplies = o.optBoolean("crossMemberContext", true),
                allowRevisionLoop = o.optBoolean("allowRelayReturn", false),
                sharedContext = o.optString("sharedContext"),
                sharedSkills = skills,
                sharedFilesCount = 0,
                messages = msgs,
            )
        }

        val notes = mutableListOf<QuickNote>()
        val notesArr = root.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until notesArr.length()) {
            val o = notesArr.optJSONObject(i) ?: continue
            notes += QuickNote(
                id = o.optString("id").ifBlank { "n-${UUID.randomUUID().toString().take(6)}" },
                title = o.optString("title").ifBlank { "Catatan ${i + 1}" },
                preview = o.optString("content"),
                updatedAt = "Diimpor",
            )
        }

        val templates = mutableListOf<PromptTemplate>()
        val tplArr = root.optJSONArray("promptTemplates") ?: JSONArray()
        for (i in 0 until tplArr.length()) {
            val o = tplArr.optJSONObject(i) ?: continue
            val sc = o.optString("shortcut", "tpl").let { if (it.startsWith("/")) it else "/$it" }
            templates += PromptTemplate(
                id = o.optString("id").ifBlank { "tpl-${UUID.randomUUID().toString().take(6)}" },
                shortcut = sc,
                title = o.optString("title").ifBlank { sc },
                body = o.optString("content"),
            )
        }

        val customSites = mutableListOf<CustomSite>()
        val sitesArr = root.optJSONArray("customProviders") ?: JSONArray()
        for (i in 0 until sitesArr.length()) {
            val o = sitesArr.optJSONObject(i) ?: continue
            customSites += CustomSite(
                id = o.optString("id").ifBlank { "site-${UUID.randomUUID().toString().take(6)}" },
                name = o.optString("name").ifBlank { "Situs Kustom" },
                url = o.optString("entryUrl").ifBlank { "https://example.com" },
                description = o.optString("shortName").ifBlank { "Diimpor dari .maam" },
            )
        }

        val externalAgents = mutableListOf<ExternalAgent>()
        val extArr = root.optJSONArray("externalAgents") ?: JSONArray()
        for (i in 0 until extArr.length()) {
            val o = extArr.optJSONObject(i) ?: continue
            externalAgents += ExternalAgent(
                id = o.optString("id").ifBlank { "ext-${UUID.randomUUID().toString().take(6)}" },
                name = o.optString("name").ifBlank { "Agen Eksternal" },
                baseUrl = o.optString("baseUrl").ifBlank { o.optString("command") },
                modelId = o.optString("model").ifBlank { "default" },
                protocol = o.optString("kind").ifBlank { "OpenAI API" },
                apiKey = o.optString("apiKey", ""),
            )
        }

        return MaamImportResult(
            accounts = accounts,
            accountCookies = extractedCookies,
            groups = groups,
            notes = notes,
            templates = templates,
            customSites = customSites,
            externalAgents = externalAgents,
            proxyPools = proxyPools,
            cookieAccountCount = extractedCookies.size.coerceAtLeast(cookieAccountCount),
            sourcePlatform = sourcePlatform,
        )
    }

    private fun buildPayloadJson(
        state: DiehaoUiState,
        nowMs: Long,
        cookieProvider: (AiAccount) -> List<StoredCookieEntry>,
    ): JSONObject {
        val accountsArr = JSONArray()
        val cookiesObj = JSONObject()
        state.accounts.forEach { acc ->
            val rawUuid = acc.id.removePrefix("imp-")
            val provId = acc.platform.name.lowercase()
            accountsArr.put(
                JSONObject().apply {
                    put("providerId", provId)
                    put("uuid", rawUuid)
                    put("alias", acc.name)
                    put("groupName", acc.groupTag)
                    put("createdAtMs", nowMs)
                    if (acc.proxyLabel != null) put("proxyUrl", acc.proxyLabel)
                    if (acc.emailHint != null) put("accountEmail", acc.emailHint)
                    put("timezone", acc.timezone)
                    put("quotaPercent", acc.quotaPercent)
                    put("quotaText", acc.resetHint)
                    put("lightweightChat", acc.lightweightMode)
                },
            )
            val entries = cookieProvider(acc)
            if (entries.isNotEmpty()) {
                val cArr = JSONArray()
                entries.forEach { e ->
                    cArr.put(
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
                cookiesObj.put("$provId:$rawUuid", cArr)
            }
        }

        val groupsArr = JSONArray()
        state.groups.forEach { g ->
            val members = JSONArray()
            g.memberIds.forEach { mid ->
                val acc = state.accounts.find { it.id == mid }
                if (acc != null) {
                    members.put(
                        JSONObject().apply {
                            put("providerId", acc.platform.name.lowercase())
                            put("uuid", acc.id.removePrefix("imp-"))
                        },
                    )
                }
            }
            val skills = JSONArray()
            g.sharedSkills.forEach { sk ->
                skills.put(
                    JSONObject().apply {
                        put("id", sk.id)
                        put("name", sk.name)
                        put("content", sk.prompt)
                        put("enabled", sk.enabled)
                    },
                )
            }
            val msgs = JSONArray()
            g.messages.forEach { m ->
                msgs.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("role", if (m.senderPlatform == null && m.senderName == "Anda") "user" else "assistant")
                        put("senderName", m.senderName)
                        if (m.senderPlatform != null) put("providerId", m.senderPlatform.name.lowercase())
                        put("content", m.content)
                        put("createdAtMs", nowMs)
                    },
                )
            }
            groupsArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("members", members)
                    put("createdAtMs", nowMs)
                    put("messages", msgs)
                    put("sharedContext", g.sharedContext)
                    put("sharedSkills", skills)
                    put(
                        "workflowMode",
                        when (g.workflowMode) {
                            WorkflowMode.PARALLEL -> "parallel"
                            WorkflowMode.SEQUENTIAL -> "review"
                            WorkflowMode.RELAY -> "a2a_relay"
                            WorkflowMode.COMMANDER -> "commander"
                        },
                    )
                    put("maxRelayHops", g.relayHops)
                    put("crossMemberContext", g.membersSeePeerReplies)
                    put("allowRelayReturn", g.allowRevisionLoop)
                },
            )
        }

        val notesArr = JSONArray()
        state.notes.forEach { n ->
            notesArr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.preview)
                    put("createdAtMs", nowMs)
                    put("updatedAtMs", nowMs)
                },
            )
        }

        val tplArr = JSONArray()
        state.templates.forEach { t ->
            tplArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("shortcut", t.shortcut.removePrefix("/"))
                    put("title", t.title)
                    put("content", t.body)
                },
            )
        }

        val sitesArr = JSONArray()
        state.customSites.forEach { s ->
            sitesArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("shortName", s.description)
                    put("entryUrl", s.url)
                    put("createdAtMs", nowMs)
                },
            )
        }

        val extArr = JSONArray()
        state.externalAgents.forEach { a ->
            extArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("kind", "openaiApi")
                    put("name", a.name)
                    put("baseUrl", a.baseUrl)
                    put("model", a.modelId)
                    if (a.apiKey.isNotBlank()) put("apiKey", a.apiKey)
                    put("createdAtMs", nowMs)
                },
            )
        }

        val poolsArr = JSONArray()
        state.proxyPools.forEach { p ->
            poolsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("proxies", JSONArray(p.endpoints))
                    put("timezone", p.regionSummary)
                    put("dynamicRotating", p.rotating)
                    put("updatedAtMs", nowMs)
                },
            )
        }

        return JSONObject().apply {
            put("schemaVersion", 1)
            put("exportedAtMs", nowMs)
            put("sourcePlatform", "android-muse-r")
            put("accounts", accountsArr)
            put("accountCookies", cookiesObj)
            put("groupChats", groupsArr)
            put("externalAgents", extArr)
            put("cueDirectChats", JSONArray())
            put("customProviders", sitesArr)
            put("promptTemplates", tplArr)
            put("notes", notesArr)
            put("proxyPools", poolsArr)
        }
    }

    private fun mapPlatform(raw: String): AiPlatform = when (raw.trim().lowercase()) {
        "muse" -> AiPlatform.MUSE
        "hark" -> AiPlatform.HARK
        "cue" -> AiPlatform.CUE
        "gemini" -> AiPlatform.GEMINI
        "xiaodou" -> AiPlatform.XIAODOU
        "dot" -> AiPlatform.DOT
        "chatgpt", "openai" -> AiPlatform.CHATGPT
        else -> AiPlatform.MUSE
    }
}
