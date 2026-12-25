package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiAccount
import com.example.model.AiPlatform
import com.example.model.DiehaoUiState
import com.example.model.GroupChat
import com.example.model.HomeMode
import com.example.model.WorkflowMode
import com.example.ui.components.GroupAccentPalette
import com.example.ui.components.MuseAvatarBox
import com.example.ui.components.QuotaPerimeterAvatarFrame
import com.example.ui.components.QuotaPerimeterContactTile
import com.example.ui.office3d.Group3DOfficeCard
import com.example.ui.office3d.Office3DInspectorDialog

@Composable
fun MessagesScreen(
    state: DiehaoUiState,
    onSelectHomeMode: (HomeMode) -> Unit,
    onToggleCompactGrid: () -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenGroupProfile: (String) -> Unit,
    onOpenApprovals: () -> Unit,
    onUpdateGroupWorkflowMode: (String, WorkflowMode) -> Unit,
    onAdjustGroupSubAgents: (String, Int) -> Unit,
    onOpenAccount: (String) -> Unit,
    onEditAccount: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenAccountGroups: () -> Unit,
    onSmartSwitch: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onToggleAccountSelect: (String) -> Unit,
    onBatchDelete: () -> Unit,
    onBatchSetGroup: (String) -> Unit,
    onBatchToggleLightweight: () -> Unit,
    onToggleSort: () -> Unit,
    onSyncAllLiveSessions: () -> Unit,
    onClearDemoData: () -> Unit,
    onOpenMaamImport: () -> Unit,
    onShowAddAccount: () -> Unit,
    onShowCreateGroup: () -> Unit,
    onOpenBroadcastSettings: () -> Unit,
) {
    var searchOpen by remember { mutableStateOf(false) }
    var quickMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }
    var batchGroupMenuOpen by remember { mutableStateOf(false) }
    var inspectingGroupId by remember { mutableStateOf<String?>(null) }
    var confirmResetDialog by remember { mutableStateOf(false) }

    val filteredAccounts = remember(
        state.accounts,
        state.searchQuery,
        state.sortRecentFirst,
    ) {
        val q = state.searchQuery.trim().lowercase()
        val list = if (q.isEmpty()) {
            state.accounts
        } else {
            state.accounts.filter { acc ->
                acc.name.lowercase().contains(q) ||
                    acc.platform.displayName.lowercase().contains(q) ||
                    acc.platform.shortDomain.lowercase().contains(q)
            }
        }
        if (state.sortRecentFirst) {
            list.sortedWith(
                compareByDescending<AiAccount> { it.platform == AiPlatform.MUSE }
                    .thenByDescending { it.pinned }
                    .thenByDescending { it.unreadCount },
            )
        } else {
            list.sortedByDescending { it.quotaPercent }
        }
    }

    // Group strictly by linked providers with Muse ALWAYS first; hide section labels when <= 1 provider!
    val providerSections = remember(filteredAccounts) {
        val grouped = filteredAccounts.groupBy { it.platform }.filterValues { it.isNotEmpty() }
        val orderedKeys = grouped.keys.sortedWith(
            compareByDescending<AiPlatform> { it == AiPlatform.MUSE }.thenBy { it.ordinal },
        )
        orderedKeys.map { platform -> platform to (grouped[platform] ?: emptyList()) }
    }
    val showProviderHeaders = providerSections.size > 1

    val filteredGroups = remember(state.groups, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        if (q.isEmpty()) state.groups else state.groups.filter { grp ->
            grp.name.lowercase().contains(q) ||
                grp.workflowMode.shortLabel.lowercase().contains(q) ||
                grp.messages.lastOrNull()?.content?.lowercase()?.contains(q) == true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Minimalist Header + 2-Mode Switcher (Chat Biasa | Grup)
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.muser_brand_mark),
                        contentDescription = "Muse-R",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Muse-R", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (state.homeMode == HomeMode.CHATS) {
                                "${state.accounts.size} akun tertaut"
                            } else {
                                "${state.groups.size} grup multi-bot"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) onSearchChange("")
                        },
                        modifier = Modifier.testTag("messages_search_button"),
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Cari",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (state.homeMode == HomeMode.CHATS) {
                        IconButton(
                            onClick = onToggleCompactGrid,
                            modifier = Modifier.testTag("home_grid_density_button"),
                        ) {
                            Icon(
                                imageVector = if (state.compactHomeGrid) Icons.Default.GridView else Icons.Default.Apps,
                                contentDescription = if (state.compactHomeGrid) {
                                    "Ubah ke grid 3 kolom"
                                } else {
                                    "Ubah ke grid 5 kolom padat"
                                },
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = {
                                if (state.homeMode == HomeMode.GROUPS) {
                                    onShowCreateGroup()
                                } else {
                                    quickMenuOpen = true
                                }
                            },
                            modifier = Modifier.testTag("messages_add_button"),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = if (state.homeMode == HomeMode.GROUPS) "Buat grup baru" else "Tambah akun atau grup",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = quickMenuOpen,
                            onDismissRequest = { quickMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tambah Akun AI") },
                                leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                                onClick = {
                                    quickMenuOpen = false
                                    onShowAddAccount()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Buat Grup Multi-Bot") },
                                leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null) },
                                onClick = {
                                    quickMenuOpen = false
                                    onShowCreateGroup()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Broadcast Cepat") },
                                leadingIcon = { Icon(Icons.Default.Campaign, contentDescription = null) },
                                onClick = {
                                    quickMenuOpen = false
                                    onOpenBroadcastSettings()
                                },
                            )
                        }
                    }

                    if (state.homeMode == HomeMode.CHATS) {
                        Box {
                            IconButton(
                                onClick = { moreMenuOpen = true },
                                modifier = Modifier.testTag("messages_more_button"),
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "Opsi lainnya",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = moreMenuOpen,
                                onDismissRequest = { moreMenuOpen = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Smart Switch Kuota Tertinggi") },
                                    leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
                                    onClick = {
                                        moreMenuOpen = false
                                        onSmartSwitch()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (state.multiSelectMode) "Keluar Pilih Banyak" else "Pilih Banyak Akun") },
                                    leadingIcon = {
                                        Icon(
                                            if (state.multiSelectMode) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        moreMenuOpen = false
                                        onToggleMultiSelect()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (state.sortRecentFirst) "Urutkan: Muse & Pin" else "Urutkan: Kuota Tertinggi")
                                    },
                                    leadingIcon = { Icon(Icons.Default.SwapVert, contentDescription = null) },
                                    onClick = {
                                        moreMenuOpen = false
                                        onToggleSort()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Sinkronkan Sesi & Kuota Asli") },
                                    leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) },
                                    onClick = {
                                        moreMenuOpen = false
                                        onSyncAllLiveSessions()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Kelola Grup Akun") },
                                    leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                    onClick = {
                                        moreMenuOpen = false
                                        onOpenAccountGroups()
                                    },
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                DropdownMenuItem(
                                    text = { Text("Reset Semua Data Lokal", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        moreMenuOpen = false
                                        confirmResetDialog = true
                                    },
                                )
                            }
                        }
                    }
                }

                // 2-Mode Switcher in Beranda: Chat Biasa <-> Grup
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        HomeModePill(
                            label = "Chat Biasa (${state.accounts.size})",
                            selected = state.homeMode == HomeMode.CHATS,
                            onClick = { onSelectHomeMode(HomeMode.CHATS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_mode_chats"),
                        )
                        HomeModePill(
                            label = "Grup (${state.groups.size})",
                            selected = state.homeMode == HomeMode.GROUPS,
                            onClick = { onSelectHomeMode(HomeMode.GROUPS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_mode_groups"),
                        )
                    }
                }

                AnimatedVisibility(visible = searchOpen) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                if (state.homeMode == HomeMode.CHATS) "Cari akun atau domain web..."
                                else "Cari nama grup atau mode...",
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                            .testTag("messages_search_input"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Multi-Select Batch Action Bar (Chat Biasa mode)
        if (state.homeMode == HomeMode.CHATS && state.multiSelectMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Dipilih: ${state.selectedAccountIds.size} akun",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        TextButton(onClick = onToggleMultiSelect) { Text("Selesai") }
                    }
                    if (state.selectedAccountIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                TextButton(onClick = { batchGroupMenuOpen = true }) { Text("Pindah Grup") }
                                DropdownMenu(
                                    expanded = batchGroupMenuOpen,
                                    onDismissRequest = { batchGroupMenuOpen = false },
                                ) {
                                    state.accountGroups.forEach { g ->
                                        DropdownMenuItem(
                                            text = { Text(g) },
                                            onClick = {
                                                batchGroupMenuOpen = false
                                                onBatchSetGroup(g)
                                            },
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = onBatchToggleLightweight) { Text("Ubah Mode") }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onBatchDelete) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(" Hapus", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        if (state.homeMode == HomeMode.GROUPS) {
            // MODE 2: 3D GROUP OFFICE DASHBOARD (1 large 3D grid per group on phone, 2 large grids on tablet)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val gridColumns = if (maxWidth >= 680.dp) 2 else 1
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_groups_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (filteredGroups.isEmpty()) {
                        item(span = { GridItemSpan(gridColumns) }) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Text("Belum Ada Kantor Grup 3D", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Buat grup multi-bot untuk melihat ruang kerja 3D para agen sesuai mode gantian, pemimpin, atau paralel.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Button(onClick = onShowCreateGroup) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(" Buat Grup Baru")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredGroups, key = { it.id }) { group ->
                            Group3DOfficeCard(
                                group = group,
                                accounts = state.accounts,
                                pendingApprovals = state.pendingApprovals,
                                onOpenGroup = { onOpenGroup(group.id) },
                                onOpenGroupProfile = { onOpenGroupProfile(group.id) },
                                onOpenApprovals = onOpenApprovals,
                                onInspect3D = { inspectingGroupId = group.id },
                            )
                        }
                        item(span = { GridItemSpan(gridColumns) }) {
                            OutlinedButton(
                                onClick = onShowCreateGroup,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_groups_create_button"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Buat Grup Multi-Bot Baru")
                            }
                        }
                    }
                    item(span = { GridItemSpan(gridColumns) }) { Spacer(Modifier.height(12.dp)) }
                }
            }
        } else if (state.compactHomeGrid) {
            // MODE 1B: 5/6-COLUMN DENSE QUOTA-RING GRID (No filter chips; provider headers ONLY if > 1 provider)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (maxWidth >= 520.dp) 6 else 5
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_compact_grid"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (providerSections.isEmpty()) {
                        item {
                            EmptyHomeAccountsCard(
                                hasSearchQuery = state.searchQuery.isNotBlank(),
                                onShowAddAccount = onShowAddAccount,
                                onOpenMaamImport = onOpenMaamImport,
                            )
                        }
                    } else {
                        providerSections.forEach { (platform, accs) ->
                            item(key = "sec_${platform.name}") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (showProviderHeaders) {
                                        ProviderSectionLabel(platform = platform, count = accs.size)
                                    }
                                    val rows = accs.chunked(columns)
                                    rows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            rowItems.forEach { acc ->
                                                QuotaPerimeterContactTile(
                                                    account = acc,
                                                    onClick = {
                                                        if (state.multiSelectMode) onToggleAccountSelect(acc.id)
                                                        else onOpenAccount(acc.id)
                                                    },
                                                    onLongClick = { onEditAccount(acc.id) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("contact_ring_tile_${acc.id}"),
                                                )
                                            }
                                            repeat(columns - rowItems.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // MODE 1A: 3-COLUMN ACCOUNT GRID (No filter chips; Muse first, other providers below ONLY if > 1 provider)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_accounts_grid"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (providerSections.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        EmptyHomeAccountsCard(
                            hasSearchQuery = state.searchQuery.isNotBlank(),
                            onShowAddAccount = onShowAddAccount,
                            onOpenMaamImport = onOpenMaamImport,
                        )
                    }
                } else {
                    providerSections.forEachIndexed { sectionIndex, (platform, accs) ->
                        if (showProviderHeaders) {
                            item(
                                key = "header_${platform.name}",
                                span = { GridItemSpan(3) },
                            ) {
                                Box(
                                    modifier = Modifier.padding(
                                        top = if (sectionIndex == 0) 0.dp else 8.dp,
                                        bottom = 2.dp,
                                    ),
                                ) {
                                    ProviderSectionLabel(platform = platform, count = accs.size)
                                }
                            }
                        }
                        items(accs, key = { it.id }) { acc ->
                            HomeAccountGridCard(
                                account = acc,
                                multiSelectMode = state.multiSelectMode,
                                selected = acc.id in state.selectedAccountIds,
                                onClick = {
                                    if (state.multiSelectMode) onToggleAccountSelect(acc.id)
                                    else onOpenAccount(acc.id)
                                },
                                onLongClick = { onEditAccount(acc.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    val inspectingGroup = inspectingGroupId?.let { id -> state.groups.find { it.id == id } }
    if (inspectingGroup != null) {
        Office3DInspectorDialog(
            group = inspectingGroup,
            accounts = state.accounts,
            pendingApprovals = state.pendingApprovals,
            onDismiss = { inspectingGroupId = null },
            onOpenGroup = { onOpenGroup(inspectingGroup.id) },
            onOpenGroupProfile = { onOpenGroupProfile(inspectingGroup.id) },
            onOpenApprovals = onOpenApprovals,
            onChangeWorkflowMode = { mode -> onUpdateGroupWorkflowMode(inspectingGroup.id, mode) },
            onAdjustSubAgents = { delta -> onAdjustGroupSubAgents(inspectingGroup.id, delta) },
        )
    }

    if (confirmResetDialog) {
        AlertDialog(
            onDismissRequest = { confirmResetDialog = false },
            title = { Text("Reset Semua Data Lokal?") },
            text = {
                Text("Semua akun, grup, Space, Artifacts, dan cookie sesi yang tersimpan di perangkat ini akan dihapus. Pastikan Anda sudah mengekspor backup .maam bila perlu.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetDialog = false
                        onClearDemoData()
                    },
                ) {
                    Text("Hapus Semua", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun ProviderSectionLabel(
    platform: AiPlatform,
    count: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(platform.accent),
        )
        Text(
            text = platform.displayName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyHomeAccountsCard(
    hasSearchQuery: Boolean,
    onShowAddAccount: () -> Unit,
    onOpenMaamImport: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.muser_brand_mark),
                contentDescription = "Muse-R",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Text(
                text = if (hasSearchQuery) "Akun tidak ditemukan" else "Selamat Datang di Muse-R",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (hasSearchQuery) {
                    "Coba kata kunci lain atau tautkan akun AI baru."
                } else {
                    "Tautkan akun Muse atau platform AI lainnya dalam sesi terisolasi, atau pulihkan data & cookie dari berkas backup .maam Anda."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onShowAddAccount,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("welcome_add_account_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Tambah Akun & Login")
            }
            if (!hasSearchQuery) {
                OutlinedButton(
                    onClick = onOpenMaamImport,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_import_maam_button"),
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Impor Backup .maam")
                }
            }
        }
    }
}

@Composable
private fun HomeModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        tonalElevation = if (selected) 2.dp else 0.dp,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAccountGridCard(
    account: AiAccount,
    multiSelectMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("account_grid_card_${account.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                QuotaPerimeterAvatarFrame(
                    account = account,
                    boxSize = 62.dp,
                    innerAvatarSize = 48.dp,
                    cornerRadius = 17.dp,
                    strokeWidth = 3.2.dp,
                )

                if (multiSelectMode) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                } else if (account.unreadCount > 0) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Text("${account.unreadCount}")
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${account.platform.shortDomain} · ${account.quotaPercent}%",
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

@Composable
fun GroupSummaryCard(
    group: GroupChat,
    onClick: () -> Unit,
) {
    val accent = GroupAccentPalette[group.accentIndex % GroupAccentPalette.size]
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group_card_${group.id}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MuseAvatarBox(
                label = group.name,
                accent = accent,
                avatarUri = group.avatarUri,
                size = 48.dp,
                cornerRadius = 15.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = group.workflowMode.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = group.messages.lastOrNull()?.let { "${it.senderName}: ${it.content}" }
                        ?: "${group.memberIds.size} bot siap berkolaborasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StatusMiniChip(text: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.12f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
