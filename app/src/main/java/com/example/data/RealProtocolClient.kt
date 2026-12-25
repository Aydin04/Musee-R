package com.example.data

import android.util.Base64
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.ExternalAgent
import com.example.model.ProxyPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets

sealed interface LiveAuthResult {
    data class Authenticated(
        val quotaRemainingPercent: Int?,
        val resetHint: String?,
        val emailHint: String?,
        val detailMessage: String,
    ) : LiveAuthResult

    data class NeedsLogin(val reason: String) : LiveAuthResult
    data class NeedsTakeOver(val reason: String) : LiveAuthResult
    data class NetworkError(val reason: String) : LiveAuthResult
}

sealed interface LiveChatReply {
    data class Success(val text: String, val modelLabel: String) : LiveChatReply
    data class NeedsTakeOver(val reason: String) : LiveChatReply
    data class Error(val reason: String) : LiveChatReply
}

data class ProxyNodeProbeResult(
    val endpoint: String,
    val reachable: Boolean,
    val latencyMs: Int,
    val detail: String,
)

data class ProxyPoolProbeResult(
    val totalCount: Int,
    val healthyCount: Int,
    val averageLatencyMs: Int,
    val summary: String,
)

data class EndpointProbeResult(
    val ok: Boolean,
    val latencyMs: Int,
    val statusCode: Int?,
    val detail: String,
)

/**
 * Direct HTTP Protocol Client mirroring the real provider endpoints from `src-tauri/src/`:
 * - Muse: `POST https://muse.ai/api/auth/check` + Next.js Server Action subscription/quota fetch
 * - Hark: `GET https://app.hark.com/api/auth/get-session` + `GET https://app.hark.com/api/billing/summary`
 * - Cue / Manus: `cue_session_id` / `session_id` token extraction + `https://api.manus.im` verification
 * - External OpenAI-Compatible Agents: `POST {baseUrl}/chat/completions`
 */
object RealProtocolClient {
    private const val MUSE_ORIGIN = "https://muse.ai"
    private const val DEFAULT_MUSE_SUB_ACTION_ID = "40e0249eeae158685b6a8d0c3b203f53dd4f2c7d63"
    private const val HARK_API_BASE = "https://app.hark.com/api"
    private const val CUE_API_ORIGIN = "https://api.manus.im"
    private const val CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"

    private data class HttpResp(
        val code: Int,
        val body: String,
    )

    suspend fun verifyAccountLive(
        account: AiAccount,
        cookieHeader: String,
        proxySpec: String? = null,
    ): LiveAuthResult = withContext(Dispatchers.IO) {
        if (cookieHeader.isBlank()) {
            return@withContext LiveAuthResult.NeedsLogin("Belum ada sesi login. Ketuk akun untuk login di WebView.")
        }
        when (account.platform) {
            AiPlatform.MUSE -> verifyMuseLive(cookieHeader, proxySpec)
            AiPlatform.HARK -> verifyHarkLive(cookieHeader, proxySpec)
            AiPlatform.CUE -> verifyCueLive(cookieHeader, proxySpec)
            else -> LiveAuthResult.Authenticated(
                quotaRemainingPercent = account.quotaPercent,
                resetHint = "Sesi WebView tersimpan",
                emailHint = account.emailHint,
                detailMessage = "Cookie ${account.platform.displayName} siap dipakai di WebView terisolasi.",
            )
        }
    }

    // ---- MUSE (mirrors src-tauri/src/protocol_muse.rs) ----

