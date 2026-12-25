package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AiAccount
import com.example.model.GroupChat
import com.example.model.WorkflowMode
import com.example.ui.components.GroupAccentPalette
import com.example.ui.components.MuseAvatarBox
import com.example.ui.theme.ToneColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupProfileScreen(
    group: GroupChat,
    allAccounts: List<AiAccount>,
    onBack: () -> Unit,
    onEditGroup: (String, List<String>, String?, Int?) -> Unit,
    onUpdateGroupAvatar: (String?, Int?) -> Unit,
    onUpdateWorkflow: (WorkflowMode?, Int?, Int?, Boolean?, Boolean?, String?) -> Unit,
    onUpdateSharedContext: (String) -> Unit,
    onAddSharedSkill: (String, String) -> Unit,
    onToggleSharedSkill: (String) -> Unit,
    onDeleteSharedSkill: (String) -> Unit,
    onNewTopic: (Boolean) -> Unit,
    onClearMessages: () -> Unit,
    onPinConclusion: () -> Unit,
    onDeleteGroup: () -> Unit,
) {
    BackHandler { onBack() }

    var nameDraft by remember(group.id, group.name) { mutableStateOf(group.name) }
    var pickedMembers by remember(group.id, group.memberIds) { mutableStateOf(group.memberIds.toSet()) }
    var contextDraft by remember(group.id, group.sharedContext) { mutableStateOf(group.sharedContext) }
    var skillName by remember { mutableStateOf("") }
    var skillPrompt by remember { mutableStateOf("") }
    var showAddSkill by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var selectedAccent by remember(group.id, group.accentIndex) {
        mutableIntStateOf(group.accentIndex % GroupAccentPalette.size)
    }

    val members = remember(group.memberIds, allAccounts) {
        group.memberIds.mapNotNull { id -> allAccounts.find { it.id == id } }
    }

    val pickGroupPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onUpdateGroupAvatar(uri.toString(), selectedAccent)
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
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("group_profile_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke chat grup")
                    }
                    Text(
                        text = "Profil & Pengaturan Grup",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Group Photo + Name Identity Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            MuseAvatarBox(
                                label = group.name,
                                accent = GroupAccentPalette[selectedAccent],
                                avatarUri = group.avatarUri,
                                size = 82.dp,
                                cornerRadius = 24.dp,
                                modifier = Modifier.clickable {
                                    pickGroupPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            )
                            Surface(
                                onClick = {
                                    pickGroupPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("group_profile_pick_photo"),
                            ) {
                                Box(modifier = Modifier.padding(7.dp)) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Ganti foto grup",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        // Preset accent palette
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GroupAccentPalette.forEachIndexed { idx, color ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .then(
                                            if (selectedAccent == idx) {
                                                Modifier.border(2.5.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable {
                                            selectedAccent = idx
                                            onUpdateGroupAvatar(group.avatarUri, idx)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selectedAccent == idx) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = { Text("Nama Grup") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = {
                                onEditGroup(nameDraft, pickedMembers.toList(), group.avatarUri, selectedAccent)
                            },
                            enabled = nameDraft.isNotBlank() && pickedMembers.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Simpan Profil & Anggota")
                        }
                    }
                }
            }

            // 2. Workflow Mode, Turn-Taking & Leader (Pemimpin) Settings
            item {
                ProfileSectionCard(title = "Alur Kolaborasi, Gantian & Pemimpin") {
                    WorkflowMode.entries.forEach { mode ->
                        val selected = group.workflowMode == mode
                        Surface(
                            onClick = { onUpdateWorkflow(mode, null, null, null, null, null) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_profile_mode_${mode.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = mode.fullLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (group.workflowMode == WorkflowMode.RELAY) {
                        ProfileStepperRow(
                            label = "Batas Oper Estafet (Hop)",
                            value = group.relayHops,
                            onMinus = { onUpdateWorkflow(null, group.relayHops - 1, null, null, null, null) },
                            onPlus = { onUpdateWorkflow(null, group.relayHops + 1, null, null, null, null) },
                        )
                    }

                    if (group.workflowMode == WorkflowMode.COMMANDER) {
                        Text(
                            text = "Pilih Bot Pemimpin / Komandan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            members.forEach { m ->
                                val isLeader = (group.commanderMemberId ?: members.firstOrNull()?.id) == m.id
                                FilterChip(
                                    selected = isLeader,
                                    onClick = { onUpdateWorkflow(null, null, null, null, null, m.id) },
                                    label = { Text(m.name) },
                                )
                            }
                        }
                        ProfileStepperRow(
                            label = "Jumlah Ronde Pemimpin",
                            value = group.commanderRounds,
                            onMinus = { onUpdateWorkflow(null, null, group.commanderRounds - 1, null, null, null) },
                            onPlus = { onUpdateWorkflow(null, null, group.commanderRounds + 1, null, null, null) },
                        )
                    }

                    ProfileToggleRow(
                        label = "Anggota saling lihat balasan bot lain",
                        checked = group.membersSeePeerReplies,
                        onCheckedChange = { onUpdateWorkflow(null, null, null, it, null, null) },
                    )
                    ProfileToggleRow(
                        label = "Izinkan gantian revisi berulang",
                        checked = group.allowRevisionLoop,
                        onCheckedChange = { onUpdateWorkflow(null, null, null, null, it, null) },
                    )
                }
            }

            // 3. Members Management
            item {
                ProfileSectionCard(title = "Anggota Bot (${pickedMembers.size} dipilih)") {
                    allAccounts.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                checked = acc.id in pickedMembers,
                                onCheckedChange = { checked ->
                                    pickedMembers = if (checked) pickedMembers + acc.id else pickedMembers - acc.id
                                },
                            )
                            MuseAvatarBox(
                                label = acc.name,
                                accent = acc.platform.accent,
                                avatarUri = acc.avatarUri,
                                size = 34.dp,
                                cornerRadius = 10.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${acc.platform.displayName} · Kuota ${acc.quotaPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Shared Context & Skills
            item {
                ProfileSectionCard(title = "Konteks Bersama & Shared Skills") {
                    OutlinedTextField(
                        value = contextDraft,
                        onValueChange = { contextDraft = it },
                        label = { Text("Konteks bersama grup") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onUpdateSharedContext(contextDraft) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Simpan Konteks Bersama")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Shared Skills (${group.activeSkillsCount}/${group.sharedSkills.size})", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { showAddSkill = !showAddSkill }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(if (showAddSkill) " Tutup" else " Tambah Skill")
                        }
                    }

                    if (showAddSkill) {
                        OutlinedTextField(
                            value = skillName,
                            onValueChange = { skillName = it },
                            label = { Text("Nama Skill") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = skillPrompt,
                            onValueChange = { skillPrompt = it },
                            label = { Text("Instruksi Skill") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                onAddSharedSkill(skillName, skillPrompt)
                                skillName = ""
                                skillPrompt = ""
                                showAddSkill = false
                            },
                            enabled = skillName.isNotBlank() && skillPrompt.isNotBlank(),
                        ) {
                            Text("Simpan Skill")
                        }
                    }

                    group.sharedSkills.forEach { sk ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Switch(
                                    checked = sk.enabled,
                                    onCheckedChange = { onToggleSharedSkill(sk.id) },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sk.name, style = MaterialTheme.typography.titleSmall)
                                    Text(sk.prompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteSharedSkill(sk.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus skill", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // 5. Room Actions & Danger Zone
            item {
                ProfileSectionCard(title = "Tindakan Ruang Grup") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onNewTopic(true) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Topik Baru")
                        }
                        OutlinedButton(onClick = onPinConclusion, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Sematkan")
                        }
                    }
                    OutlinedButton(onClick = onClearMessages, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Bersihkan Riwayat Pesan Lokal")
                    }
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Hapus Grup Ini")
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
                                Text("Yakin hapus grup permanen?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                Row {
                                    TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
                                    TextButton(onClick = onDeleteGroup) {
                                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun ProfileStepperRow(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onMinus) { Text("-") }
            Text("$value", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = onPlus) { Text("+") }
        }
    }
}

@Composable
private fun ProfileToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
