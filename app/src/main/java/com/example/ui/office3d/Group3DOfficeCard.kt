package com.example.ui.office3d

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AiAccount
import com.example.model.GroupChat
import com.example.model.PendingApproval
import com.example.model.WorkflowMode
import com.example.ui.components.GroupAccentPalette
import com.example.ui.components.MuseAvatarBox
import com.example.ui.theme.ToneColors

@Composable
fun Group3DOfficeCard(
    group: GroupChat,
    accounts: List<AiAccount>,
    pendingApprovals: List<PendingApproval>,
    onOpenGroup: () -> Unit,
    onOpenGroupProfile: () -> Unit,
    onOpenApprovals: () -> Unit,
    onInspect3D: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = GroupAccentPalette[group.accentIndex % GroupAccentPalette.size]
    val darkSurface = isSystemInDarkTheme()

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var turnTick by remember { mutableIntStateOf(0) }
    var yawDeg by remember { mutableFloatStateOf(36f) }

    LaunchedEffect(group.id) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                val elapsed = (frameNanos - startNanos) / 1_000_000_000f
                animTimeSec = elapsed
                val nextTick = (elapsed / 4.8f).toInt()
                if (nextTick != turnTick) {
                    turnTick = nextTick
                }
            }
        }
    }

    val scene = remember(group, accounts, pendingApprovals, accent, turnTick) {
        buildGroupOfficeScene(
            group = group,
            accounts = accounts,
            pendingApprovals = pendingApprovals,
            accentColor = accent,
            turnTick = turnTick,
        )
    }

    val activityCounts = remember(scene.actors) {
        scene.actors.groupingBy { it.activity }.eachCount()
    }

    val viewportHeight = if (scene.actors.size >= 13) 284.dp else 256.dp

    Surface(
        onClick = onOpenGroup,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (scene.pendingApprovalCount > 0) 1.5.dp else 1.dp,
            color = if (scene.pendingApprovalCount > 0) {
                ToneColors.Rose.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("group_3d_card_${group.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Large 3D Isometric Office Viewport (supports subtle horizontal drag-to-orbit!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .pointerInput(group.id) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            yawDeg = (yawDeg + dragAmount * 0.22f).coerceIn(-25f, 95f)
                        }
                    },
            ) {
                Office3DCanvas(
                    scene = scene,
                    animTimeSec = animTimeSec,
                    yawDeg = yawDeg,
                    pitchDeg = 34f,
                    isDarkSurface = darkSurface,
                    modifier = Modifier.fillMaxSize(),
                )

                // Top-left floating studio pill: Workflow Mode + Dynamic Office Tier
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0B1020),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ViewInAr,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${group.workflowMode.shortLabel} · ${scene.floorSpec.tier.title}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }

                // Top-right floating actions: Needs Approval alert badge + Expand 3D Studio
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (scene.pendingApprovalCount > 0) {
                        Surface(
                            onClick = onOpenApprovals,
                            shape = RoundedCornerShape(999.dp),
                            color = ToneColors.Rose,
                            modifier = Modifier.testTag("group_3d_approval_btn_${group.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PanTool,
                                    contentDescription = "Butuh Approval",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${scene.pendingApprovalCount} Tolong!",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onInspect3D,
                        modifier = Modifier.testTag("group_3d_expand_${group.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xB80B1020)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Perbesar ruangan 3D ${group.name}",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // Bottom live activity ticker pills
                LazyRow(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val orderedStates = listOf(
                        AgentActivity.WORKING,
                        AgentActivity.NEEDS_APPROVAL,
                        AgentActivity.COFFEE,
                        AgentActivity.PLAYING,
                        AgentActivity.SLEEPING,
                    ).filter { (activityCounts[it] ?: 0) > 0 }

                    items(orderedStates, key = { it.name }) { activity ->
                        val cnt = activityCounts[activity] ?: 0
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xBF0B1020),
                            border = BorderStroke(1.dp, activity.badgeColor.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(activity.badgeColor),
                                )
                                Text(
                                    text = "$cnt ${activity.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Clean Editorial Group Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MuseAvatarBox(
                    label = group.name,
                    accent = accent,
                    avatarUri = group.avatarUri,
                    size = 44.dp,
                    cornerRadius = 14.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "${scene.actors.size} agen",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Text(
                        text = group.messages.lastOrNull()?.let { "${it.senderName}: ${it.content}" }
                            ?: "Ketuk untuk mulai kolaborasi tim 3D",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onOpenGroupProfile,
                    modifier = Modifier.testTag("group_3d_settings_${group.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Atur mode dan profil ${group.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun Office3DInspectorDialog(
    group: GroupChat,
    accounts: List<AiAccount>,
    pendingApprovals: List<PendingApproval>,
    onDismiss: () -> Unit,
    onOpenGroup: () -> Unit,
    onOpenGroupProfile: () -> Unit,
    onOpenApprovals: () -> Unit,
    onChangeWorkflowMode: (WorkflowMode) -> Unit,
    onAdjustSubAgents: (Int) -> Unit,
) {
    val accent = GroupAccentPalette[group.accentIndex % GroupAccentPalette.size]
    val darkSurface = isSystemInDarkTheme()

    var animTimeSec by remember { mutableFloatStateOf(0f) }
    var turnTick by remember { mutableIntStateOf(0) }
    var yawDeg by remember { mutableFloatStateOf(36f) }
    var pitchDeg by remember { mutableFloatStateOf(34f) }
    var zoomLevel by remember { mutableFloatStateOf(1.06f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedActorId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(group.id) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                val elapsed = (frameNanos - startNanos) / 1_000_000_000f
                animTimeSec = elapsed
                val nextTick = (elapsed / 4.2f).toInt()
                if (nextTick != turnTick) {
                    turnTick = nextTick
                }
            }
        }
    }

    val scene = remember(group, accounts, pendingApprovals, accent, turnTick) {
        buildGroupOfficeScene(
            group = group,
            accounts = accounts,
            pendingApprovals = pendingApprovals,
            accentColor = accent,
            turnTick = turnTick,
        )
    }

    val selectedActor = scene.actors.find { it.accountId == selectedActorId }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${scene.floorSpec.tier.title} · ${scene.actors.size} agen · Cubit zoom & geser putar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            yawDeg = 36f
                            pitchDeg = 34f
                            zoomLevel = 1.06f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.testTag("inspector_3d_reset_camera"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset sudut dan zoom 3D",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("inspector_3d_close"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup tampilan 3D",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Full 360° Interactive Orbit + Pinch-Zoom + Pan Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                if (zoom != 1f) {
                                    zoomLevel = (zoomLevel * zoom).coerceIn(0.75f, 2.5f)
                                }
                                if (zoomLevel > 1.25f) {
                                    // Pan smoothly across large 20+ agent campus when zoomed in
                                    panOffset = Offset(
                                        x = (panOffset.x + pan.x).coerceIn(-360f, 360f),
                                        y = (panOffset.y + pan.y).coerceIn(-280f, 280f),
                                    )
                                } else {
                                    yawDeg = (yawDeg + pan.x * 0.35f) % 360f
                                    pitchDeg = (pitchDeg + pan.y * 0.22f).coerceIn(18f, 54f)
                                }
                            }
                        },
                ) {
                    Office3DCanvas(
                        scene = scene,
                        animTimeSec = animTimeSec,
                        yawDeg = yawDeg,
                        pitchDeg = pitchDeg,
                        zoomMultiplier = zoomLevel,
                        panOffset = panOffset,
                        isDarkSurface = darkSurface,
                        selectedActorId = selectedActorId,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Floating Zoom Controls (accessible 48.dp touch targets)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = { zoomLevel = (zoomLevel + 0.3f).coerceAtMost(2.5f) },
                            modifier = Modifier.testTag("inspector_3d_zoom_in"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xC20B1020)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Perbesar kantor 3D", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(
                            onClick = {
                                zoomLevel = (zoomLevel - 0.3f).coerceAtLeast(0.75f)
                                if (zoomLevel <= 1.15f) panOffset = Offset.Zero
                            },
                            modifier = Modifier.testTag("inspector_3d_zoom_out"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xC20B1020)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Perkecil kantor 3D", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Live Mode Switcher + Squad Scale Stepper (supports up to 30 agents!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Tata Ruang & Kapasitas (${scene.actors.size} agen)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IconButton(
                                onClick = { onAdjustSubAgents(-2) },
                                enabled = group.subAgents.isNotEmpty(),
                                modifier = Modifier.testTag("inspector_subagent_remove"),
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Kurangi sub-agen", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "+/- Tim",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = { onAdjustSubAgents(2) },
                                enabled = scene.actors.size < 30,
                                modifier = Modifier.testTag("inspector_subagent_add"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah sub-agen", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WorkflowMode.entries, key = { it.name }) { mode ->
                            val isSelected = group.workflowMode == mode
                            Surface(
                                onClick = { onChangeWorkflowMode(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.testTag("inspector_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    // Agent Roster Chips (tap to highlight agent in 3D room)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(scene.actors, key = { it.accountId }) { actor ->
                            val active = actor.accountId == selectedActorId
                            Surface(
                                onClick = { selectedActorId = if (active) null else actor.accountId },
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) actor.accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) actor.accentColor else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(actor.activity.badgeColor),
                                    )
                                    Text(
                                        text = actor.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "· ${actor.activity.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (selectedActor != null && selectedActor.activity == AgentActivity.NEEDS_APPROVAL) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ToneColors.Rose.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ToneColors.Rose.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.PanTool, contentDescription = null, tint = ToneColors.Rose, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${selectedActor.name}: \"${selectedActor.speechBubble ?: "Tolong!"}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenApprovals()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ToneColors.Rose),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Text("Bantu", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Bottom Action Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenGroupProfile()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_3d_profile_btn"),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Profil Grup")
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenGroup()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inspector_3d_chat_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Chat")
                    }
                }
            }
        }
    }
}
