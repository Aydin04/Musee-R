package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.RealProtocolClient
import com.example.data.StoredCookieEntry
import com.example.data.WebViewCookieVault
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.ui.components.MuseAvatarBox
import com.example.ui.theme.ToneColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import kotlin.coroutines.resume

private fun isRunningOnEmulator(): Boolean {
    val fp = Build.FINGERPRINT.lowercase()
    val model = Build.MODEL.lowercase()
    val hw = Build.HARDWARE.lowercase()
    val prod = Build.PRODUCT.lowercase()
    return fp.contains("generic") ||
        fp.contains("emulator") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        hw.contains("goldfish") ||
        hw.contains("ranchu") ||
        hw.contains("cutf") ||
        prod.contains("sdk") ||
        prod.contains("emulator")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AccountWebScreen(
    account: AiAccount,
    allAccounts: List<AiAccount>,
    cookieVault: WebViewCookieVault,
    resolvedProxyUrl: String? = null,
    targetUrl: String?,
    spaceTitle: String?,
    onBack: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onToggleMode: () -> Unit,
    onEditAccount: () -> Unit,
    onSessionCaptured: (Int) -> Unit,
    onSyncMuseSpaces: (List<Pair<String, String>>) -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler {
        val saved = cookieVault.captureLiveCookies(account)
        if (saved > 0) onSessionCaptured(saved)
        onBack()
    }
    val context = LocalContext.current
    val rawUrl = targetUrl ?: account.entryUrl
    val effectiveUrl = if (RealProtocolClient.isAllowedHttpUrl(rawUrl)) rawUrl else account.platform.defaultUrl
    var webInstanceKey by remember(account.id, effectiveUrl) { mutableIntStateOf(0) }
    var webViewRef by remember(account.id, effectiveUrl, webInstanceKey) { mutableStateOf<WebView?>(null) }
    var rendererCrashed by remember(account.id, effectiveUrl, webInstanceKey) { mutableStateOf(false) }
    var loadErrorMessage by remember(account.id, effectiveUrl, webInstanceKey) { mutableStateOf<String?>(null) }
    var pageProgress by remember(account.id, effectiveUrl, webInstanceKey) { mutableIntStateOf(0) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var switcherOpen by remember { mutableStateOf(false) }
    var showSplash by remember(account.id, effectiveUrl, webInstanceKey) { mutableStateOf(true) }
    var activeProxyApplied by remember(account.id, resolvedProxyUrl) { mutableStateOf(false) }

    // Swap isolated per-account cookies + apply real WebView proxy override BEFORE mounting WebView
    LaunchedEffect(account.id, effectiveUrl, resolvedProxyUrl, webInstanceKey) {
        cookieVault.activateAccountSession(account)
        activeProxyApplied = applyWebViewProxy(resolvedProxyUrl)
        delay(450)
        showSplash = false
    }

    val hostLabel = remember(effectiveUrl) {
        runCatching { Uri.parse(effectiveUrl).host }.getOrNull().orEmpty().ifBlank { account.platform.shortDomain }
    }
    val isolationTag = when {
        activeProxyApplied && resolvedProxyUrl != null -> "Proxy Aktif · ${account.proxyLabel ?: "Upstream"}"
        account.proxyLabel != null -> "Proxy · ${account.proxyLabel}"
        else -> "Container Terisolasi"
    }

    if (showSplash) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .testTag("webview_splash_overlay"),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(32.dp),
            ) {
                MuseAvatarBox(
                    label = account.name,
                    accent = account.platform.accent,
                    avatarUri = account.avatarUri,
                    size = 84.dp,
                    cornerRadius = 24.dp,
                )
                Text(
                    text = spaceTitle ?: account.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ToneColors.Emerald,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Membuka $hostLabel · $isolationTag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = account.platform.accent,
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = {
                        val saved = cookieVault.captureLiveCookies(account)
                        if (saved > 0) onSessionCaptured(saved)
                        onBack()
                    },
                    modifier = Modifier.testTag("webview_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }

                // Quick Account Switcher right in WebView top bar
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { switcherOpen = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MuseAvatarBox(
                            label = account.name,
                            accent = account.platform.accent,
                            avatarUri = account.avatarUri,
                            size = 30.dp,
                            cornerRadius = 9.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = spaceTitle ?: account.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Pindah akun",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "$hostLabel · $isolationTag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = switcherOpen,
                        onDismissRequest = { switcherOpen = false },
                    ) {
                        allAccounts.forEach { other ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${other.name} (${other.quotaPercent}%)",
                                        fontWeight = if (other.id == account.id) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    switcherOpen = false
                                    if (other.id != account.id) onSwitchAccount(other.id)
                                },
                            )
                        }
                    }
                }

                // Sync Muse Spaces directly from active Muse WebView DOM!
                if (account.platform == AiPlatform.MUSE) {
                    IconButton(
                        onClick = {
                            val wv = webViewRef
                            if (wv == null) {
                                onNotify("Buka halaman Muse Web terlebih dahulu untuk menarik Space")
                            } else {
                                val js = """
                                    (function(){
                                      var links = Array.from(document.querySelectorAll('a[href*="/spaces/"]'));
                                      var seen = {};
                                      var out = [];
                                      links.forEach(function(a){
                                        var href = a.href || a.getAttribute('href') || '';
                                        if (!href || seen[href]) return;
                                        seen[href] = true;
                                        out.push({ title: (a.innerText || a.textContent || '').trim(), url: href });
                                      });
                                      return JSON.stringify(out);
                                    })();
                                """.trimIndent()
                                wv.evaluateJavascript(js) { raw ->
                                    val pairs = runCatching {
                                        val unescaped = raw?.trim()?.removeSurrounding("\"")
                                            ?.replace("\\\"", "\"")
                                            ?.replace("\\\\", "\\")
                                            ?: "[]"
                                        val arr = JSONArray(unescaped)
                                        List(arr.length()) { idx ->
                                            val obj = arr.getJSONObject(idx)
                                            obj.optString("title") to obj.optString("url")
                                        }
                                    }.getOrDefault(emptyList())
                                    onSyncMuseSpaces(pairs)
                                }
                            }
                        },
                        modifier = Modifier.testTag("webview_sync_spaces_button"),
                    ) {
                        Icon(
                            Icons.Default.Sync,
                            contentDescription = "Sinkronkan Space dari halaman Muse",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (rendererCrashed || loadErrorMessage != null) {
                            rendererCrashed = false
                            loadErrorMessage = null
                            webInstanceKey++
                        } else {
                            webViewRef?.reload()
                        }
                        onNotify("Memuat ulang ${account.name}...")
                    },
                    modifier = Modifier.testTag("webview_reload_button"),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Muat ulang")
                }

                Box {
                    IconButton(
                        onClick = { moreMenuOpen = true },
                        modifier = Modifier.testTag("webview_more_button"),
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu lainnya")
                    }
                    DropdownMenu(
                        expanded = moreMenuOpen,
                        onDismissRequest = { moreMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Pengaturan Akun & Cookie") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                moreMenuOpen = false
                                onEditAccount()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Kembali ke Halaman Utama") },
                            onClick = {
                                moreMenuOpen = false
                                if (rendererCrashed || loadErrorMessage != null) {
                                    rendererCrashed = false
                                    loadErrorMessage = null
                                    webInstanceKey++
                                } else {
                                    webViewRef?.loadUrl(effectiveUrl)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Salin URL Saat Ini") },
                            onClick = {
                                moreMenuOpen = false
                                val url = webViewRef?.url ?: effectiveUrl
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("url", url))
                                onNotify("URL disalin ke clipboard")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Buka di Browser Sistem") },
                            onClick = {
                                moreMenuOpen = false
                                val url = webViewRef?.url ?: effectiveUrl
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                        )
                    }
                }
            }
        }
        if (pageProgress in 1..99 && !rendererCrashed && loadErrorMessage == null) {
            LinearProgressIndicator(
                progress = { pageProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = account.platform.accent,
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (rendererCrashed || loadErrorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MuseAvatarBox(
                            label = account.name,
                            accent = account.platform.accent,
                            avatarUri = account.avatarUri,
                            size = 56.dp,
                            cornerRadius = 16.dp,
                        )
                        Text(
                            text = if (rendererCrashed) "Proses WebView Perlu Dimuat Ulang" else "Halaman Belum Dapat Dimuat",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = loadErrorMessage
                                ?: "Sesi perenderan $hostLabel dihentikan oleh sistem. Ketuk muat ulang atau buka di browser sistem.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveUrl)))
                                    }
                                },
                            ) {
                                Text("Browser Sistem")
                            }
                            Button(
                                onClick = {
                                    rendererCrashed = false
                                    loadErrorMessage = null
                                    webInstanceKey++
                                },
                                modifier = Modifier.testTag("webview_recover_button"),
                            ) {
                                Text("Muat Ulang")
                            }
                        }
                    }
                }
            }
        } else {
            val useSoftwareLayer = remember { isRunningOnEmulator() }
            key(account.id, effectiveUrl, webInstanceKey) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            if (useSoftwareLayer) {
                                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                            }
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                mediaPlaybackRequiresUserGesture = true
                                javaScriptCanOpenWindowsAutomatically = false
                                setSupportMultipleWindows(false)
                                allowFileAccess = false
                                allowContentAccess = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    offscreenPreRaster = false
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val urlStr = request?.url?.toString() ?: return false
                                    val scheme = request.url?.scheme?.lowercase().orEmpty()
                                    // Capture Cue desktop OAuth callback token (mirrors protocol_cue.rs)
                                    if (scheme == "cue" || scheme == "cuedev") {
                                        val token = request.url.getQueryParameter("token")
                                            ?: request.url.getQueryParameter("cue_session_id")
                                            ?: request.url.getQueryParameter("session_id")
                                        if (!token.isNullOrBlank()) {
                                            cookieVault.saveImportedEntries(
                                                account.id,
                                                account.platform,
                                                listOf(
                                                    StoredCookieEntry(
                                                        name = "cue_session_id",
                                                        value = token,
                                                        domain = ".cue.im",
                                                    ),
                                                ),
                                            )
                                            onSessionCaptured(cookieVault.getCookieCount(account.id))
                                            onNotify("Sesi Cue berhasil ditangkap & disimpan terenkripsi!")
                                            view?.loadUrl("https://cue.im/")
                                        }
                                        return true
                                    }
                                    // Block non-http/https schemes inside WebView
                                    return scheme != "http" && scheme != "https"
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    pageProgress = 100
                                    val savedCount = cookieVault.captureLiveCookies(account)
                                    if (savedCount > 0) {
                                        onSessionCaptured(savedCount)
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        pageProgress = 100
                                        loadErrorMessage = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                            ?: "Koneksi ke $hostLabel gagal atau tidak tersedia."
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    rendererCrashed = true
                                    webViewRef = null
                                    (view?.parent as? ViewGroup)?.removeView(view)
                                    runCatching { view?.destroy() }
                                    return true
                                }
                            }
                            onResume()
                            loadUrl(effectiveUrl)
                            webViewRef = this
                        }
                    },
                    onRelease = { wv ->
                        cookieVault.captureLiveCookies(account)
                        if (webViewRef === wv) webViewRef = null
                        runCatching {
                            wv.stopLoading()
                            wv.onPause()
                            wv.webChromeClient = null
                            wv.webViewClient = WebViewClient()
                            (wv.parent as? ViewGroup)?.removeView(wv)
                            wv.removeAllViews()
                            wv.destroy()
                        }
                    },
                )
            }
        }
    }
}

private suspend fun applyWebViewProxy(proxyUrl: String?): Boolean {
    return runCatching {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            return false
        }
        val controller = ProxyController.getInstance()
        val executor = java.util.concurrent.Executor { it.run() }
        val validUrl = proxyUrl?.trim()?.takeIf { RealProtocolClient.isValidProxyUrl(it) }
        suspendCancellableCoroutine { cont ->
            if (validUrl != null) {
                val config = ProxyConfig.Builder()
                    .addProxyRule(validUrl)
                    .addDirect()
                    .build()
                controller.setProxyOverride(config, executor) {
                    if (cont.isActive) cont.resume(true)
                }
            } else {
                controller.clearProxyOverride(executor) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        }
    }.getOrDefault(false)
}