    private fun verifyMuseLive(cookieHeader: String, proxySpec: String?): LiveAuthResult {
        val headers = museHeaders(cookieHeader)
        val resp = runCatching {
            httpRequest(
                method = "POST",
                urlStr = "$MUSE_ORIGIN/api/auth/check",
                headers = headers + ("Content-Type" to "application/json"),
                body = "{}",
                proxySpec = proxySpec,
            )
        }.getOrElse { err ->
            return LiveAuthResult.NetworkError("Gagal menghubungi muse.ai: ${err.message ?: "koneksi terputus"}")
        }

        if (resp.code == 401) {
            return LiveAuthResult.NeedsLogin("Sesi Muse kedaluwarsa (401). Silakan login ulang di WebView.")
        }
        if (resp.code == 403) {
            val low = resp.body.trimStart().lowercase()
            val isWaf = low.startsWith("<") || "cloudflare" in low || "just a moment" in low
            return if (isWaf) {
                LiveAuthResult.NeedsTakeOver("Muse meminta verifikasi keamanan/Cloudflare (403). Ambil alih di WebView.")
            } else {
                LiveAuthResult.NeedsLogin("Sesi Muse ditolak (403). Login ulang di WebView.")
            }
        }

        val authJson = runCatching { JSONObject(resp.body) }.getOrNull()
        val isOk = authJson?.optBoolean("ok", false) == true
        if (!isOk) {
            return LiveAuthResult.NeedsLogin("Akun Muse belum terautentikasi.")
        }

        // Fetch live Muse quota via exact Next.js Server Action from protocol_muse.rs
        val quotaParsed = fetchMuseQuota(cookieHeader, proxySpec)
        return LiveAuthResult.Authenticated(
            quotaRemainingPercent = quotaParsed?.first,
            resetHint = quotaParsed?.second ?: "Terhubung · Muse Web",
            emailHint = authJson?.optString("email")?.takeIf { it.isNotBlank() },
            detailMessage = if (quotaParsed?.first != null) {
                "Sesi Muse aktif · Sisa kuota ${quotaParsed.first}%"
            } else {
                "Sesi Muse terverifikasi aktif"
            },
        )
    }

    private fun fetchMuseQuota(cookieHeader: String, proxySpec: String?): Pair<Int?, String?>? {
        val actionHeaders = museHeaders(cookieHeader) + mapOf(
            "Accept" to "text/x-component",
            "Content-Type" to "text/plain;charset=UTF-8",
            "next-action" to DEFAULT_MUSE_SUB_ACTION_ID,
        )
        val resp = runCatching {
            httpRequest(
                method = "POST",
                urlStr = "$MUSE_ORIGIN/",
                headers = actionHeaders,
                body = "[{\"includeAgreement\":true}]",
                proxySpec = proxySpec,
                timeoutMs = 12_000,
            )
        }.getOrNull() ?: return null

        if (resp.code !in 200..299) return null
        return parseMuseQuotaPayload(resp.body)
    }

    private fun parseMuseQuotaPayload(rawBody: String): Pair<Int?, String?>? {
        // Next.js flight stream embeds JSON objects on lines prefixed with index:JSON
        for (line in rawBody.lineSequence()) {
            val jsonStart = line.indexOf('{')
            if (jsonStart < 0) continue
            val candidate = runCatching { JSONObject(line.substring(jsonStart)) }.getOrNull() ?: continue
            val sub = candidate.optJSONObject("subscription") ?: candidate
            val usage = sub.optJSONObject("usage") ?: continue
            val stateStr = usage.optString("state")
            val pctUsed = when {
                usage.has("percentUsed") && !usage.isNull("percentUsed") -> usage.optDouble("percentUsed", Double.NaN)
                usage.has("percent_used") && !usage.isNull("percent_used") -> usage.optDouble("percent_used", Double.NaN)
                else -> Double.NaN
            }
            val remaining = when {
                stateStr.equals("UNLIMITED", ignoreCase = true) -> 100
                !pctUsed.isNaN() -> (100 - pctUsed.toInt()).coerceIn(0, 100)
                usage.optString("quotaStatus").equals("DEPLETED", ignoreCase = true) -> 0
                else -> null
            }
            val resetLabel = sub.optString("statusSubtitle")
                .ifBlank { sub.optString("usageRowFooter") }
                .ifBlank { sub.optString("usageRowValueLabel") }
                .takeIf { it.isNotBlank() }
            return remaining to resetLabel
        }
        return null
    }

    private fun museHeaders(cookieHeader: String): Map<String, String> = mapOf(
        "Cookie" to cookieHeader,
        "Origin" to MUSE_ORIGIN,
        "Referer" to "$MUSE_ORIGIN/",
        "Accept" to "application/json",
        "User-Agent" to CHROME_UA,
        "sec-fetch-site" to "same-origin",
        "sec-fetch-mode" to "cors",
        "sec-fetch-dest" to "empty",
    )

    // ---- HARK (mirrors src-tauri/src/protocol_hark.rs) ----

