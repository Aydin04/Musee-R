package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AiAccount
import com.example.model.ArtifactItem
import com.example.model.ArtifactSource
import com.example.model.ArtifactType
import com.example.model.GroupChat
import com.example.ui.components.GroupAccentPalette
import com.example.ui.components.MuseAvatarBox
import com.example.ui.components.rememberUriImageBitmap
import com.example.ui.theme.ToneColors

private data class ArtifactFolder(
    val id: String,
    val title: String,
    val subtitle: String,
    val isGroup: Boolean,
    val accent: Color,
    val avatarUri: String?,
    val items: List<ArtifactItem>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactsScreen(
    artifacts: List<ArtifactItem>,
    accounts: List<AiAccount>,
    groups: List<GroupChat>,
    onAddArtifact: (String, String, ArtifactType, ArtifactSource, String, String, String, String?) -> Unit,
    onDeleteArtifact: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var openedFolderId by remember { mutableStateOf<String?>(null) }
    var previewItem by remember { mutableStateOf<ArtifactItem?>(null) }
    var exportTarget by remember { mutableStateOf<ArtifactItem?>(null) }

    if (openedFolderId != null) {
        BackHandler { openedFolderId = null }
    }

    // Build Per-Bot folders + Group folders cleanly
    val botFolders = remember(artifacts, accounts) {
        val list = mutableListOf<ArtifactFolder>()
        accounts.forEach { acc ->
            val items = artifacts.filter { it.senderName.equals(acc.name, ignoreCase = true) }
            if (items.isNotEmpty()) {
                list += ArtifactFolder(
                    id = "bot:${acc.id}",
                    title = acc.name,
                    subtitle = "Bot · ${acc.platform.displayName}",
                    isGroup = false,
                    accent = acc.platform.accent,
                    avatarUri = acc.avatarUri,
                    items = items,
                )
            }
        }
        // Any user-uploaded artifacts not belonging to a bot
        val personalItems = artifacts.filter { item ->
            item.source == ArtifactSource.USER && accounts.none { it.name.equals(item.senderName, ignoreCase = true) }
        }
        if (personalItems.isNotEmpty()) {
            list += ArtifactFolder(
                id = "bot:user",
                title = "File Saya",
                subtitle = "Unggahan pribadi",
                isGroup = false,
                accent = ToneColors.Emerald,
                avatarUri = null,
                items = personalItems,
            )
        }
        list
    }

    val groupFolders = remember(artifacts, groups) {
        groups.map { grp ->
            val grpItems = artifacts.filter { it.groupName.equals(grp.name, ignoreCase = true) }
            val accent = GroupAccentPalette[grp.accentIndex % GroupAccentPalette.size]
            ArtifactFolder(
                id = "grp:${grp.id}",
                title = grp.name,
                subtitle = "Grup · ${grp.memberIds.size} bot",
                isGroup = true,
                accent = accent,
                avatarUri = grp.avatarUri,
                items = grpItems,
            )
        }
    }

    val allFolders = remember(botFolders, groupFolders) { botFolders + groupFolders }
    val activeFolder = remember(allFolders, openedFolderId) {
        openedFolderId?.let { id -> allFolders.find { it.id == id } }
    }

    // Zero-permission Android Photo Picker
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAddArtifact(
                "Gambar Saya",
                "image_${System.currentTimeMillis() % 10000}.jpg",
                ArtifactType.IMAGE,
                ArtifactSource.USER,
                "Anda",
                activeFolder?.takeIf { it.isGroup }?.title ?: "Galeri",
                "Lampiran gambar tersimpan dari Android Photo Picker.",
                uri.toString(),
            )
        }
    }

    // Zero-permission SAF OpenDocument
    val pickDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText().take(24_000)
            }.orEmpty()
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "dokumen.txt" } ?: "dokumen.txt"
            val type = when {
                fileName.endsWith(".json", true) -> ArtifactType.WORKFLOW
                fileName.endsWith(".kt", true) || fileName.endsWith(".ts", true) || fileName.endsWith(".html", true) || fileName.endsWith(".py", true) -> ArtifactType.CODE
                else -> ArtifactType.DOCUMENT
            }
            onAddArtifact(
                fileName.substringBeforeLast('.'),
                fileName,
                type,
                ArtifactSource.USER,
                "Anda",
                activeFolder?.takeIf { it.isGroup }?.title ?: "Berkas HP",
                content.ifBlank { "(Berkas kosong atau biner)" },
                null,
            )
        }.onFailure {
            onNotify("Gagal membaca berkas: ${it.message ?: "tidak didukung"}")
        }
    }

    // Zero-permission SAF CreateDocument
    val saveArtifactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val item = exportTarget
        exportTarget = null
        if (uri == null || item == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(item.content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Gagal menulis berkas")
        }.onSuccess {
            onNotify("${item.fileName} berhasil disimpan ke HP")
        }.onFailure {
            onNotify("Gagal menyimpan: ${it.message ?: "kesalahan I/O"}")
        }
    }

    val cleanQuery = searchQuery.trim().lowercase()
    val searchResults = remember(artifacts, activeFolder, cleanQuery) {
        val pool = activeFolder?.items ?: artifacts
        if (cleanQuery.isEmpty()) pool else pool.filter { item ->
            item.title.lowercase().contains(cleanQuery) ||
                item.fileName.lowercase().contains(cleanQuery) ||
                item.senderName.lowercase().contains(cleanQuery) ||
                item.groupName.lowercase().contains(cleanQuery) ||
                item.content.lowercase().contains(cleanQuery)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (activeFolder != null) 6.dp else 18.dp,
                            end = 8.dp,
                            top = 12.dp,
                            bottom = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeFolder != null) {
                        IconButton(
                            onClick = {
                                openedFolderId = null
                                searchQuery = ""
                            },
                            modifier = Modifier.testTag("artifacts_folder_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke folder")
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeFolder?.title ?: "Artifacts",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeFolder != null) {
                                "${activeFolder.subtitle} · ${activeFolder.items.size} file"
                            } else {
                                "${allFolders.size} folder · ${artifacts.size} file"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("artifacts_add_image_button"),
                    ) {
                        Icon(
                            Icons.Default.AddPhotoAlternate,
                            contentDescription = "Tambah gambar ke Artifacts",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { pickDocLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.testTag("artifacts_add_file_button"),
                    ) {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = "Tambah file ke Artifacts",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Always-ready Search Bar for Artifacts
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (activeFolder != null) "Cari file di ${activeFolder.title}..."
                            else "Cari artifact, bot, atau grup...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .testTag("artifacts_search_input"),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (activeFolder != null || cleanQuery.isNotEmpty()) {
            // Inside a Folder OR Live Search Results: compact 2-column preview grid (NOT stretched horizontal rows!)
            if (searchResults.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (cleanQuery.isNotEmpty()) {
                            "Tidak ada file yang cocok dengan \"$searchQuery\"."
                        } else {
                            "Folder ini belum berisi file.\nSimpan pesan dari grup atau unggah file lewat ikon di kanan atas."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("artifacts_items_grid"),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(searchResults, key = { it.id }) { item ->
                        ArtifactCompactPreviewCard(
                            item = item,
                            onClick = { previewItem = item },
                            onDelete = { onDeleteArtifact(item.id) },
                        )
                    }
                }
            }
        } else {
            // Main 1-Page Folder Grid (Per-Bot Folders + Group Folders with tiny live previews inside!)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("artifacts_folders_grid"),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (botFolders.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Text(
                            text = "FOLDER BOT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        )
                    }
                    items(botFolders, key = { it.id }) { folder ->
                        ArtifactFolderCard(
                            folder = folder,
                            onClick = { openedFolderId = folder.id },
                        )
                    }
                }

                if (groupFolders.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Text(
                            text = "FOLDER GRUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                    items(groupFolders, key = { it.id }) { folder ->
                        ArtifactFolderCard(
                            folder = folder,
                            onClick = { openedFolderId = folder.id },
                        )
                    }
                }

                if (botFolders.isEmpty() && groupFolders.isEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Belum ada Artifact tersimpan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    val inspecting = previewItem
    if (inspecting != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { previewItem = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            val previewBmp = rememberUriImageBitmap(inspecting.imageUri)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(inspecting.title, style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusMiniChip(
                        text = inspecting.senderName,
                        tint = if (inspecting.source == ArtifactSource.BOT) ToneColors.Indigo else ToneColors.Emerald,
                    )
                    StatusMiniChip(text = inspecting.type.label, tint = ToneColors.Purple)
                    StatusMiniChip(text = inspecting.fileName, tint = ToneColors.Slate)
                }
                Text(
                    text = "${inspecting.groupName} · ${inspecting.timeLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp,
                        contentDescription = inspecting.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = inspecting.content,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (inspecting.type == ArtifactType.CODE || inspecting.type == ArtifactType.WORKFLOW) {
                                FontFamily.Monospace
                            } else {
                                MaterialTheme.typography.bodyMedium.fontFamily
                            },
                        ),
                        modifier = Modifier.padding(14.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(inspecting.fileName, inspecting.content))
                            onNotify("Isi ${inspecting.fileName} disalin")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Salin")
                    }
                    Button(
                        onClick = {
                            exportTarget = inspecting
                            saveArtifactLauncher.launch(inspecting.fileName)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Simpan HP")
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ArtifactFolderCard(
    folder: ArtifactFolder,
    onClick: () -> Unit,
) {
    val previewSlots = folder.items.take(4)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artifact_folder_${folder.id}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Folder visual container with 2x2 live tiny previews inside!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.18f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(folder.accent.copy(alpha = 0.09f))
                    .padding(7.dp),
            ) {
                if (previewSlots.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (folder.isGroup) Icons.Default.Groups else Icons.Default.Folder,
                            contentDescription = null,
                            tint = folder.accent.copy(alpha = 0.45f),
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "Kosong",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (row in 0..1) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (col in 0..1) {
                                    val idx = row * 2 + col
                                    val item = previewSlots.getOrNull(idx)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize(),
                                    ) {
                                        if (item != null) {
                                            MiniArtifactThumbnail(item = item)
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Small numeric count badge
                Badge(
                    containerColor = if (folder.items.isNotEmpty()) folder.accent else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (folder.items.isNotEmpty()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                ) {
                    Text("${folder.items.size}")
                }
            }

            // Folder label + bot/group avatar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 2.dp),
            ) {
                MuseAvatarBox(
                    label = folder.title,
                    accent = folder.accent,
                    avatarUri = folder.avatarUri,
                    size = 28.dp,
                    cornerRadius = 9.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = folder.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniArtifactThumbnail(item: ArtifactItem) {
    val bmp = rememberUriImageBitmap(item.imageUri)
    val (icon, tone) = when (item.type) {
        ArtifactType.CODE -> Icons.Default.Code to ToneColors.Indigo
        ArtifactType.DOCUMENT -> Icons.Default.Description to ToneColors.Cyan
        ArtifactType.IMAGE -> Icons.Default.Image to ToneColors.Rose
        ArtifactType.WORKFLOW -> Icons.Default.AccountTree to ToneColors.Purple
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (item.type == ArtifactType.CODE) {
            Color(0xFF1A1D26)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tone),
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tone,
                        modifier = Modifier.size(10.dp),
                    )
                }
                Text(
                    text = item.content.replace("\n", " ").take(36),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.sp,
                        lineHeight = 9.sp,
                        fontFamily = if (item.type == ArtifactType.CODE || item.type == ArtifactType.WORKFLOW) {
                            FontFamily.Monospace
                        } else {
                            MaterialTheme.typography.bodySmall.fontFamily
                        },
                    ),
                    color = if (item.type == ArtifactType.CODE) {
                        Color(0xFFDDE3F0)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtifactCompactPreviewCard(
    item: ArtifactItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val thumb = rememberUriImageBitmap(item.imageUri)
    val (icon, tone) = when (item.type) {
        ArtifactType.CODE -> Icons.Default.Code to ToneColors.Indigo
        ArtifactType.DOCUMENT -> Icons.Default.Description to ToneColors.Cyan
        ArtifactType.IMAGE -> Icons.Default.Image to ToneColors.Rose
        ArtifactType.WORKFLOW -> Icons.Default.AccountTree to ToneColors.Purple
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artifact_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (item.type == ArtifactType.CODE) Color(0xFF1A1D26)
                        else tone.copy(alpha = 0.08f),
                    ),
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(14.dp))
                            Text(
                                text = item.type.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tone,
                            )
                        }
                        Text(
                            text = item.content.replace("\n", " "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = if (item.type == ArtifactType.CODE || item.type == ArtifactType.WORKFLOW) {
                                    FontFamily.Monospace
                                } else {
                                    MaterialTheme.typography.bodySmall.fontFamily
                                },
                            ),
                            color = if (item.type == ArtifactType.CODE) Color(0xFFDDE3F0) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.senderName} · ${item.timeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Hapus Artifact ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
