package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalHistoryItem
import com.example.model.ApprovalKind
import com.example.model.ApprovalStatus
import com.example.model.PendingApproval
import com.example.ui.theme.ToneColors

@Composable
fun ApprovalsScreen(
    approvals: List<PendingApproval>,
    history: List<ApprovalHistoryItem>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onTakeOver: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Menunggu, 1 = Riwayat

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
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Approval", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (approvals.isEmpty()) {
                                "Semua izin & take over aman"
                            } else {
                                "${approvals.size} permintaan menunggu tindakan Anda"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selectedSection == 1 && history.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("approvals_clear_history_button"),
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Bersihkan riwayat",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Segmented Switch: Menunggu | Riwayat
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ApprovalSegmentButton(
                            label = "Menunggu (${approvals.size})",
                            selected = selectedSection == 0,
                            onClick = { selectedSection = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("approval_tab_pending"),
                        )
                        ApprovalSegmentButton(
                            label = "Riwayat (${history.size})",
                            selected = selectedSection == 1,
                            onClick = { selectedSection = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("approval_tab_history"),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedSection == 0) {
                if (approvals.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ToneColors.Emerald.copy(alpha = 0.09f),
                            border = BorderStroke(1.dp, ToneColors.Emerald.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = ToneColors.Emerald,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text("Tidak Ada Antrean", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Permintaan izin tool, Take Over sesi web, atau verifikasi akun akan langsung muncul di sini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(approvals, key = { it.id }) { item ->
                        PendingApprovalCard(
                            item = item,
                            onApprove = { onApprove(item.id) },
                            onReject = { onReject(item.id) },
                            onTakeOver = { onTakeOver(item.id) },
                        )
                    }
                }
            } else {
                if (history.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp),
                                )
                                Text("Riwayat Masih Kosong", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Semua approval atau take over yang sudah Anda tangani akan tercatat di sini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(history, key = { it.id }) { record ->
                        val statusTone = when (record.status) {
                            ApprovalStatus.APPROVED -> ToneColors.Emerald
                            ApprovalStatus.REJECTED -> ToneColors.Rose
                            ApprovalStatus.TAKEN_OVER -> ToneColors.Amber
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StatusMiniChip(text = record.status.label, tint = statusTone)
                                    StatusMiniChip(text = record.accountName, tint = record.platform.accent)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = record.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(record.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${record.kind.label} · ${record.platform.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ApprovalSegmentButton(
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
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PendingApprovalCard(
    item: PendingApproval,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onTakeOver: () -> Unit,
) {
    val badgeTone = when (item.kind) {
        ApprovalKind.APPROVAL -> ToneColors.Indigo
        ApprovalKind.TAKEOVER -> ToneColors.Amber
        ApprovalKind.CAPTCHA -> ToneColors.Rose
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("approval_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusMiniChip(text = item.kind.label, tint = badgeTone)
                StatusMiniChip(text = item.accountName, tint = item.platform.accent)
                Spacer(Modifier.weight(1f))
                Text(
                    text = item.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.kind == ApprovalKind.TAKEOVER || item.kind == ApprovalKind.CAPTCHA) {
                    Button(
                        onClick = onTakeOver,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Take Over")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(0.7f),
                    ) {
                        Text("Abaikan")
                    }
                } else {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Setujui")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Tolak")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalsBottomSheet(
    approvals: List<PendingApproval>,
    onDismiss: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onTakeOver: (String) -> Unit,
) {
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
            Column {
                Text("Approval & Take Over", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (approvals.isEmpty()) "Semua permintaan sudah ditangani"
                    else "${approvals.size} permintaan menunggu tindakan Anda",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (approvals.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ToneColors.Emerald.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ToneColors.Emerald.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ToneColors.Emerald)
                        Text(
                            text = "Tidak ada permintaan approval atau take over saat ini.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                approvals.forEach { item ->
                    PendingApprovalCard(
                        item = item,
                        onApprove = { onApprove(item.id) },
                        onReject = { onReject(item.id) },
                        onTakeOver = {
                            onTakeOver(item.id)
                            onDismiss()
                        },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