    private fun verifyHarkLive(cookieHeader: String, proxySpec: String?): LiveAuthResult {
        val headers = mapOf(
            "Cookie" to cookieHeader,
            "Origin" to "https://app.hark.com",
            "Referer" to "https://app.hark.com/",
            "Accept" to "application/json",
            "User-Agent" to CHROME_UA,
        )
        val resp = runCatching {
            httpRequest("GET", "$HARK_API_BASE/auth/get-session", headers, null, proxySpec)
        }.getOrElse { err ->
            return LiveAuthResult.NetworkError("Gagal menghubungi app.hark.com: ${err.message ?: "koneksi gagal"}")
        }

        if (resp.code == 401 || resp.code == 403) {
            return LiveAuthResult.NeedsLogin("Sesi Hark kedaluwarsa (${resp.code}). Login ulang di WebView.")
        }
        if (resp.code !in 200..299 || resp.body.trim() == "null" || resp.body.isBlank()) {
            return LiveAuthResult.NeedsLogin("Hark belum masuk.")
        }

        val obj = runCatching { JSONObject(resp.body) }.getOrNull()
        if (obj == null || (!obj.has("user") && !obj.has("session"))) {
            return LiveAuthResult.NeedsLogin("Sesi Hark tidak valid.")
        }
        val email = obj.optJSONObject("user")?.optString("email")?.takeIf { it.isNotBlank() }

        // Try live Hark billing summary for real remaining quota
        val quotaPair = runCatching {
            val bResp = httpRequest("GET", "$HARK_API_BASE/billing/summary", headers, null, proxySpec, 10_000)
            if (bResp.code in 200..299) {
                val bJson = JSONObject(bResp.body)
                val meters = bJson.optJSONObject("meters")?.optJSONObject("harkTokens")
                    ?: bJson.optJSONObject("harkTokens")
                    ?: bJson
                val lim = meters.optDouble("dailyLimit", Double.NaN)
                val used = meters.optDouble("dailyUsed", Double.NaN)
                if (!lim.isNaN() && lim > 0.0 && !used.isNaN()) {
                    val rem = ((1.0 - (used / lim)) * 100.0).toInt().coerceIn(0, 100)
                    rem to "Hark · Aktif"
                } else {
                    null
                }
            } else {
                null
            }
        }.getOrNull()

        return LiveAuthResult.Authenticated(
            quotaRemainingPercent = quotaPair?.first,
            resetHint = quotaPair?.second ?: "Terhubung · Hark",
            emailHint = email,
            detailMessage = "Sesi Hark terverifikasi aktif${email?.let { " ($it)" } ?: ""}",
        )
    }

    // ---- CUE / MANUS (mirrors src-tauri/src/protocol_cue.rs) ----

    private fun verifyCueLive(cookieHeader: String, proxySpec: String?): LiveAuthResult {
        val token = extractCookieValue(cookieHeader, "cue_session_id")
            ?: extractCookieValue(cookieHeader, "session_id")
            ?: return LiveAuthResult.NeedsLogin("Token cue_session_id belum ditemukan. Silakan login Cue di WebView.")

        val headers = mapOf(
            "Authorization" to "Bearer $token",
            "Cookie" to cookieHeader,
            "Origin" to "https://cue.im",
            "Referer" to "https://cue.im/",
            "Accept" to "application/json",
            "Content-Type" to "application/json",
            "User-Agent" to CHROME_UA,
        )
        val resp = runCatching {
            httpRequest(
                method = "POST",
                urlStr = "$CUE_API_ORIGIN/user.v1.UserService/GetCurrentUser",
                headers = headers,
                body = "{}",
                proxySpec = proxySpec,
            )
        }.getOrElse { err ->
            return LiveAuthResult.NetworkError("Gagal menghubungi api.manus.im: ${err.message ?: "koneksi gagal"}")
        }

        if (resp.code == 401 || resp.code == 403) {
            return LiveAuthResult.NeedsLogin("Sesi Cue/Manus kedaluwarsa (${resp.code}). Login ulang di WebView.")
        }
        val obj = runCatching { JSONObject(resp.body) }.getOrNull()
        val email = obj?.optJSONObject("user")?.optString("email")?.takeIf { it.isNotBlank() }
            ?: obj?.optString("email")?.takeIf { it.isNotBlank() }
        return if (resp.code in 200..299) {
            LiveAuthResult.Authenticated(
                quotaRemainingPercent = null,
                resetHint = "Terhubung · Cue",
                emailHint = email,
                detailMessage = "Sesi Cue/Manus aktif${email?.let { " ($it)" } ?: ""}",
            )
        } else {
            LiveAuthResult.NeedsTakeOver("Cue membutuhkan interaksi sesi di WebView (HTTP ${resp.code}).")
        }
    }

