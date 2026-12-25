package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AiAccount
import com.example.model.DiehaoUiState
import com.example.model.GroupChat
import com.example.model.GroupMessage
import com.example.model.PromptTemplate
import com.example.model.QuickNote
import com.example.ui.components.GroupAccentPalette
import com.example.ui.components.MuseAvatarBox
import com.example.ui.theme.ToneColors

private const val STUDIO_WORKFLOW_TEMPLATE =
    "Tolong buatkan alur kerja Creative Studio Muse-R dalam format JSON:\n```diehao-workflow\n{\"name\":\"Workflow Baru\",\"nodes\":[{\"key\":\"n1\",\"kind\":\"text\",\"title\":\"Naskah\"},{\"key\":\"n2\",\"kind\":\"ai_image\",\"title\":\"Gambar\"},{\"key\":\"n3\",\"kind\":\"export\",\"title\":\"Ekspor\"}],\"edges\":[{\"from\":\"n1\",\"to\":\"n2\"},{\"from\":\"n2\",\"to\":\"n3\"}]}\n```\nKebutuhan saya: "

@Composable
fun GroupsListScreen(
    state: DiehaoUiState,
    onOpenGroup: (String) -> Unit,
    onShowCreateGroup: () -> Unit,
    onOpenApprovals: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Grup", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${state.groups.size} ruang diskusi multi-bot",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ApprovalBellButton(
                    count = state.pendingApprovalCount,
                    onClick = onOpenApprovals,
                    testTagName = "groups_approvals_button",
                )
                IconButton(
                    onClick = onShowCreateGroup,
                    modifier = Modifier.testTag("groups_create_button"),
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Buat grup baru",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.groups, key = { it.id }) { group ->
                GroupSummaryCard(group = group, onClick = { onOpenGroup(group.id) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    group: GroupChat,
    accounts: List<AiAccount>,
    templates: List<PromptTemplate>,
    notes: List<QuickNote>,
    pendingApprovalCount: Int,
    onBack: () -> Unit,
    onOpenGroupProfile: () -> Unit,
    onOpenApprovals: () -> Unit,
    onSendMessage: (String, String?, String?) -> Unit,
    onToggleTarget: (String) -> Unit,
    onClearTargets: () -> Unit,
    onPinMessage: (String) -> Unit,
    onSaveMessageAsArtifact: (GroupMessage) -> Unit,
) {
    BackHandler { onBack() }

    var draft by remember(group.id) { mutableStateOf("") }
    var quoteTarget by remember(group.id) { mutableStateOf<GroupMessage?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var composerTrayOpen by remember { mutableStateOf(false) }
    var mentionPickerOpen by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }

    val attachFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "lampiran.file" } ?: "lampiran.file"
            onSendMessage(draft.ifBlank { "Mengirim file $fileName" }, quoteTarget?.let { "${it.senderName}: ${it.content.take(70)}" }, fileName)
            draft = ""
            quoteTarget = null
            composerTrayOpen = false
        }
    }

    val members = remember(group.memberIds, accounts) {
        group.memberIds.mapNotNull { id -> accounts.find { it.id == id } }
    }
    val visibleMessages = remember(group.messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) group.messages else group.messages.filter {
            it.content.lowercase().contains(q) || it.senderName.lowercase().contains(q)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val groupAccent = GroupAccentPalette[group.accentIndex % GroupAccentPalette.size]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // 1. Ultra-Simple Group Header: ← | [Photo + Name -> Tap for Group Profile & All Settings] | 🔍 | Approvals
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("group_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }

                    // Tapping group photo or name opens Group Profile (where turn-taking, leader, skills, members live!)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenGroupProfile)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("group_header_profile_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MuseAvatarBox(
                            label = group.name,
                            accent = groupAccent,
                            avatarUri = group.avatarUri,
                            size = 40.dp,
                            cornerRadius = 13.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${members.size} bot · ${group.workflowMode.shortLabel} · Ketuk profil",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        modifier = Modifier.testTag("group_search_button"),
                    ) {
                        Icon(
                            if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Cari pesan grup",
                        )
                    }

                    if (pendingApprovalCount > 0) {
                        ApprovalBellButton(
                            count = pendingApprovalCount,
                            onClick = onOpenApprovals,
                            testTagName = "group_approvals_button",
                        )
                    }
                }

                AnimatedVisibility(visible = searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari isi obrolan grup...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // 2. Clean Message Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (visibleMessages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Ruang diskusi siap.\nKetuk foto grup di atas untuk pengaturan, atau tekan @ untuk tag bot.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(visibleMessages, key = { it.id }) { msg ->
                    GroupMessageBubble(
                        message = msg,
                        onReply = { quoteTarget = msg },
                        onPin = { onPinMessage(msg.id) },
                        onSaveArtifact = { onSaveMessageAsArtifact(msg) },
                    )
                }
            }
        }

        // 3. Minimal Bottom Area: '@' Bot Mention Button (Top-Left of Input) + Popup Bot Picker + Capsule Input
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Bot Mention Popup triggered by the '@' button on the top-left of the chat box
                AnimatedVisibility(visible = mentionPickerOpen) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_mention_bot_picker"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Tag Bot di Grup",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (group.selectedTargetIds.isNotEmpty()) {
                                    TextButton(onClick = onClearTargets) {
                                        Text("Reset Semua", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(members, key = { it.id }) { bot ->
                                    val tagged = bot.id in group.selectedTargetIds
                                    Surface(
                                        onClick = {
                                            onToggleTarget(bot.id)
                                            val tagToken = "@${bot.name}"
                                            if (!draft.contains(tagToken, ignoreCase = true)) {
                                                draft = if (draft.isBlank()) "$tagToken " else "$draft $tagToken "
                                            }
                                            mentionPickerOpen = false
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (tagged) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (tagged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier.testTag("mention_bot_${bot.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            MuseAvatarBox(
                                                label = bot.name,
                                                accent = bot.platform.accent,
                                                avatarUri = bot.avatarUri,
                                                size = 26.dp,
                                                cornerRadius = 8.dp,
                                            )
                                            Text(
                                                text = "@${bot.name}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (tagged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Top-left '@' trigger right above the chat input box + active tagged bot indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = { mentionPickerOpen = !mentionPickerOpen },
                        shape = RoundedCornerShape(999.dp),
                        color = if (mentionPickerOpen || group.selectedTargetIds.isNotEmpty()) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (mentionPickerOpen || group.selectedTargetIds.isNotEmpty()) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier.testTag("group_at_mention_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AlternateEmail,
                                contentDescription = "Tag bot",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (group.selectedTargetIds.isEmpty()) "Tag Bot" else "${group.selectedTargetIds.size} Bot ditag",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = quoteTarget != null) {
                    val quoted = quoteTarget
                    if (quoted != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Membalas ${quoted.senderName}: ${quoted.content.take(70)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { quoteTarget = null }) {
                                    Icon(Icons.Default.Close, contentDescription = "Batal kutip", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Expandable '+' Composer Tray (Attach File -> saves to Artifacts, Template, Notes, Workflow)
                AnimatedVisibility(visible = composerTrayOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ComposerTrayTile(
                                icon = Icons.Default.AttachFile,
                                label = "Kirim File",
                                onClick = { attachFileLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f),
                            )
                            ComposerTrayTile(
                                icon = Icons.Default.AutoAwesome,
                                label = "Template",
                                onClick = {
                                    composerTrayOpen = false
                                    showTemplatesSheet = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ComposerTrayTile(
                                icon = Icons.Default.NoteAlt,
                                label = "Catatan",
                                onClick = {
                                    composerTrayOpen = false
                                    showNotesSheet = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ComposerTrayTile(
                                icon = Icons.Default.AccountTree,
                                label = "Workflow ✨",
                                onClick = {
                                    draft = if (draft.isBlank()) STUDIO_WORKFLOW_TEMPLATE else "$draft\n\n$STUDIO_WORKFLOW_TEMPLATE"
                                    composerTrayOpen = false
                                },
                                modifier = Modifier.weight(1f).testTag("group_workflow_prompt_tile"),
                            )
                        }
                    }
                }

                // Capsule Composer Bar
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { composerTrayOpen = !composerTrayOpen },
                            modifier = Modifier.testTag("group_composer_plus_button"),
                        ) {
                            Icon(
                                imageVector = if (composerTrayOpen) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = "Alat input tambahan",
                                tint = if (composerTrayOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    "Tulis pesan ke grup...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("group_message_input"),
                        )

                        IconButton(
                            onClick = {
                                if (draft.isNotBlank()) {
                                    val replyPreview = quoteTarget?.let { "${it.senderName}: ${it.content.take(70)}" }
                                    onSendMessage(draft, replyPreview, null)
                                    draft = ""
                                    quoteTarget = null
                                    composerTrayOpen = false
                                    mentionPickerOpen = false
                                }
                            },
                            enabled = draft.isNotBlank(),
                            modifier = Modifier.testTag("group_send_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (draft.isNotBlank()) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Kirim",
                                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTemplatesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTemplatesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Sisipkan Template Prompt", style = MaterialTheme.typography.titleMedium)
                templates.forEach { tpl ->
                    Surface(
                        onClick = {
                            draft = if (draft.isBlank()) tpl.body else "$draft\n${tpl.body}"
                            showTemplatesSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${tpl.shortcut} · ${tpl.title}", style = MaterialTheme.typography.titleSmall)
                            Text(tpl.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showNotesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Sisipkan Catatan", style = MaterialTheme.typography.titleMedium)
                notes.forEach { note ->
                    Surface(
                        onClick = {
                            draft = if (draft.isBlank()) note.preview else "$draft\n${note.preview}"
                            showNotesSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(note.title, style = MaterialTheme.typography.titleSmall)
                            Text(note.preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupMessageBubble(
    message: GroupMessage,
    onReply: () -> Unit,
    onPin: () -> Unit,
    onSaveArtifact: () -> Unit,
) {
    val isUser = message.senderPlatform == null && message.senderName == "Anda"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (!isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = message.senderPlatform?.accent ?: MaterialTheme.colorScheme.primary,
                )
                if (message.roleBadge != null) {
                    StatusMiniChip(
                        text = message.roleBadge,
                        tint = message.senderPlatform?.accent ?: ToneColors.Slate,
                    )
                }
                if (message.pinnedToContext) {
                    StatusMiniChip(text = "Konteks", tint = ToneColors.Emerald)
                }
                Text(
                    text = message.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = if (isUser) 18.dp else 6.dp,
                topEnd = if (isUser) 6.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (message.replyToPreview != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = "↪ ${message.replyToPreview}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (message.attachmentName != null) {
                    StatusMiniChip(text = "📎 ${message.attachmentName}", tint = if (isUser) Color.White else ToneColors.Indigo)
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onReply) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Kutip & balas pesan",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!message.pinnedToContext) {
                IconButton(onClick = onPin) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "Sematkan ke konteks bersama",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onSaveArtifact) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = "Simpan ke Artifacts",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ComposerTrayTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ApprovalBellButton(
    count: Int,
    onClick: () -> Unit,
    testTagName: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTagName),
    ) {
        BadgedBox(
            badge = {
                if (count > 0) {
                    Badge(
                        containerColor = ToneColors.Rose,
                        contentColor = Color.White,
                    ) {
                        Text(if (count > 99) "99+" else "$count")
                    }
                }
            },
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = if (count > 0) "$count permintaan approval" else "Notifikasi approval",
                tint = if (count > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CreateGroupDialog(
    accounts: List<AiAccount>,
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>, String?, Int) -> Unit,
) {
    var groupName by remember { mutableStateOf("") }
    var pickedIds by remember { mutableStateOf(accounts.take(3).map { it.id }.toSet()) }
    var avatarUri by remember { mutableStateOf<String?>(null) }
    var accentIndex by remember { mutableIntStateOf(0) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) avatarUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Grup Baru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        MuseAvatarBox(
                            label = groupName.ifBlank { "GR" },
                            accent = GroupAccentPalette[accentIndex],
                            avatarUri = avatarUri,
                            size = 58.dp,
                            cornerRadius = 18.dp,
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
                                contentDescription = "Pilih foto grup",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(4.dp).size(13.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Foto / Warna Grup", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GroupAccentPalette.forEachIndexed { idx, color ->
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .then(
                                            if (accentIndex == idx) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier,
                                        )
                                        .clickable { accentIndex = idx },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (accentIndex == idx) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Nama Grup") },
                    placeholder = { Text("mis. Tim Riset & Desain") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Pilih anggota bot:", style = MaterialTheme.typography.labelMedium)
                accounts.forEach { acc ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = acc.id in pickedIds,
                            onCheckedChange = { checked ->
                                pickedIds = if (checked) pickedIds + acc.id else pickedIds - acc.id
                            },
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${acc.name} (${acc.platform.displayName})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(groupName, pickedIds.toList(), avatarUri, accentIndex) }) {
                Text("Buat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}
