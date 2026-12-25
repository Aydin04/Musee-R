package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CloudSyncConfig
import com.example.model.DiehaoUiState
import com.example.model.LocalBrainConfig
import com.example.model.SettingsCategory
import com.example.ui.theme.ToneColors

private enum class MeInfoSheet { NONE, QUOTA, SYNC, PROXIES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeScreen(
    state: DiehaoUiState,
    openSyncSheetSignal: Int = 0,
    onOpenMuseSpaces: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenSettings: (SettingsCategory?) -> Unit,
    onCycleTheme: () -> Unit,
    onAddProxyPool: (String, String, String, Boolean) -> Unit,
    onDeleteProxyPool: (String) -> Unit,
    onTestProxyPoolLatency: (String) -> Unit,
    onUpdateCloudSync: ((CloudSyncConfig) -> CloudSyncConfig) -> Unit,
    onImportMaam: (String, String, (Result<String>) -> Unit) -> Unit,
    onExportMaam: (String, (Result<String>) -> Unit) -> Unit,
    onTestWebDav: () -> Unit,
    onUploadWebDav: (String, () -> Unit) -> Unit,
    onDownloadWebDav: (String, () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
) {
    var activeSheet by remember { mutableStateOf(MeInfoSheet.NONE) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showThanksDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openSyncSheetSignal) {
        if (openSyncSheetSignal > 0) {
            activeSheet = MeInfoSheet.SYNC
        }
    }

    val avgQuota = remember(state.accounts) {
        if (state.accounts.isEmpty()) 0 else state.accounts.map { it.quotaPercent }.average().toInt()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Muse-R Profile Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.muser_brand_mark),
                        contentDescription = "Identitas Muse-R",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Muse-R Studio", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "v1.0 · ${state.accounts.size} akun · Keystore AES-256",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ApprovalBellButton(
                        count = state.pendingApprovalCount,
                        onClick = onOpenApprovals,
                        testTagName = "me_approvals_button",
                    )
                    IconButton(
                        onClick = onCycleTheme,
                        modifier = Modifier.testTag("me_theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DarkMode,
                            contentDescription = "Ganti tema",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // 2x2 Minimalist Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MeQuickTile(
                        icon = Icons.Default.CloudSync,
                        tone = ToneColors.Emerald,
                        title = "Backup .maam",
                        subtitle = if (state.lastBackupImportSummary != null) "Data asli terpulihkan" else "Impor & ekspor asli",
                        onClick = { activeSheet = MeInfoSheet.SYNC },
                        modifier = Modifier.weight(1f).testTag("me_sync_tile"),
                    )
                    MeQuickTile(
                        icon = Icons.Default.BarChart,
                        tone = ToneColors.Indigo,
                        title = "Dasbor Kuota",
                        subtitle = if (state.accounts.isEmpty()) "Belum ada akun" else "Rata-rata $avgQuota% lega",
                        onClick = { activeSheet = MeInfoSheet.QUOTA },
                        modifier = Modifier.weight(1f).testTag("me_quota_tile"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MeQuickTile(
                        icon = Icons.Default.Router,
                        tone = ToneColors.Purple,
                        title = "Proxy Pool",
                        subtitle = "${state.proxyPools.size} pool aktif",
                        onClick = { activeSheet = MeInfoSheet.PROXIES },
                        modifier = Modifier.weight(1f).testTag("me_proxy_tile"),
                    )
                    MeQuickTile(
                        icon = Icons.Default.Campaign,
                        tone = ToneColors.Amber,
                        title = "Broadcast",
                        subtitle = "${state.accounts.size} akun siap kirim",
                        onClick = { onOpenSettings(SettingsCategory.BROADCAST) },
                        modifier = Modifier.weight(1f).testTag("me_broadcast_tile"),
                    )
                }
            }
        }

        // Workspace & Settings Grouped Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    MeMenuRow(
                        icon = Icons.Default.Layers,
                        tone = ToneColors.Indigo,
                        title = "Muse Spaces",
                        subtitle = "${state.museSpaces.size} Space terdeteksi · Pilih akun & buka langsung",
                        onClick = onOpenMuseSpaces,
                        modifier = Modifier.testTag("me_muse_spaces_row"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MeMenuRow(
                        icon = Icons.Default.Workspaces,
                        tone = ToneColors.Cyan,
                        title = "AI Tools & Workspace",
                        subtitle = "Catatan (${state.notes.size}) · Template (${state.templates.size}) · Situs (${state.customSites.size}) · Agen (${state.externalAgents.size})",
                        onClick = onOpenWorkspace,
                        modifier = Modifier.testTag("me_workspace_row"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MeMenuRow(
                        icon = Icons.Default.Settings,
                        tone = ToneColors.Indigo,
                        title = "Pengaturan",
                        subtitle = "Dikelompokkan per kategori · Geser kanan/kiri",
                        onClick = { onOpenSettings(null) },
                        modifier = Modifier.testTag("me_settings_row"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MeMenuRow(
                        icon = Icons.Default.Security,
                        tone = ToneColors.Emerald,
                        title = "Keamanan Android Vault",
                        subtitle = if (state.settings.encryptLegacyCookies) "Enkripsi Keystore AES-256-GCM aktif" else "Standar",
                        onClick = { onOpenSettings(SettingsCategory.NETWORK) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MeMenuRow(
                        icon = Icons.Default.SystemUpdate,
                        tone = ToneColors.Slate,
                        title = "Periksa Pembaruan",
                        subtitle = "Muse-R v1.0 · Terbaru",
                        onClick = { showUpdateDialog = true },
                        modifier = Modifier.testTag("me_update_row"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    MeMenuRow(
                        icon = Icons.Default.Favorite,
                        tone = ToneColors.Rose,
                        title = "Tentang Muse-R",
                        subtitle = "Kompatibilitas .maam & komunitas open-source",
                        onClick = { showThanksDialog = true },
                        modifier = Modifier.testTag("me_thanks_row"),
                    )
                }
            }
        }
    }

    if (activeSheet != MeInfoSheet.NONE) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = MeInfoSheet.NONE },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeSheet) {
                    MeInfoSheet.QUOTA -> {
                        Text("Dasbor Kuota Multi-Platform (${state.accounts.size} Akun)", style = MaterialTheme.typography.titleMedium)
                        if (state.accounts.isEmpty()) {
                            Text(
                                text = "Belum ada akun tertaut. Tambahkan akun di Beranda untuk memantau sisa kuota secara otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        state.accounts.forEach { acc ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("${acc.name} (${acc.platform.displayName})", style = MaterialTheme.typography.bodyMedium)
                                    Text("${acc.quotaPercent}%", style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(
                                    progress = { acc.quotaPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = acc.platform.accent,
                                )
                            }
                        }
                    }

                    MeInfoSheet.SYNC -> CloudSyncSheetContent(
                        config = state.cloudSync,
                        lastBackupImportSummary = state.lastBackupImportSummary,
                        onUpdateConfig = onUpdateCloudSync,
                        onImportMaam = onImportMaam,
                        onExportMaam = onExportMaam,
                        onTestWebDav = onTestWebDav,
                        onUploadWebDav = onUploadWebDav,
                        onDownloadWebDav = onDownloadWebDav,
                        onNotify = onNotify,
                    )

                    MeInfoSheet.PROXIES -> ProxyPoolSheetContent(
                        pools = state.proxyPools,
                        onAddPool = onAddProxyPool,
                        onDeletePool = onDeleteProxyPool,
                        onTestLatency = onTestProxyPoolLatency,
                    )

                    MeInfoSheet.NONE -> Unit
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    if (showUpdateDialog) {
        UpdateCheckDialog(onDismiss = { showUpdateDialog = false })
    }
    if (showThanksDialog) {
        SpecialThanksDialog(onDismiss = { showThanksDialog = false })
    }
}

@Composable
fun WorkspaceSubScreen(
    state: DiehaoUiState,
    onBack: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddTemplate: (String, String, String) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onAddCustomSite: (String, String, String) -> Unit,
    onDeleteCustomSite: (String) -> Unit,
    onAddExternalAgent: (String, String, String, String, String) -> Unit,
    onDeleteExternalAgent: (String) -> Unit,
    onTestExternalAgent: (String) -> Unit,
    onUpdateLocalBrain: ((LocalBrainConfig) -> LocalBrainConfig) -> Unit,
    onTestLocalBrain: () -> Unit,
) {
    BackHandler { onBack() }
    var activeTool by remember { mutableStateOf(WorkspaceToolSheet.NONE) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("workspace_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Saya")
                }
                Text("AI Tools & Workspace", style = MaterialTheme.typography.titleMedium)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = "KONTEN & PROMPT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column {
                        MeMenuRow(
                            icon = Icons.Default.Description,
                            tone = ToneColors.Blue,
                            title = "Buku Catatan",
                            subtitle = "${state.notes.size} catatan siap tambah, edit & sisipkan",
                            onClick = { activeTool = WorkspaceToolSheet.NOTES },
                            modifier = Modifier.testTag("workspace_notes_row"),
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        MeMenuRow(
                            icon = Icons.Default.AutoAwesome,
                            tone = ToneColors.Purple,
                            title = "Template Prompt",
                            subtitle = "${state.templates.size} shortcut perintah (${state.templates.take(3).joinToString(", ") { it.shortcut }})",
                            onClick = { activeTool = WorkspaceToolSheet.TEMPLATES },
                            modifier = Modifier.testTag("workspace_templates_row"),
                        )
                    }
                }
            }

            item {
                Text(
                    text = "MODEL & EKSTENSI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column {
                        MeMenuRow(
                            icon = Icons.Default.Language,
                            tone = ToneColors.Cyan,
                            title = "Situs AI Kustom",
                            subtitle = "${state.customSites.size} situs HTTPS terisolasi",
                            onClick = { activeTool = WorkspaceToolSheet.CUSTOM_SITES },
                            modifier = Modifier.testTag("workspace_sites_row"),
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        MeMenuRow(
                            icon = Icons.Default.Terminal,
                            tone = ToneColors.Emerald,
                            title = "Agen API / CLI",
                            subtitle = "${state.externalAgents.size} agen OpenAI / Ollama / CLI terhubung",
                            onClick = { activeTool = WorkspaceToolSheet.EXTERNAL_AGENTS },
                            modifier = Modifier.testTag("workspace_agents_row"),
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        MeMenuRow(
                            icon = Icons.Default.Hub,
                            tone = ToneColors.Amber,
                            title = "Knowledge & Local Brain",
                            subtitle = if (state.localBrain.enabled) "Aktif · ${state.localBrain.providerLabel}" else "Nonaktif",
                            onClick = { activeTool = WorkspaceToolSheet.LOCAL_BRAIN },
                            modifier = Modifier.testTag("workspace_brain_row"),
                        )
                    }
                }
            }
        }
    }

    WorkspaceToolModalSheet(
        tool = activeTool,
        state = state,
        onDismiss = { activeTool = WorkspaceToolSheet.NONE },
        onAddNote = onAddNote,
        onDeleteNote = onDeleteNote,
        onAddTemplate = onAddTemplate,
        onDeleteTemplate = onDeleteTemplate,
        onAddCustomSite = onAddCustomSite,
        onDeleteCustomSite = onDeleteCustomSite,
        onAddExternalAgent = onAddExternalAgent,
        onDeleteExternalAgent = onDeleteExternalAgent,
        onTestExternalAgent = onTestExternalAgent,
        onUpdateLocalBrain = onUpdateLocalBrain,
        onTestLocalBrain = onTestLocalBrain,
    )
}

@Composable
private fun MeQuickTile(
    icon: ImageVector,
    tone: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tone.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun MeMenuRow(
    icon: ImageVector,
    tone: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(tone.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