    // ---- REAL OPENAI-COMPATIBLE EXTERNAL AGENT / LOCAL BRAIN DISPATCH ----

    suspend fun sendOpenAiCompatibleChat(
        agent: ExternalAgent,
        systemPrompt: String,
        userPrompt: String,
        apiKey: String? = null,
        proxySpec: String? = null,
    ): LiveChatReply = withContext(Dispatchers.IO) {
        val cleanBase = agent.baseUrl.trim().trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
        if (!isAllowedHttpUrl(endpoint)) {
            return@withContext LiveChatReply.Error("URL endpoint tidak valid (hanya http/https).")
        }

        val messages = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val body = JSONObject().apply {
            put("model", agent.modelId.ifBlank { "gpt-4o-mini" })
            put("messages", messages)
            put("stream", false)
        }.toString()

        val headers = mutableMapOf(
            "Content-Type" to "application/json",
            "Accept" to "application/json",
            "User-Agent" to CHROME_UA,
        )
        if (!apiKey.isNullOrBlank()) {
            headers["Authorization"] = "Bearer ${apiKey.trim()}"
        }

        val resp = runCatching {
            httpRequest("POST", endpoint, headers, body, proxySpec, timeoutMs = 30_000)
        }.getOrElse { err ->
            return@withContext LiveChatReply.Error("Tidak dapat menghubungi ${agent.name}: ${err.message ?: "timeout"}")
        }

        if (resp.code !in 200..299) {
            return@withContext LiveChatReply.Error("${agent.name} mengembalikan HTTP ${resp.code}.")
        }
        val content = runCatching {
            val root = JSONObject(resp.body)
            val choices = root.optJSONArray("choices")
            choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")?.trim()
        }.getOrNull()

        if (content.isNullOrBlank()) {
            LiveChatReply.Error("Respons kosong dari ${agent.name}.")
        } else {
            LiveChatReply.Success(content, agent.modelId)
        }
    }

    // ---- REAL TCP PROXY & POOL PROBING ----

    fun isValidProxyUrl(raw: String): Boolean {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val allowed = scheme == "http" || scheme == "https" || scheme == "socks4" || scheme == "socks5" || scheme == "socks"
        return allowed && !uri.host.isNullOrBlank() && uri.port in 1..65535
    }

