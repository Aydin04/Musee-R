package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.DiehaoUiState
import com.example.model.SettingsCategory
import com.example.model.SettingsState
import com.example.ui.theme.ToneColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeableSettingsScreen(
    state: DiehaoUiState,
    initialCategory: SettingsCategory?,
    onUpdateSettings: ((SettingsState) -> SettingsState) -> Unit,
    onRunBroadcast: (String, (String) -> Unit) -> Unit,
    onTestUpstreamProxy: () -> Unit,
    onClose: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val categories = SettingsCategory.entries
    var showingHub by remember(initialCategory) { mutableStateOf(initialCategory == null) }
    val initialIndex = initialCategory?.ordinal ?: 0
    val pagerState = rememberPagerState(initialPage = initialIndex) { categories.size }
    val scope = rememberCoroutineScope()
    val tabRowState = rememberLazyListState()

    LaunchedEffect(pagerState.currentPage, showingHub) {
        if (!showingHub) {
            tabRowState.animateScrollToItem(pagerState.currentPage)
        }
    }

    BackHandler {
        if (!showingHub) {
            showingHub = true
        } else {
            onClose()
        }
    }

    val settings = state.settings
    val currentCategory = categories[pagerState.currentPage]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Sticky Top Header
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            if (!showingHub) showingHub = true else onClose()
                        },
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (showingHub) "Tutup pengaturan" else "Kembali ke daftar kategori",
                        )
                    }

                    Text(
                        text = if (showingHub) "Pengaturan" else currentCategory.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )

                    if (!showingHub) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${categories.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                // Synced scrollable pill bar when inside swipeable pages
                if (!showingHub) {
                    LazyRow(
                        state = tabRowState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(categories) { idx, cat ->
                            FilterChip(
                                selected = pagerState.currentPage == idx,
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                },
                                label = { Text(cat.shortTitle) },
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (showingHub) {
            // Grouped Category Hub
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    SettingsHubGroup(title = "UMUM & TAMPILAN") {
                        MeMenuRow(
                            icon = Icons.Default.Tune,
                            tone = ToneColors.Blue,
                            title = SettingsCategory.GENERAL.title,
                            subtitle = "${settings.languageLabel} · Interval ${settings.keepAliveIntervalMin} mnt",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.GENERAL.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_general"),
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 66.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MeMenuRow(
                            icon = Icons.Default.Palette,
                            tone = ToneColors.Purple,
                            title = SettingsCategory.APPEARANCE.title,
                            subtitle = "${settings.themeMode.label} · Skala ${(settings.fontScale * 100).roundToInt()}%",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.APPEARANCE.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_appearance"),
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 66.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MeMenuRow(
                            icon = Icons.Default.Notifications,
                            tone = ToneColors.Amber,
                            title = SettingsCategory.NOTIFICATIONS.title,
                            subtitle = if (settings.notificationsEnabled) "Aktif · Nada ${settings.soundPreset}" else "Mode senyap",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.NOTIFICATIONS.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_notifications"),
                        )
                    }
                }

                item {
                    SettingsHubGroup(title = "OTOMASI, BROADCAST & JARINGAN") {
                        MeMenuRow(
                            icon = Icons.Default.AutoFixHigh,
                            tone = ToneColors.Emerald,
                            title = SettingsCategory.AUTOMATION.title,
                            subtitle = if (settings.protocolDirectMode) "Protokol Direct aktif" else "Mode WebView",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.AUTOMATION.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_automation"),
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 66.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MeMenuRow(
                            icon = Icons.Default.Campaign,
                            tone = ToneColors.Cyan,
                            title = SettingsCategory.BROADCAST.title,
                            subtitle = "${state.accounts.size} akun siap untuk kirim serentak",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.BROADCAST.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_broadcast"),
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 66.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        MeMenuRow(
                            icon = Icons.Default.Router,
                            tone = ToneColors.Slate,
                            title = SettingsCategory.NETWORK.title,
                            subtitle = "Keystore AES-256 · Proxy & Log Diagnostik",
                            onClick = {
                                showingHub = false
                                scope.launch { pagerState.scrollToPage(SettingsCategory.NETWORK.ordinal) }
                            },
                            modifier = Modifier.testTag("settings_hub_network"),
                        )
                    }
                }

                item {
                    Text(
                        text = "Tip: Buka kategori mana saja, lalu geser layar ke kiri atau kanan untuk berpindah halaman pengaturan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            // Horizontally Swipeable HorizontalPager across all 6 settings pages!
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("settings_horizontal_pager"),
            ) { page ->
                val cat = categories[page]
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (cat) {
                        SettingsCategory.GENERAL -> {
                            item {
                                SettingsCardSection(title = "Bahasa & Identitas") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Bahasa Indonesia", "English", "中文").forEach { lang ->
                                            FilterChip(
                                                selected = settings.languageLabel == lang,
                                                onClick = { onUpdateSettings { it.copy(languageLabel = lang) } },
                                                label = { Text(lang) },
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                SettingsCardSection(title = "Interval Cek Kuota & Keep-Alive") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(5, 15, 30, 0).forEach { mins ->
                                            FilterChip(
                                                selected = settings.keepAliveIntervalMin == mins,
                                                onClick = { onUpdateSettings { it.copy(keepAliveIntervalMin = mins) } },
                                                label = { Text(if (mins == 0) "Manual" else "${mins}m") },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsCategory.APPEARANCE -> {
                            item {
                                SettingsCardSection(title = "Tema Aplikasi") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppThemeMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = settings.themeMode == mode,
                                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                                label = { Text(mode.label) },
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Warna Dinamis Material You",
                                    subtitle = "Ikuti palet wallpaper perangkat Android 12+",
                                    checked = settings.dynamicColors,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicColors = v) } },
                                )
                            }
                            item {
                                SettingsCardSection(title = "Skala Font & UI (${(settings.fontScale * 100).roundToInt()}%)") {
                                    Slider(
                                        value = settings.fontScale,
                                        onValueChange = { v -> onUpdateSettings { it.copy(fontScale = v) } },
                                        valueRange = 0.85f..1.20f,
                                        steps = 6,
                                    )
                                }
                            }
                        }

                        SettingsCategory.NOTIFICATIONS -> {
                            item {
                                SettingsToggleCard(
                                    title = "Notifikasi Balasan AI",
                                    subtitle = "Tampilkan notifikasi saat balasan grup atau chat langsung selesai",
                                    checked = settings.notificationsEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(notificationsEnabled = v) } },
                                )
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Suara Notifikasi",
                                    subtitle = "Putar efek suara ringan saat menerima jawaban",
                                    checked = settings.soundEnabled,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(soundEnabled = v) } },
                                )
                            }
                            item {
                                SettingsCardSection(title = "Pilih Nada Notifikasi") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Crystal", "Pop", "Marimba", "Piano").forEach { preset ->
                                            FilterChip(
                                                selected = settings.soundPreset == preset,
                                                onClick = {
                                                    onUpdateSettings { it.copy(soundPreset = preset) }
                                                    onNotify("Nada dipilih: $preset")
                                                },
                                                label = { Text(preset) },
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Hanya saat di latar belakang",
                                    subtitle = "Hindari notifikasi saat obrolan yang sama sedang dibuka",
                                    checked = settings.onlyNotifyBackground,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(onlyNotifyBackground = v) } },
                                )
                            }
                        }

                        SettingsCategory.AUTOMATION -> {
                            item {
                                SettingsToggleCard(
                                    title = "Akselerasi Protokol Direct",
                                    subtitle = "Hemat RAM dengan jalur protokol ringan, otomatis fallback ke WebView jika gagal",
                                    checked = settings.protocolDirectMode,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(protocolDirectMode = v) } },
                                )
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Auto-Approve Permintaan Tool Aman",
                                    subtitle = "Tetap memblokir aksi berisiko tinggi seperti hapus akun atau pembayaran",
                                    checked = settings.autoApproveTools,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoApproveTools = v) } },
                                )
                            }
                            item {
                                SettingsToggleCard(
                                    title = "1 Sesi Aktif per Proxy",
                                    subtitle = "Mencegah rate-limit saat beberapa akun berbagi IP yang sama",
                                    checked = settings.singleSessionPerProxy,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(singleSessionPerProxy = v) } },
                                )
                            }
                        }

                        SettingsCategory.BROADCAST -> {
                            item {
                                SettingsCardSection(title = "Broadcast HTTP ke Agen API") {
                                    var prompt by remember { mutableStateOf("") }
                                    var isSending by remember { mutableStateOf(false) }
                                    var lastResult by remember { mutableStateOf<String?>(null) }
                                    val targetCount = state.externalAgents.size + if (state.localBrain.enabled) 1 else 0
                                    Text(
                                        text = if (targetCount > 0) {
                                            "Kirim satu pertanyaan lewat HTTP asli ke $targetCount agen OpenAI/Ollama aktif sekaligus. Hasil otomatis disimpan ke tab Artifacts."
                                        } else {
                                            "Belum ada Agen API / Local Brain aktif. Tambahkan di Saya → AI Tools → Agen API atau aktifkan Local Brain untuk broadcast HTTP."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = prompt,
                                        onValueChange = { prompt = it },
                                        placeholder = { Text("Tulis prompt broadcast...") },
                                        minLines = 3,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            if (prompt.isNotBlank() && !isSending) {
                                                isSending = true
                                                val p = prompt
                                                onRunBroadcast(p) { out ->
                                                    lastResult = out
                                                    isSending = false
                                                }
                                                prompt = ""
                                            }
                                        },
                                        enabled = prompt.isNotBlank() && !isSending,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (isSending) "Mengirim HTTP..." else "Kirim ke $targetCount Agen API")
                                    }
                                    if (!lastResult.isNullOrBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = lastResult.orEmpty().take(700),
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(12.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsCategory.NETWORK -> {
                            item {
                                SettingsToggleCard(
                                    title = "Enkripsi Legacy Cookie Vault (Keystore)",
                                    subtitle = "Enkripsi AES-256-GCM otomatis untuk cookie akun di perangkat ini",
                                    checked = settings.encryptLegacyCookies,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(encryptLegacyCookies = v) } },
                                )
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Peringatan Risiko Multi-Akun 1 IP",
                                    subtitle = "Beri tanda jika 4+ akun pada platform sama memakai IP keluar yang sama",
                                    checked = settings.sameIpWarning,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(sameIpWarning = v) } },
                                )
                            }
                            item {
                                SettingsToggleCard(
                                    title = "Rekam Log Diagnostik Protokol",
                                    subtitle = "Cookie dan token rahasia otomatis disensor saat ekspor",
                                    checked = settings.captureProtocolLogs,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(captureProtocolLogs = v) } },
                                )
                            }
                            item {
                                SettingsCardSection(title = "Proxy Upstream (Opsional)") {
                                    OutlinedTextField(
                                        value = settings.upstreamProxyUrl,
                                        onValueChange = { v -> onUpdateSettings { it.copy(upstreamProxyUrl = v) } },
                                        placeholder = { Text("socks5://127.0.0.1:7890 atau http://host:port") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = onTestUpstreamProxy,
                                        enabled = settings.upstreamProxyUrl.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Uji Koneksi TCP Proxy Upstream")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sticky Bottom Pager Dots + Save Button
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(categories.size) { idx ->
                            val active = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .animateContentSize()
                                    .height(7.dp)
                                    .width(if (active) 22.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                    )
                                    .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onNotify("Pengaturan tersimpan")
                            onClose()
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Selesai")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsCardSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
