package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.ArtifactSource
import com.example.model.ArtifactType
import com.example.model.MuseSpaceItem
import com.example.ui.components.MuseAvatarBox
import com.example.ui.theme.ToneColors

@Composable
fun MuseSpacesScreen(
    accounts: List<AiAccount>,
    spaces: List<MuseSpaceItem>,
    initialAccountId: String?,
    onOpenSpaceInWeb: (accountId: String, spaceUrl: String, spaceTitle: String) -> Unit,
    onOpenAccountWebToSync: (accountId: String) -> Unit,
    onAddSpace: (accountId: String, title: String, slugOrUrl: String, kind: String) -> Unit,
    onDeleteSpace: (spaceId: String) -> Unit,
    onSaveSpaceAsArtifact: (title: String, fileName: String, type: ArtifactType, source: ArtifactSource, senderName: String, groupName: String, content: String) -> Unit,
) {
    val museAccounts = remember(accounts) {
        accounts.filter { it.platform == AiPlatform.MUSE }.ifEmpty { accounts }
    }
    var openedAccountId by remember(initialAccountId) {
        mutableStateOf(initialAccountId?.takeIf { id -> museAccounts.any { it.id == id } })
    }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    if (openedAccountId != null) {
        BackHandler { openedAccountId = null }
    }

    val activeAccount = remember(museAccounts, openedAccountId) {
        openedAccountId?.let { id -> museAccounts.find { it.id == id } }
    }
    val cleanQuery = searchQuery.trim().lowercase()

    val accountSpaces = remember(spaces, activeAccount?.id, cleanQuery) {
        if (activeAccount == null) {
            emptyList()
        } else {
            spaces.filter { sp ->
                sp.accountId == activeAccount.id && (
                    cleanQuery.isEmpty() ||
                        sp.title.lowercase().contains(cleanQuery) ||
                        sp.slug.lowercase().contains(cleanQuery) ||
                        sp.url.lowercase().contains(cleanQuery)
                    )
            }
        }
    }

    val globalSearchSpaces = remember(spaces, accounts, cleanQuery) {
        if (cleanQuery.isEmpty()) emptyList() else spaces.filter { sp ->
            val ownerName = accounts.find { it.id == sp.accountId }?.name.orEmpty().lowercase()
            sp.title.lowercase().contains(cleanQuery) ||
                sp.slug.lowercase().contains(cleanQuery) ||
                sp.url.lowercase().contains(cleanQuery) ||
                ownerName.contains(cleanQuery)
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
                            start = if (activeAccount != null) 6.dp else 18.dp,
                            end = 8.dp,
                            top = 12.dp,
                            bottom = 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeAccount != null) {
                        IconButton(
                            onClick = {
                                openedAccountId = null
                                searchQuery = ""
                            },
                            modifier = Modifier.testTag("spaces_back_to_grid_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke grid bot")
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeAccount?.name ?: "Space",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeAccount != null) {
                                "${accountSpaces.size} Space di akun ini"
                            } else {
                                "${spaces.size} Space · ${museAccounts.size} bot"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (activeAccount != null) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("spaces_add_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah Space manual")
                        }
                    }
                }

                // Always-ready Search Bar for Spaces & Bots
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (activeAccount != null) "Cari Space di ${activeAccount.name}..."
                            else "Cari bot atau nama Space...",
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
                        .testTag("spaces_search_input"),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (activeAccount == null) {
            if (cleanQuery.isNotEmpty()) {
                // Live Search across all Spaces
                if (globalSearchSpaces.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Tidak ada Space yang cocok dengan \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(globalSearchSpaces, key = { it.id }) { space ->
                            val owner = accounts.find { it.id == space.accountId }
                            if (owner != null) {
                                SpaceItemCard(
                                    space = space,
                                    owner = owner,
                                    showOwnerBadge = true,
                                    onOpen = { onOpenSpaceInWeb(owner.id, space.url, space.title) },
                                    onSaveArtifact = {
                                        onSaveSpaceAsArtifact(
                                            space.title,
                                            "${space.slug}.md",
                                            ArtifactType.DOCUMENT,
                                            ArtifactSource.BOT,
                                            owner.name,
                                            "Muse Spaces",
                                            "# ${space.title}\n\nAkun: ${owner.name}\nTipe: ${space.kind}\nURL: ${space.url}",
                                        )
                                    },
                                    onDelete = { onDeleteSpace(space.id) },
                                )
                            }
                        }
                    }
                }
            } else if (museAccounts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Tambahkan akun Muse terlebih dahulu untuk melihat daftar Space.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                // Per-Bot Grid with small numeric count badge on each bot card!
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val cols = if (maxWidth >= 560.dp) 4 else 3
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("spaces_bot_grid"),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(museAccounts, key = { it.id }) { bot ->
                            val count = spaces.count { it.accountId == bot.id }
                            Surface(
                                onClick = { openedAccountId = bot.id },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("space_bot_card_${bot.id}"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MuseAvatarBox(
                                            label = bot.name,
                                            accent = bot.platform.accent,
                                            avatarUri = bot.avatarUri,
                                            size = 56.dp,
                                            cornerRadius = 17.dp,
                                        )
                                        // Small numeric count badge for this bot's Spaces
                                        Badge(
                                            containerColor = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (count > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.TopEnd),
                                        ) {
                                            Text("$count")
                                        }
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = bot.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = "$count Space",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Opened Bot Space Detail: Account Info Card on top + Spaces directly below
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                MuseAvatarBox(
                                    label = activeAccount.name,
                                    accent = activeAccount.platform.accent,
                                    avatarUri = activeAccount.avatarUri,
                                    size = 54.dp,
                                    cornerRadius = 16.dp,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(activeAccount.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = activeAccount.emailHint ?: activeAccount.platform.shortDomain,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusMiniChip(
                                            text = "Kuota ${activeAccount.quotaPercent}%",
                                            tint = if (activeAccount.quotaPercent <= 25) ToneColors.Rose else ToneColors.Emerald,
                                        )
                                        StatusMiniChip(
                                            text = activeAccount.proxyLabel ?: "Direct",
                                            tint = ToneColors.Purple,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenAccountWebToSync(activeAccount.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("spaces_sync_web_button"),
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(" Tarik dari Web")
                                }
                                OutlinedButton(
                                    onClick = { showAddDialog = true },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(" Tambah URL")
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "SPACE MILIK ${activeAccount.name.uppercase()} (${accountSpaces.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }

                if (accountSpaces.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text("Belum ada Space di akun ini", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tekan \"Tarik dari Web\" untuk masuk ke sesi Muse dan menyinkronkan Space otomatis, atau tambah URL manual.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    items(accountSpaces, key = { it.id }) { space ->
                        SpaceItemCard(
                            space = space,
                            owner = activeAccount,
                            showOwnerBadge = false,
                            onOpen = { onOpenSpaceInWeb(activeAccount.id, space.url, space.title) },
                            onSaveArtifact = {
                                onSaveSpaceAsArtifact(
                                    space.title,
                                    "${space.slug}.md",
                                    ArtifactType.DOCUMENT,
                                    ArtifactSource.BOT,
                                    activeAccount.name,
                                    "Muse Spaces",
                                    "# ${space.title}\n\nAkun: ${activeAccount.name}\nTipe: ${space.kind}\nURL: ${space.url}",
                                )
                            },
                            onDelete = { onDeleteSpace(space.id) },
                        )
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }

    if (showAddDialog && activeAccount != null) {
        var title by remember { mutableStateOf("") }
        var slugOrUrl by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("TS") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Space (${activeAccount.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nama Space") },
                        placeholder = { Text("mis. Dashboard Analitik") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = slugOrUrl,
                        onValueChange = { slugOrUrl = it },
                        label = { Text("Slug atau URL muse.ai/spaces/...") },
                        placeholder = { Text("https://muse.ai/spaces/nama-space") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("TS", "Static").forEach { k ->
                            FilterChip(
                                selected = kind == k,
                                onClick = { kind = k },
                                label = { Text(k) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddSpace(activeAccount.id, title, slugOrUrl, kind)
                        showAddDialog = false
                    },
                    enabled = slugOrUrl.isNotBlank(),
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun SpaceItemCard(
    space: MuseSpaceItem,
    owner: AiAccount,
    showOwnerBadge: Boolean,
    onOpen: () -> Unit,
    onSaveArtifact: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("space_card_${space.id}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = space.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusMiniChip(
                        text = space.kind,
                        tint = if (space.kind == "TS") ToneColors.Indigo else ToneColors.Cyan,
                    )
                }
                if (showOwnerBadge) {
                    Text(
                        text = owner.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = owner.platform.accent,
                    )
                }
                Text(
                    text = space.url.removePrefix("https://"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = space.updatedLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onSaveArtifact) {
                Icon(
                    Icons.Default.Inventory2,
                    contentDescription = "Simpan Space ke Artifacts",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Hapus Space",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onOpen) {
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Buka Space",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
