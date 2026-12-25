package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.CloudSyncConfig
import com.example.model.CustomSite
import com.example.model.DiehaoUiState
import com.example.model.ExternalAgent
import com.example.model.LocalBrainConfig
import com.example.model.PromptTemplate
import com.example.model.ProxyPool
import com.example.model.QuickNote
import com.example.ui.theme.ToneColors

enum class WorkspaceToolSheet { NONE, NOTES, TEMPLATES, CUSTOM_SITES, EXTERNAL_AGENTS, LOCAL_BRAIN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceToolModalSheet(
    tool: WorkspaceToolSheet,
    state: DiehaoUiState,
    onDismiss: () -> Unit,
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
    if (tool == WorkspaceToolSheet.NONE) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            when (tool) {
                WorkspaceToolSheet.NOTES -> NotesCrudContent(
                    notes = state.notes,
                    onAdd = onAddNote,
                    onDelete = onDeleteNote,
                )

                WorkspaceToolSheet.TEMPLATES -> TemplatesCrudContent(
                    templates = state.templates,
                    onAdd = onAddTemplate,
                    onDelete = onDeleteTemplate,
                )

                WorkspaceToolSheet.CUSTOM_SITES -> CustomSitesCrudContent(
                    sites = state.customSites,
                    onAdd = onAddCustomSite,
                    onDelete = onDeleteCustomSite,
                )

                WorkspaceToolSheet.EXTERNAL_AGENTS -> ExternalAgentsCrudContent(
                    agents = state.externalAgents,
                    onAdd = onAddExternalAgent,
                    onDelete = onDeleteExternalAgent,
                    onTest = onTestExternalAgent,
                )

                WorkspaceToolSheet.LOCAL_BRAIN -> LocalBrainContent(
                    config = state.localBrain,
                    onUpdate = onUpdateLocalBrain,
                    onTest = onTestLocalBrain,
                )

                WorkspaceToolSheet.NONE -> Unit
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun NotesCrudContent(
    notes: List<QuickNote>,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Text("Buku Catatan (${notes.size})", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Judul Catatan") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text("Isi Catatan (bisa disisipkan ke Group Chat)") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            onAdd(title, body)
            title = ""
            body = ""
        },
        enabled = body.isNotBlank(),
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(" Simpan Catatan")
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    notes.forEach { note ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(note.title, style = MaterialTheme.typography.titleSmall)
                    Text(note.preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(note.updatedAt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(note.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus catatan", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun TemplatesCrudContent(
    templates: List<PromptTemplate>,
    onAdd: (String, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var shortcut by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Text("Template Prompt (${templates.size})", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = shortcut,
            onValueChange = { shortcut = it },
            label = { Text("Perintah") },
            placeholder = { Text("/review") },
            singleLine = true,
            modifier = Modifier.weight(0.4f),
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Judul") },
            singleLine = true,
            modifier = Modifier.weight(0.6f),
        )
    }
    OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text("Isi Prompt") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            onAdd(shortcut.ifBlank { "/tpl" }, title, body)
            shortcut = ""
            title = ""
            body = ""
        },
        enabled = body.isNotBlank(),
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(" Tambah Template")
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    templates.forEach { tpl ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${tpl.shortcut} · ${tpl.title}", style = MaterialTheme.typography.titleSmall)
                    Text(tpl.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(tpl.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus template", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CustomSitesCrudContent(
    sites: List<CustomSite>,
    onAdd: (String, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    Text("Situs AI Kustom Terisolasi (${sites.size})", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Nama Situs") },
        placeholder = { Text("mis. DeepSeek Chat") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("URL HTTPS") },
        placeholder = { Text("https://chat.deepseek.com/") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = desc,
        onValueChange = { desc = it },
        label = { Text("Catatan Singkat (opsional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            onAdd(name, url, desc)
            name = ""
            url = ""
            desc = ""
        },
        enabled = name.isNotBlank() && url.isNotBlank(),
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(" Tambah Situs Kustom")
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    sites.forEach { site ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(site.name, style = MaterialTheme.typography.titleSmall)
                    Text(site.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(site.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(site.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus situs", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExternalAgentsCrudContent(
    agents: List<ExternalAgent>,
    onAdd: (String, String, String, String, String) -> Unit,
    onDelete: (String) -> Unit,
    onTest: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var modelId by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf("OpenAI API") }
    val protocols = listOf("OpenAI API", "Ollama / Local", "OpenRouter")

    Text("Agen API Eksternal (${agents.size})", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        protocols.forEach { p ->
            FilterChip(selected = protocol == p, onClick = { protocol = p }, label = { Text(p) })
        }
    }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Nama Agen") },
        placeholder = { Text("mis. DeepSeek Chat / Ollama") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = baseUrl,
        onValueChange = { baseUrl = it },
        label = { Text("Base URL OpenAI-Compatible") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = modelId,
        onValueChange = { modelId = it },
        label = { Text("Model ID") },
        placeholder = { Text("mis. deepseek-chat / qwen2.5-coder") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = apiKey,
        onValueChange = { apiKey = it },
        label = { Text("API Key (opsional untuk Ollama lokal)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            onAdd(name, baseUrl, modelId, protocol, apiKey)
            name = ""
            modelId = ""
            apiKey = ""
        },
        enabled = name.isNotBlank() && baseUrl.isNotBlank(),
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(" Tambah Agen")
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    agents.forEach { agent ->
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(agent.name, style = MaterialTheme.typography.titleSmall)
                        StatusMiniChip(text = agent.protocol, tint = ToneColors.Emerald)
                    }
                    Text("${agent.modelId} · ${agent.baseUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onTest(agent.id) }) {
                    Icon(Icons.Default.Speed, contentDescription = "Uji koneksi ${agent.name}", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onDelete(agent.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus agen", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun LocalBrainContent(
    config: LocalBrainConfig,
    onUpdate: ((LocalBrainConfig) -> LocalBrainConfig) -> Unit,
    onTest: () -> Unit,
) {
    Text("Knowledge & Local Brain", style = MaterialTheme.typography.titleMedium)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Aktifkan Local Brain", style = MaterialTheme.typography.titleSmall)
                Text("Ringkasan konteks bersama otomatis lintas obrolan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = { v -> onUpdate { it.copy(enabled = v) } },
            )
        }
    }
    OutlinedTextField(
        value = config.providerLabel,
        onValueChange = { v -> onUpdate { it.copy(providerLabel = v) } },
        label = { Text("Penyedia Model Ringkas") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = config.endpointUrl,
        onValueChange = { v -> onUpdate { it.copy(endpointUrl = v) } },
        label = { Text("Endpoint API Lokal / Remote") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Otomatis rangkum konteks tiap akhir ronde", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
                checked = config.autoSummarizeContext,
                onCheckedChange = { v -> onUpdate { it.copy(autoSummarizeContext = v) } },
            )
        }
    }
    OutlinedButton(onClick = onTest) {
        Text("Uji Koneksi Brain")
    }
}

@Composable
fun ProxyPoolSheetContent(
    pools: List<ProxyPool>,
    onAddPool: (String, String, String, Boolean) -> Unit,
    onDeletePool: (String) -> Unit,
    onTestLatency: (String) -> Unit,
) {
    var showAddForm by remember { mutableStateOf(pools.isEmpty()) }
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("Singapura") }
    var endpointsText by remember { mutableStateOf("") }
    var rotating by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Proxy Pool (${pools.size})", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { showAddForm = !showAddForm }) {
            Text(if (showAddForm) "Tutup Form" else "+ Tambah Pool")
        }
    }

    if (showAddForm) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Pool") },
                        placeholder = { Text("mis. SG-Proxy") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it },
                        label = { Text("Wilayah") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = endpointsText,
                    onValueChange = { endpointsText = it },
                    label = { Text("Daftar Server Proxy (1 URL per baris)") },
                    placeholder = { Text("http://1.2.3.4:8080\nsocks5://127.0.0.1:7890") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Rotasi Node Otomatis", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = rotating, onCheckedChange = { rotating = it })
                }
                Button(
                    onClick = {
                        onAddPool(name, region, endpointsText, rotating)
                        name = ""
                        endpointsText = ""
                        showAddForm = false
                    },
                    enabled = name.isNotBlank() && endpointsText.isNotBlank(),
                ) {
                    Text("Simpan & Uji TCP Asli")
                }
            }
        }
    }

    if (pools.isEmpty() && !showAddForm) {
        Text(
            text = "Belum ada Proxy Pool. Tambahkan alamat server http:// atau socks5:// untuk dipakai di akun dan WebView.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    pools.forEach { pool ->
        val latencyLabel = when {
            pool.latencyMs > 0 -> "${pool.latencyMs}ms"
            pool.endpoints.isEmpty() -> "Tanpa URL"
            else -> "Belum terhubung"
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(pool.name, style = MaterialTheme.typography.titleSmall)
                        StatusMiniChip(
                            text = if (pool.rotating) "Rotasi" else "Stabil",
                            tint = if (pool.rotating) ToneColors.Amber else ToneColors.Emerald,
                        )
                    }
                    Text(
                        text = "${pool.regionSummary} · $latencyLabel · ${pool.healthyCount}/${pool.nodeCount} node aktif",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (pool.endpoints.isNotEmpty()) {
                        Text(
                            text = pool.endpoints.first() + if (pool.endpoints.size > 1) " (+${pool.endpoints.size - 1} lainnya)" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = { onTestLatency(pool.id) }) {
                    Icon(Icons.Default.Speed, contentDescription = "Uji latensi TCP ${pool.name}", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onDeletePool(pool.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus ${pool.name}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSyncSheetContent(
    config: CloudSyncConfig,
    lastBackupImportSummary: String?,
    onUpdateConfig: ((CloudSyncConfig) -> CloudSyncConfig) -> Unit,
    onImportMaam: (String, String, (Result<String>) -> Unit) -> Unit,
    onExportMaam: (String, (Result<String>) -> Unit) -> Unit,
    onTestWebDav: () -> Unit,
    onUploadWebDav: (String, () -> Unit) -> Unit,
    onDownloadWebDav: (String, () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Backup .maam", "WebDAV")

    var passphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var showManualPaste by remember { mutableStateOf(false) }
    var manualJsonText by remember { mutableStateOf("") }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val openMaamLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isProcessing = true
        val contentResult = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Tidak bisa membaca isi berkas")
        }
        contentResult.onSuccess { raw ->
            onImportMaam(raw, passphrase) {
                isProcessing = false
            }
        }.onFailure { err ->
            isProcessing = false
            onNotify("Gagal membuka berkas: ${err.message ?: "tidak dikenali"}")
        }
    }

    val saveMaamLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val payload = pendingExportJson
        pendingExportJson = null
        if (uri == null || payload == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Gagal membuka tujuan simpan")
        }.onSuccess {
            onNotify("Backup terenkripsi .maam berhasil disimpan")
        }.onFailure { err ->
            onNotify("Gagal menyimpan berkas: ${err.message ?: "kesalahan I/O"}")
        }
    }

    Text("Backup & Sinkronisasi Muse-R", style = MaterialTheme.typography.titleMedium)
    PrimaryTabRow(selectedTabIndex = selectedTab) {
        tabs.forEachIndexed { idx, label ->
            Tab(
                selected = selectedTab == idx,
                onClick = { selectedTab = idx },
                text = { Text(label) },
            )
        }
    }

    when (selectedTab) {
        0 -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Kompatibel Penuh Backup .maam Asli", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Mendukung dekripsi PBKDF2-SHA256 + AES-256-GCM (v1 & GZIP v2) dari aplikasi Diehao / MAAM desktop maupun mobile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Sandi Enkripsi Backup (.maam)") },
                placeholder = { Text("Minimal 4 karakter (kosong jika JSON polos)") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Sembunyikan sandi" else "Tampilkan sandi",
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maam_passphrase_input"),
            )

            if (isProcessing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Memproses enkripsi/dekripsi PBKDF2-SHA256...", style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { openMaamLauncher.launch(arrayOf("*/*")) },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("maam_import_file_button"),
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Pilih .maam")
                }
                OutlinedButton(
                    onClick = {
                        isProcessing = true
                        onExportMaam(passphrase) { result ->
                            isProcessing = false
                            result.onSuccess { encrypted ->
                                pendingExportJson = encrypted
                                saveMaamLauncher.launch("muse-r-backup.maam")
                            }
                        }
                    },
                    enabled = !isProcessing && passphrase.trim().length >= 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("maam_export_file_button"),
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Ekspor .maam")
                }
            }

            if (!lastBackupImportSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ToneColors.Emerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ToneColors.Emerald.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ToneColors.Emerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = lastBackupImportSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            TextButton(onClick = { showManualPaste = !showManualPaste }) {
                Text(if (showManualPaste) "Tutup Tempel Manual" else "Atau tempel teks isi berkas .maam / JSON")
            }

            if (showManualPaste) {
                OutlinedTextField(
                    value = manualJsonText,
                    onValueChange = { manualJsonText = it },
                    label = { Text("Tempel isi JSON / .maam") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        isProcessing = true
                        onImportMaam(manualJsonText, passphrase) { result ->
                            isProcessing = false
                            if (result.isSuccess) {
                                manualJsonText = ""
                                showManualPaste = false
                            }
                        }
                    },
                    enabled = !isProcessing && manualJsonText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Impor dari Teks")
                }
            }
        }

        1 -> {
            OutlinedTextField(
                value = config.webDavUrl,
                onValueChange = { v -> onUpdateConfig { it.copy(webDavUrl = v) } },
                label = { Text("URL Folder WebDAV") },
                placeholder = { Text("https://cloud.example.com/remote.php/dav/files/user/muse-r/") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = config.webDavUser,
                onValueChange = { v -> onUpdateConfig { it.copy(webDavUser = v) } },
                label = { Text("Username WebDAV") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = config.webDavPassword,
                onValueChange = { v -> onUpdateConfig { it.copy(webDavPassword = v) } },
                label = { Text("Password / App Token WebDAV") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Sandi Enkripsi Backup (.maam)") },
                placeholder = { Text("Minimal 4 karakter untuk enkripsi/dekripsi") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Status Sinkron WebDAV", style = MaterialTheme.typography.bodyMedium)
                    Text(config.lastSyncedLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(
                    onClick = onTestWebDav,
                    enabled = !isProcessing && config.webDavUrl.isNotBlank(),
                ) {
                    Text("Uji Koneksi")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        isProcessing = true
                        onUploadWebDav(passphrase) { isProcessing = false }
                    },
                    enabled = !isProcessing && config.webDavUrl.isNotBlank() && passphrase.trim().length >= 4,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Unggah")
                }
                OutlinedButton(
                    onClick = {
                        isProcessing = true
                        onDownloadWebDav(passphrase) { isProcessing = false }
                    },
                    enabled = !isProcessing && config.webDavUrl.isNotBlank() && passphrase.trim().length >= 4,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Tarik")
                }
            }
        }
    }
}

@Composable
fun UpdateCheckDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Pembaruan Muse-R") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Versi terpasang: Muse-R 1.0 (Android Native)", fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Anda sudah menggunakan versi terbaru dengan antarmuka minimalis Muse-R, pembaca & pengekspor backup terenkripsi .maam kompatibel penuh, serta enkripsi Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        },
    )
}

@Composable
fun SpecialThanksDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Favorite, contentDescription = null, tint = ToneColors.Rose) },
        title = { Text("Tentang Muse-R") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Muse-R adalah evolusi Android native yang dirancang minimalis, rapi, dan kompatibel penuh dengan format backup terenkripsi .maam dari proyek open-source multi-agent-account-manager.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Fondasi & Komunitas", style = MaterialTheme.typography.titleSmall)
                        Text("• Kompatibel penuh format MAAM_SYNC (.maam v1 & v2)", style = MaterialTheme.typography.bodySmall)
                        Text("• Proyek inti open-source multi-agent-account-manager", style = MaterialTheme.typography.bodySmall)
                        Text("• Repositori asal: github.com/ldjx7/multi-agent-account-manager", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
