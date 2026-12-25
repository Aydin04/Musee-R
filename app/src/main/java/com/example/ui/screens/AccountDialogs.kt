package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.ProxyPool
import com.example.ui.components.MuseAvatarBox

@Composable
fun AddAccountDialog(
    accountGroups: List<String>,
    proxyPools: List<ProxyPool>,
    onDismiss: () -> Unit,
    onConfirm: (String, AiPlatform, String?, String, String, String?) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf(AiPlatform.MUSE) }
    var selectedGroup by remember { mutableStateOf(accountGroups.firstOrNull() ?: "Utama") }
    var proxy by remember { mutableStateOf("") }
    var timezone by remember { mutableStateOf("Auto") }
    var avatarUri by remember { mutableStateOf<String?>(null) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Akun AI") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        MuseAvatarBox(
                            label = name.ifBlank { selectedPlatform.displayName },
                            accent = selectedPlatform.accent,
                            avatarUri = avatarUri,
                            size = 56.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier.clickable {
                                pickPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        Surface(
                            onClick = {
                                pickPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = "Pilih foto profil akun",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(4.dp).size(13.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Foto Profil Akun", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = if (avatarUri != null) "Foto dipilih · ketuk untuk ganti" else "Opsional · tampil di grid Beranda & Space",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text("Platform (${AiPlatform.entries.size} tersedia)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AiPlatform.entries) { p ->
                        FilterChip(
                            selected = selectedPlatform == p,
                            onClick = { selectedPlatform = p },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Akun") },
                    placeholder = { Text("mis. ${selectedPlatform.displayName} Kerja") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Grup Akun", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accountGroups) { g ->
                        FilterChip(
                            selected = selectedGroup == g,
                            onClick = { selectedGroup = g },
                            label = { Text(g) },
                        )
                    }
                }
                OutlinedTextField(
                    value = proxy,
                    onValueChange = { proxy = it },
                    label = { Text("Proxy Pool / Dedicated (opsional)") },
                    placeholder = { Text("Pilih di bawah atau ketik manual") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (proxyPools.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(proxyPools) { pool ->
                            FilterChip(
                                selected = proxy == pool.name,
                                onClick = { proxy = if (proxy == pool.name) "" else pool.name },
                                label = { Text(pool.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = timezone,
                    onValueChange = { timezone = it },
                    label = { Text("Override Zona Waktu") },
                    placeholder = { Text("Auto / Asia/Jakarta / Asia/Tokyo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, selectedPlatform, proxy, selectedGroup, timezone, avatarUri) }) {
                Text("Simpan & Login")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditAccountSheet(
    account: AiAccount,
    accountGroups: List<String>,
    proxyPools: List<ProxyPool>,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String, Boolean, String?) -> Unit,
    onTogglePin: () -> Unit,
    onImportCookie: (String) -> Unit,
    onClearSession: () -> Unit,
    onDelete: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(account.id) { mutableStateOf(account.name) }
    var groupTag by remember(account.id) { mutableStateOf(account.groupTag) }
    var proxyLabel by remember(account.id) { mutableStateOf(account.proxyLabel ?: "") }
    var timezone by remember(account.id) { mutableStateOf(account.timezone) }
    var lightweight by remember(account.id) { mutableStateOf(account.lightweightMode) }
    var avatarUri by remember(account.id) { mutableStateOf(account.avatarUri) }
    var showCookieInput by remember { mutableStateOf(false) }
    var cookieDraft by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    MuseAvatarBox(
                        label = name.ifBlank { account.name },
                        accent = account.platform.accent,
                        avatarUri = avatarUri,
                        size = 54.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.clickable {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                    Surface(
                        onClick = {
                            pickPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = "Ganti foto akun",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(4.dp).size(12.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pengaturan Akun", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${account.platform.displayName} · ${account.cookieSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = if (account.pinned) "Lepas sematan" else "Sematkan akun",
                        tint = if (account.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama / Alias Akun") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Grup Akun", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                accountGroups.forEach { g ->
                    FilterChip(
                        selected = groupTag == g,
                        onClick = { groupTag = g },
                        label = { Text(g) },
                    )
                }
            }

            OutlinedTextField(
                value = proxyLabel,
                onValueChange = { proxyLabel = it },
                label = { Text("Proxy Pool / Alamat Proxy") },
                placeholder = { Text("Kosong = koneksi langsung") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = proxyLabel.isBlank(),
                        onClick = { proxyLabel = "" },
                        label = { Text("Direct") },
                    )
                }
                items(proxyPools) { pool ->
                    FilterChip(
                        selected = proxyLabel == pool.name,
                        onClick = { proxyLabel = pool.name },
                        label = { Text(pool.name) },
                    )
                }
            }

            OutlinedTextField(
                value = timezone,
                onValueChange = { timezone = it },
                label = { Text("Zona Waktu Profil") },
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mode Direct Ringan", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Matikan untuk membuka WebView penuh secara default",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = lightweight, onCheckedChange = { lightweight = it })
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Cookie & Sesi Terisolasi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { showCookieInput = !showCookieInput }) {
                    Icon(Icons.Default.VpnKey, contentDescription = null)
                    Text("  Impor Cookie")
                }
                OutlinedButton(onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("muser_cookie", "muser_session_${account.id}; encrypted=AES256GCM"))
                    onNotify("Ringkasan sesi cookie disalin ke clipboard")
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Text("  Salin Cookie")
                }
                OutlinedButton(onClick = onClearSession) {
                    Text("Bersihkan Sesi")
                }
            }

            if (showCookieInput) {
                OutlinedTextField(
                    value = cookieDraft,
                    onValueChange = { cookieDraft = it },
                    label = { Text("Tempel Header Cookie / JSON") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onImportCookie(cookieDraft)
                        cookieDraft = ""
                        showCookieInput = false
                    },
                    enabled = cookieDraft.isNotBlank(),
                ) {
                    Text("Enkripsi & Simpan ke Keystore")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Text(" Hapus Akun")
                }
                Button(
                    onClick = {
                        onSave(name, groupTag, proxyLabel, timezone, lightweight, avatarUri)
                        onDismiss()
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Simpan")
                }
            }

            if (confirmDelete) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Hapus akun ini permanen?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row {
                            TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
                            TextButton(onClick = {
                                onDelete()
                                onDismiss()
                            }) {
                                Text("Hapus", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun AccountGroupsDialog(
    groups: List<String>,
    onAddGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Grup Akun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Nama grup baru...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onAddGroup(draft)
                            draft = ""
                        },
                        enabled = draft.isNotBlank(),
                    ) {
                        Text("Tambah")
                    }
                }
                groups.forEach { g ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(g, style = MaterialTheme.typography.bodyMedium)
                            if (g != "Utama") {
                                IconButton(onClick = { onDeleteGroup(g) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Hapus grup $g",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else {
                                Text("Default", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
