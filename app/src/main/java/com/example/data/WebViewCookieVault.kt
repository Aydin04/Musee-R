package com.example.data

import android.webkit.CookieManager
import com.example.model.AiAccount
import com.example.model.AiPlatform
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Provides genuine per-account WebView cookie isolation on Android:
 * - Saves each account's live cookies encrypted via `LocalEncryptedStore`
 * - Before opening account B, snapshots account A's cookies, clears global `CookieManager`,
 *   and injects ONLY account B's cookies across its exact provider origins.
 * - Supports importing raw `Cookie:` headers, JSON cookie arrays, and `.maam` restored cookies.
 */
class WebViewCookieVault(
    private val store: LocalEncryptedStore,
) {
    private val cache = ConcurrentHashMap<String, StoredAccountCookies>()
    @Volatile
    private var activeWebAccountId: String? = null
    @Volatile
    private var activeWebPlatform: AiPlatform? = null

    init {
        cache.putAll(store.loadCookieMap())
    }

    fun getCookieHeader(accountId: String, platform: AiPlatform): String {
        return cache[accountId]?.buildCookieHeaderFor(platform).orEmpty()
    }

    fun getEntriesForExport(accountId: String, platform: AiPlatform): List<StoredCookieEntry> {
        val bundle = cache[accountId] ?: return emptyList()
        val byName = linkedMapOf<String, StoredCookieEntry>()
        bundle.entries.forEach { byName[it.name] = it }
        val defaultDomain = ".${platform.shortDomain}"
        bundle.originCookieHeaders.forEach { (origin, hdr) ->
            val dom = runCatching { android.net.Uri.parse(origin).host }.getOrNull()?.let { ".$it" } ?: defaultDomain
            hdr.split(";").forEach { token ->
                val idx = token.indexOf('=')
                if (idx > 0) {
                    val k = token.substring(0, idx).trim()
                    val v = token.substring(idx + 1).trim()
                    if (k.isNotEmpty() && k !in byName) {
                        byName[k] = StoredCookieEntry(name = k, value = v, domain = dom)
                    }
                }
            }
        }
        return byName.values.toList()
    }

    fun getCookieCount(accountId: String): Int = cache[accountId]?.totalCookieCount() ?: 0

    fun saveImportedEntries(accountId: String, platform: AiPlatform, entries: List<StoredCookieEntry>) {
        if (entries.isEmpty()) return
        val existing = cache[accountId]
        val merged = linkedMapOf<String, StoredCookieEntry>()
        existing?.entries?.forEach { merged[it.name] = it }
        entries.forEach { if (it.name.isNotBlank()) merged[it.name] = it }

        val headerStr = merged.values.joinToString("; ") { "${it.name}=${it.value}" }
        val originHeaders = (existing?.originCookieHeaders ?: emptyMap()).toMutableMap()
        platform.cookieOrigins.firstOrNull()?.let { primary ->
            if (headerStr.isNotBlank()) originHeaders[primary] = headerStr
        }

        cache[accountId] = StoredAccountCookies(
            originCookieHeaders = originHeaders,
            entries = merged.values.toList(),
            updatedAtMs = System.currentTimeMillis(),
        )
        persist()
    }

    fun importRawCookieString(accountId: String, platform: AiPlatform, raw: String): Int {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0
        val defaultDomain = ".${platform.shortDomain}"
        val parsed = mutableListOf<StoredCookieEntry>()

        // Support JSON array export (from browser extensions or .maam) or raw "k1=v1; k2=v2" header
        if (trimmed.startsWith("[")) {
            runCatching {
                val arr = org.json.JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    val value = o.optString("value")
                    if (name.isNotEmpty()) {
                        parsed += StoredCookieEntry(
                            name = name,
                            value = value,
                            domain = o.optString("domain").ifBlank { defaultDomain },
                            path = o.optString("path", "/"),
                            secure = o.optBoolean("secure", true),
                            httpOnly = o.optBoolean("httpOnly", false),
                        )
                    }
                }
            }
        }
        if (parsed.isEmpty()) {
            trimmed.removePrefix("Cookie:").removePrefix("cookie:").split(";").forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val name = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (name.isNotEmpty()) {
                        parsed += StoredCookieEntry(name = name, value = value, domain = defaultDomain)
                    }
                }
            }
        }
        if (parsed.isNotEmpty()) {
            saveImportedEntries(accountId, platform, parsed)
        }
        return parsed.size
    }

    fun clearAccountCookies(accountId: String) {
        cache.remove(accountId)
        if (activeWebAccountId == accountId) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
            activeWebAccountId = null
            activeWebPlatform = null
        }
        persist()
    }

    /**
     * Captures the currently live Android WebView cookies for `account` into its encrypted slot.
     * Returns the number of cookies captured.
     */
    fun captureLiveCookies(account: AiAccount): Int {
        return runCatching {
            val cm = CookieManager.getInstance()
            val capturedOrigins = mutableMapOf<String, String>()
            account.platform.cookieOrigins.forEach { origin ->
                val raw = cm.getCookie(origin)
                if (!raw.isNullOrBlank()) {
                    capturedOrigins[origin] = raw
                }
            }
            if (capturedOrigins.isEmpty()) return 0

            val existing = cache[account.id]
            val mergedOrigins = (existing?.originCookieHeaders ?: emptyMap()).toMutableMap()
            mergedOrigins.putAll(capturedOrigins)

            val updated = StoredAccountCookies(
                originCookieHeaders = mergedOrigins,
                entries = existing?.entries ?: emptyList(),
                updatedAtMs = System.currentTimeMillis(),
            )
            cache[account.id] = updated
            persist()
            updated.totalCookieCount()
        }.getOrDefault(0)
    }

    /**
     * Atomically swaps Android's process-wide WebView `CookieManager` to isolate `targetAccount`:
     * 1. Snapshots previously active account's cookies.
     * 2. Clears all cookies from `CookieManager`.
     * 3. Injects ONLY `targetAccount`'s encrypted cookies across its provider origins.
     */
    suspend fun activateAccountSession(targetAccount: AiAccount) {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return

        // Snapshot previous account if switching
        val prevId = activeWebAccountId
        val prevPlat = activeWebPlatform
        if (prevId != null && prevPlat != null && prevId != targetAccount.id) {
            runCatching {
                val snapOrigins = mutableMapOf<String, String>()
                prevPlat.cookieOrigins.forEach { origin ->
                    val raw = cm.getCookie(origin)
                    if (!raw.isNullOrBlank()) snapOrigins[origin] = raw
                }
                if (snapOrigins.isNotEmpty()) {
                    val old = cache[prevId]
                    val merged = (old?.originCookieHeaders ?: emptyMap()).toMutableMap().apply { putAll(snapOrigins) }
                    cache[prevId] = StoredAccountCookies(merged, old?.entries ?: emptyList(), System.currentTimeMillis())
                    persist()
                }
            }
        }

        // Clear global CookieManager cleanly before loading target account
        if (prevId != targetAccount.id) {
            suspendCancellableCoroutine<Unit> { cont ->
                cm.removeAllCookies {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
            cm.setAcceptCookie(true)

            val bundle = cache[targetAccount.id]
            if (bundle != null) {
                // Inject structured entries (e.g. restored from .maam backup!)
                bundle.entries.forEach { entry ->
                    val targetOrigin = if (entry.domain.isNotBlank()) {
                        "https://${entry.domain.trimStart('.')}"
                    } else {
                        targetAccount.platform.defaultUrl
                    }
                    val sb = StringBuilder("${entry.name}=${entry.value}; Path=${entry.path.ifBlank { "/" }}")
                    if (entry.domain.isNotBlank()) sb.append("; Domain=${entry.domain}")
                    if (entry.secure) sb.append("; Secure")
                    if (entry.httpOnly) sb.append("; HttpOnly")
                    cm.setCookie(targetOrigin, sb.toString())
                }
                // Inject live captured origin cookie headers
                bundle.originCookieHeaders.forEach { (origin, headerStr) ->
                    headerStr.split(";").forEach { pair ->
                        val clean = pair.trim()
                        if (clean.contains("=")) {
                            cm.setCookie(origin, "$clean; Path=/; Secure")
                        }
                    }
                }
            }
            cm.flush()
            activeWebAccountId = targetAccount.id
            activeWebPlatform = targetAccount.platform
        }
    }

    private fun persist() {
        store.saveCookieMap(cache.toMap())
    }
}