    suspend fun testProxyEndpoint(rawUrl: String, timeoutMs: Int = 5_000): ProxyNodeProbeResult = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        val uri = runCatching { URI(clean) }.getOrNull()
        val host = uri?.host
        val port = uri?.port ?: -1
        if (uri == null || host.isNullOrBlank() || port !in 1..65535 || !isValidProxyUrl(clean)) {
            return@withContext ProxyNodeProbeResult(
                endpoint = clean,
                reachable = false,
                latencyMs = -1,
                detail = "Format proxy tidak valid (gunakan http://host:port atau socks5://host:port)",
            )
        }
        val startNs = System.nanoTime()
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            ProxyNodeProbeResult(
                endpoint = clean,
                reachable = true,
                latencyMs = elapsedMs,
                detail = "Terhubung ($host:$port · ${elapsedMs}ms)",
            )
        }.getOrElse { err ->
            ProxyNodeProbeResult(
                endpoint = clean,
                reachable = false,
                latencyMs = -1,
                detail = "Gagal ke $host:$port (${err.message ?: "timeout/ditolak"})",
            )
        }
    }

    suspend fun testProxyPool(pool: ProxyPool): ProxyPoolProbeResult = withContext(Dispatchers.IO) {
        val endpoints = pool.endpoints.map { it.trim() }.filter { it.isNotEmpty() }
        if (endpoints.isEmpty()) {
            return@withContext ProxyPoolProbeResult(
                totalCount = 0,
                healthyCount = 0,
                averageLatencyMs = -1,
                summary = "Pool \"${pool.name}\" belum memiliki alamat server proxy (http:// atau socks5://).",
            )
        }
        val results = coroutineScope {
            endpoints.map { ep -> async { testProxyEndpoint(ep) } }.awaitAll()
        }
        val healthy = results.filter { it.reachable }
        val avgMs = if (healthy.isNotEmpty()) healthy.map { it.latencyMs }.average().toInt() else -1
        val summary = if (healthy.isNotEmpty()) {
            "Uji TCP asli ${pool.name}: ${healthy.size}/${results.size} aktif · rata-rata ${avgMs}ms"
        } else {
            val firstErr = results.firstOrNull()?.detail ?: "semua node tidak merespons"
            "Uji TCP asli ${pool.name}: 0/${results.size} aktif ($firstErr)"
        }
        ProxyPoolProbeResult(
            totalCount = results.size,
            healthyCount = healthy.size,
            averageLatencyMs = avgMs,
            summary = summary,
        )
    }

    // ---- REAL OPENAI-COMPATIBLE ENDPOINT PROBE (LOCAL BRAIN / EXTERNAL AGENTS) ----

    suspend fun testOpenAiEndpoint(
        baseUrl: String,
        apiKey: String? = null,
        proxySpec: String? = null,
    ): EndpointProbeResult = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (!isAllowedHttpUrl(cleanBase)) {
            return@withContext EndpointProbeResult(false, -1, null, "URL endpoint tidak valid (wajib http:// atau https://).")
        }
        val modelsUrl = if (cleanBase.endsWith("/models")) cleanBase else "$cleanBase/models"
        val headers = mutableMapOf(
            "Accept" to "application/json",
            "User-Agent" to CHROME_UA,
        )
        if (!apiKey.isNullOrBlank()) {
            headers["Authorization"] = "Bearer ${apiKey.trim()}"
        }
        val startNs = System.nanoTime()
        val resp = runCatching {
            httpRequest("GET", modelsUrl, headers, null, proxySpec, timeoutMs = 10_000)
        }.getOrElse { err ->
            return@withContext EndpointProbeResult(
                ok = false,
                latencyMs = -1,
                statusCode = null,
                detail = "Tidak bisa menjangkau server: ${err.message ?: "koneksi gagal"}",
            )
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        when {
            resp.code in 200..299 -> {
                val modelCount = runCatching { JSONObject(resp.body).optJSONArray("data")?.length() }.getOrNull()
                val modelInfo = if (modelCount != null) " · $modelCount model terdeteksi" else ""
                EndpointProbeResult(true, elapsedMs, resp.code, "Terhubung (HTTP ${resp.code} · ${elapsedMs}ms$modelInfo)")
            }
            resp.code == 401 || resp.code == 403 -> {
                EndpointProbeResult(false, elapsedMs, resp.code, "Server aktif (${elapsedMs}ms) tetapi API Key ditolak (HTTP ${resp.code}).")
            }
            else -> {
                EndpointProbeResult(false, elapsedMs, resp.code, "Server merespons HTTP ${resp.code} (${elapsedMs}ms).")
            }
        }
    }

    // ---- REAL WEBDAV HTTP SYNC (OPTIONS / PUT / GET) ----

    private fun buildWebDavTarget(baseUrl: String): String {
        val clean = baseUrl.trim().trimEnd('/')
        return if (clean.endsWith(".maam", ignoreCase = true)) clean else "$clean/muse-r-backup.maam"
    }

    private fun webDavHeaders(user: String, password: String): Map<String, String> {
        val headers = mutableMapOf("User-Agent" to CHROME_UA)
        if (user.isNotBlank() || password.isNotBlank()) {
            val rawCreds = "$user:$password".toByteArray(StandardCharsets.UTF_8)
            headers["Authorization"] = "Basic ${Base64.encodeToString(rawCreds, Base64.NO_WRAP)}"
        }
        return headers
    }

    suspend fun testWebDavConnection(
        baseUrl: String,
        user: String,
        password: String,
        proxySpec: String? = null,
    ): EndpointProbeResult = withContext(Dispatchers.IO) {
        val clean = baseUrl.trim()
        if (!isAllowedHttpUrl(clean)) {
            return@withContext EndpointProbeResult(false, -1, null, "URL WebDAV belum valid (harus diawali http:// atau https://).")
        }
        val startNs = System.nanoTime()
        val resp = runCatching {
            httpRequest("OPTIONS", clean, webDavHeaders(user, password), null, proxySpec, timeoutMs = 12_000)
        }.getOrElse { err ->
            return@withContext EndpointProbeResult(false, -1, null, "Gagal terhubung ke WebDAV: ${err.message ?: "koneksi gagal"}")
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        when {
            resp.code in 200..299 || resp.code == 207 -> {
                EndpointProbeResult(true, elapsedMs, resp.code, "WebDAV terhubung (HTTP ${resp.code} · ${elapsedMs}ms)")
            }
            resp.code == 401 || resp.code == 403 -> {
                EndpointProbeResult(false, elapsedMs, resp.code, "Autentikasi WebDAV ditolak (HTTP ${resp.code}). Periksa username & password.")
            }
            else -> {
                EndpointProbeResult(false, elapsedMs, resp.code, "Server WebDAV merespons HTTP ${resp.code} (${elapsedMs}ms).")
            }
        }
    }

    suspend fun uploadWebDavBackup(
        baseUrl: String,
        user: String,
        password: String,
        encryptedPayload: String,
        proxySpec: String? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavTarget(baseUrl)
            require(isAllowedHttpUrl(targetUrl)) { "URL WebDAV tidak valid." }
            val headers = webDavHeaders(user, password) + ("Content-Type" to "application/octet-stream")
            val resp = httpRequest("PUT", targetUrl, headers, encryptedPayload, proxySpec, timeoutMs = 25_000)
            if (resp.code !in 200..299) {
                error("Gagal unggah ke WebDAV (HTTP ${resp.code})")
            }
            resp.code
        }
    }

    suspend fun downloadWebDavBackup(
        baseUrl: String,
        user: String,
        password: String,
        proxySpec: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavTarget(baseUrl)
            require(isAllowedHttpUrl(targetUrl)) { "URL WebDAV tidak valid." }
            val resp = httpRequest("GET", targetUrl, webDavHeaders(user, password), null, proxySpec, timeoutMs = 25_000)
            if (resp.code == 404) {
                error("Berkas muse-r-backup.maam belum ditemukan di WebDAV (404).")
            }
            if (resp.code !in 200..299) {
                error("Gagal mengunduh dari WebDAV (HTTP ${resp.code})")
            }
            require(resp.body.isNotBlank()) { "Berkas backup di WebDAV kosong." }
            resp.body
        }
    }

    // ---- Helpers ----

    fun extractCookieValue(cookieHeader: String, targetName: String): String? {
        for (part in cookieHeader.split(';')) {
            val idx = part.indexOf('=')
            if (idx <= 0) continue
            val name = part.substring(0, idx).trim()
            if (name.equals(targetName, ignoreCase = true)) {
                val value = part.substring(idx + 1).trim().trim('"')
                if (value.isNotEmpty()) return value
            }
        }
        return null
    }

    fun isAllowedHttpUrl(raw: String): Boolean {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        return (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    }

    private fun parseJavaProxy(proxySpec: String?): Proxy? {
        val raw = proxySpec?.trim()?.takeIf { isValidProxyUrl(it) } ?: return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: return null
        val type = if (uri.scheme.startsWith("socks", ignoreCase = true)) Proxy.Type.SOCKS else Proxy.Type.HTTP
        return Proxy(type, InetSocketAddress(host, port))
    }

    private fun httpRequest(
        method: String,
        urlStr: String,
        headers: Map<String, String>,
        body: String?,
        proxySpec: String?,
        timeoutMs: Int = 15_000,
    ): HttpResp {
        require(isAllowedHttpUrl(urlStr)) { "Skema URL tidak diizinkan" }
        val url = URL(urlStr)
        val proxy = parseJavaProxy(proxySpec)
        val conn = (if (proxy != null) url.openConnection(proxy) else url.openConnection()) as HttpURLConnection
        return try {
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            HttpResp(code, text)
        } finally {
            conn.disconnect()
        }
    }
}
