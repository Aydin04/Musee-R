package com.example.ui.office3d

import androidx.compose.ui.graphics.Color
import com.example.model.AiAccount
import com.example.model.ApprovalKind
import com.example.model.GroupChat
import com.example.model.PendingApproval
import com.example.model.WorkflowMode
import com.example.ui.theme.ToneColors
import kotlin.math.PI
import kotlin.math.ceil

data class Vec3(val x: Float, val y: Float, val z: Float)

enum class AgentActivity(
    val label: String,
    val badgeColor: Color,
) {
    WORKING("Bekerja", ToneColors.Emerald),
    NEEDS_APPROVAL("Butuh Approval", ToneColors.Rose),
    COFFEE("Ngopi", ToneColors.Amber),
    SLEEPING("Tidur", ToneColors.Purple),
    PLAYING("Bermain", ToneColors.Cyan),
}

enum class OfficeTier(
    val title: String,
) {
    STUDIO("Studio Loft"),
    STARTUP("Startup Floor"),
    TECH_HQ("Tech HQ"),
    ENTERPRISE("Enterprise Wing"),
    MEGA_CAMPUS("Mega Campus HQ"),
}

data class OfficeFloorSpec(
    val tier: OfficeTier,
    val halfWidth: Float,
    val halfDepth: Float,
    val workZoneMaxX: Float,
    val amenityStartX: Float,
    val baseCameraZoom: Float,
    val cols: Int,
    val rows: Int,
)

enum class FurnitureKind {
    WORK_DESK,
    COMMANDER_PODIUM,
    COFFEE_BAR,
    CAFE_TABLE,
    NAP_SOFA,
    ARCADE_MACHINE,
    PLAY_TABLE,
    PLANT_POT,
    GLASS_DIVIDER,
    WHITEBOARD_ISLAND,
}

data class FurnitureItem(
    val id: String,
    val kind: FurnitureKind,
    val pos: Vec3,
    val sizeX: Float = 1f,
    val sizeY: Float = 1f,
    val accent: Color = ToneColors.Indigo,
    val isActive: Boolean = false,
    val slotNumber: Int? = null,
)

data class ZoneFloorRect(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val color: Color,
    val label: String? = null,
)

data class AgentActor3D(
    val accountId: String,
    val name: String,
    val platformBadge: String,
    val accentColor: Color,
    val pos: Vec3,
    val deskPos: Vec3,
    val activity: AgentActivity,
    val roleTag: String? = null,
    val isCommander: Boolean = false,
    val turnOrder: Int? = null,
    val speechBubble: String? = null,
    val approvalId: String? = null,
    val seedPhase: Float = 0f,
)

data class FloorLink(
    val from: Vec3,
    val to: Vec3,
    val color: Color,
    val animatedOrb: Boolean = true,
)

data class OfficeScene3D(
    val groupId: String,
    val groupName: String,
    val workflowMode: WorkflowMode,
    val floorSpec: OfficeFloorSpec,
    val accentColor: Color,
    val zones: List<ZoneFloorRect>,
    val furniture: List<FurnitureItem>,
    val actors: List<AgentActor3D>,
    val floorLinks: List<FloorLink>,
    val activeTurnIndex: Int,
    val pendingApprovalCount: Int,
)

private data class UnifiedRosterAgent(
    val id: String,
    val name: String,
    val badge: String,
    val accent: Color,
)

/**
 * Builds an ultra-neat architectural 3D office floorplan supporting from 1 up to 30+ agents
 * with ZERO desk/lounge overlap:
 * - Left & Center Wing: Perfectly grid-aligned workstation rows & corridors (or Executive Stage for Commander)
 * - Clean Vertical Glass Partition & Walking Corridor separating Work Wing from Lifestyle Wing
 * - Right Wing (3 neatly stacked zones): Café Bar (back), Quiet Nap Lounge (middle), Arcade/Play Corner (front)
 */
fun buildGroupOfficeScene(
    group: GroupChat,
    accounts: List<AiAccount>,
    pendingApprovals: List<PendingApproval>,
    accentColor: Color,
    turnTick: Int,
): OfficeScene3D {
    val linkedRoster = group.memberIds.mapNotNull { id ->
        accounts.find { it.id == id }?.let { acc ->
            UnifiedRosterAgent(
                id = acc.id,
                name = acc.name,
                badge = acc.platform.badge,
                accent = acc.platform.accent,
            )
        }
    }
    val subRoster = group.subAgents.map { sub ->
        UnifiedRosterAgent(
            id = sub.id,
            name = sub.name,
            badge = sub.platform.badge,
            accent = sub.platform.accent,
        )
    }
    val roster = linkedRoster + subRoster
    val count = roster.size

    val tier = when {
        count <= 3 -> OfficeTier.STUDIO
        count <= 6 -> OfficeTier.STARTUP
        count <= 12 -> OfficeTier.TECH_HQ
        count <= 19 -> OfficeTier.ENTERPRISE
        else -> OfficeTier.MEGA_CAMPUS
    }

    val isCommanderMode = group.workflowMode == WorkflowMode.COMMANDER
    val subordinateCount = if (isCommanderMode && count > 1) count - 1 else count

    // Neat architectural workstation grid columns & rows
    val cols = when {
        subordinateCount <= 2 -> subordinateCount.coerceAtLeast(1)
        subordinateCount <= 4 -> 2
        subordinateCount <= 9 -> 3
        subordinateCount <= 16 -> 4
        subordinateCount <= 25 -> 5
        else -> 6
    }
    val rows = ceil(subordinateCount.coerceAtLeast(1).toFloat() / cols.toFloat()).toInt().coerceAtLeast(1)

    // Uniform clean desk spacing (guarantees clear aisles & seated chairs never clip!)
    val cellX = if (count >= 16) 1.78f else 1.92f
    val cellY = if (count >= 16) 1.96f else 2.10f

    val workWidth = (cols * cellX + 1.4f).coerceAtLeast(4.4f)
    val commanderHeaderDepth = if (isCommanderMode) 2.25f else 0.75f
    val workDepth = (rows * cellY + commanderHeaderDepth + 1.15f).coerceAtLeast(5.8f)

    // Dedicated Amenity Wing on the right side (scales slightly wider for 16+ agents so 4+ break spots stay neat)
    val corridorWidth = 0.85f
    val amenityWidth = if (count >= 14) 3.45f else 2.85f

    val totalWidth = workWidth + corridorWidth + amenityWidth
    val totalDepth = workDepth.coerceAtLeast(if (count >= 14) 8.4f else 6.2f)

    val hw = totalWidth / 2f
    val hd = totalDepth / 2f
    val workZoneMaxX = -hw + workWidth
    val amenityStartX = workZoneMaxX + corridorWidth
    val amenityCenterX = (amenityStartX + hw) / 2f

    // Fit entire office cleanly inside viewport regardless of 3 or 28 agents
    val spanNorm = maxOf(totalWidth / 10.2f, totalDepth / 7.8f)
    val baseZoom = (1.06f / spanNorm).coerceIn(0.46f, 1.08f)

    val floorSpec = OfficeFloorSpec(
        tier = tier,
        halfWidth = hw,
        halfDepth = hd,
        workZoneMaxX = workZoneMaxX,
        amenityStartX = amenityStartX,
        baseCameraZoom = baseZoom,
        cols = cols,
        rows = rows,
    )

    val furniture = mutableListOf<FurnitureItem>()
    val actors = mutableListOf<AgentActor3D>()
    val links = mutableListOf<FloorLink>()
    val zones = mutableListOf<ZoneFloorRect>()

    // 1. Define neat architectural zone carpets
    // Main Work Wing subtle slate floor mat
    zones += ZoneFloorRect(
        minX = -hw + 0.35f,
        maxX = workZoneMaxX - 0.15f,
        minY = -hd + 0.45f,
        maxY = hd - 0.35f,
        color = accentColor.copy(alpha = 0.06f),
    )

    // Three cleanly stacked Amenity Rooms along the Right Wing (Back = Café, Mid = Nap, Front = Play)
    val wingSlice = (totalDepth - 0.9f) / 3f
    val cafeMinY = -hd + 0.45f
    val cafeMaxY = cafeMinY + wingSlice - 0.18f
    val napMinY = cafeMaxY + 0.24f
    val napMaxY = napMinY + wingSlice - 0.18f
    val playMinY = napMaxY + 0.24f
    val playMaxY = hd - 0.35f

    zones += ZoneFloorRect(amenityStartX, hw - 0.30f, cafeMinY, cafeMaxY, ToneColors.Amber.copy(alpha = 0.14f), "Café")
    zones += ZoneFloorRect(amenityStartX, hw - 0.30f, napMinY, napMaxY, ToneColors.Purple.copy(alpha = 0.14f), "Istirahat")
    zones += ZoneFloorRect(amenityStartX, hw - 0.30f, playMinY, playMaxY, ToneColors.Cyan.copy(alpha = 0.14f), "Main")

    // Architectural glass divider between Work Wing & Amenity Wing (with open walkway gap in middle)
    val dividerX = workZoneMaxX + corridorWidth * 0.45f
    furniture += FurnitureItem(
        id = "divider_top",
        kind = FurnitureKind.GLASS_DIVIDER,
        pos = Vec3(dividerX, -hd * 0.48f, 0f),
        sizeY = (hd * 0.65f).coerceAtLeast(1.4f),
        accent = accentColor,
    )
    furniture += FurnitureItem(
        id = "divider_bot",
        kind = FurnitureKind.GLASS_DIVIDER,
        pos = Vec3(dividerX, hd * 0.48f, 0f),
        sizeY = (hd * 0.65f).coerceAtLeast(1.4f),
        accent = accentColor,
    )

    // 2. Populate Amenity Wing with neatly spaced furniture + exact hangout slots (no overlaps!)
    val coffeeSlots = mutableListOf<Vec3>()
    val napSlots = mutableListOf<Vec3>()
    val playSlots = mutableListOf<Vec3>()

    // Café Zone
    val cafeMidY = (cafeMinY + cafeMaxY) / 2f
    val barPos = Vec3(hw - 0.88f, cafeMinY + 0.62f, 0f)
    furniture += FurnitureItem("coffee_bar", FurnitureKind.COFFEE_BAR, barPos, accent = ToneColors.Amber)
    coffeeSlots += Vec3(barPos.x - 0.30f, barPos.y + 0.72f, 0f)
    coffeeSlots += Vec3(barPos.x + 0.26f, barPos.y + 0.72f, 0f)
    if (count >= 8) {
        val tablePos = Vec3(amenityStartX + 0.82f, cafeMidY + 0.35f, 0f)
        furniture += FurnitureItem("cafe_tbl_1", FurnitureKind.CAFE_TABLE, tablePos, accent = ToneColors.Amber)
        coffeeSlots += Vec3(tablePos.x - 0.48f, tablePos.y + 0.10f, 0f)
        coffeeSlots += Vec3(tablePos.x + 0.48f, tablePos.y + 0.10f, 0f)
    }
    if (count >= 18) {
        val tablePos2 = Vec3(hw - 0.92f, cafeMaxY - 0.52f, 0f)
        furniture += FurnitureItem("cafe_tbl_2", FurnitureKind.CAFE_TABLE, tablePos2, accent = ToneColors.Amber)
        coffeeSlots += Vec3(tablePos2.x - 0.45f, tablePos2.y, 0f)
        coffeeSlots += Vec3(tablePos2.x + 0.45f, tablePos2.y, 0f)
    }

    // Quiet Nap Zone (adds 2nd sofa cleanly when team >= 10, 3rd sofa when >= 20!)
    val napSofaCount = when {
        count >= 20 -> 3
        count >= 10 -> 2
        else -> 1
    }
    val napSpanY = (napMaxY - napMinY).coerceAtLeast(1.4f)
    for (s in 0 until napSofaCount) {
        val sy = napMinY + napSpanY * ((s + 0.5f) / napSofaCount.toFloat())
        val sofaPos = Vec3(amenityCenterX, sy, 0f)
        furniture += FurnitureItem("nap_sofa_$s", FurnitureKind.NAP_SOFA, sofaPos, accent = ToneColors.Purple)
        napSlots += Vec3(sofaPos.x - 0.28f, sofaPos.y - 0.04f, 0.22f)
        napSlots += Vec3(sofaPos.x + 0.34f, sofaPos.y - 0.04f, 0.22f)
    }

    // Play / Recreation Zone
    val playMidY = (playMinY + playMaxY) / 2f
    val arc1 = Vec3(hw - 0.85f, playMinY + 0.65f, 0f)
    furniture += FurnitureItem("arcade_1", FurnitureKind.ARCADE_MACHINE, arc1, accent = ToneColors.Cyan)
    playSlots += Vec3(arc1.x - 0.62f, arc1.y + 0.12f, 0f)
    if (count >= 8) {
        val arc2 = Vec3(hw - 0.85f, playMaxY - 0.62f, 0f)
        furniture += FurnitureItem("arcade_2", FurnitureKind.ARCADE_MACHINE, arc2, accent = ToneColors.Indigo)
        playSlots += Vec3(arc2.x - 0.62f, arc2.y + 0.08f, 0f)
    }
    if (count >= 14) {
        val playTbl = Vec3(amenityStartX + 0.80f, playMidY, 0f)
        furniture += FurnitureItem("play_tbl", FurnitureKind.PLAY_TABLE, playTbl, accent = ToneColors.Cyan)
        playSlots += Vec3(playTbl.x, playTbl.y - 0.58f, 0f)
        playSlots += Vec3(playTbl.x, playTbl.y + 0.58f, 0f)
    }
    // Fallback extra slots in play zone if needed
    playSlots += Vec3(amenityCenterX - 0.35f, playMidY + 0.25f, 0f)

    // Neat perimeter plants & strategy board
    furniture += FurnitureItem("plant_tl", FurnitureKind.PLANT_POT, Vec3(-hw + 0.45f, -hd + 0.45f, 0f), accent = ToneColors.Emerald)
    furniture += FurnitureItem("plant_bl", FurnitureKind.PLANT_POT, Vec3(-hw + 0.45f, hd - 0.45f, 0f), accent = ToneColors.Emerald)
    furniture += FurnitureItem("plant_mid", FurnitureKind.PLANT_POT, Vec3(dividerX, 0f, 0f), accent = ToneColors.Emerald)
    if (!isCommanderMode && count >= 6) {
        val workCenterX = (-hw + workZoneMaxX) / 2f
        furniture += FurnitureItem("whiteboard", FurnitureKind.WHITEBOARD_ISLAND, Vec3(workCenterX, -hd + 0.42f, 0f), accent = accentColor)
    }

    // 3. Compute perfectly aligned workstation coordinates in the Work Wing
    val commanderId = group.commanderMemberId ?: roster.firstOrNull()?.id
    val commanderIndex = if (isCommanderMode) {
        roster.indexOfFirst { it.id == commanderId }.coerceAtLeast(0)
    } else {
        -1
    }

    val workLeft = -hw + 0.85f
    val workRight = workZoneMaxX - 0.65f
    val workCenterX = (workLeft + workRight) / 2f
    val deskStartY = -hd + commanderHeaderDepth + 0.68f

    if (isCommanderMode) {
        zones += ZoneFloorRect(
            minX = workCenterX - 1.55f,
            maxX = workCenterX + 1.55f,
            minY = -hd + 0.48f,
            maxY = -hd + 2.25f,
            color = ToneColors.Amber.copy(alpha = 0.20f),
        )
    }

    val deskPositions = MutableList(count) { Vec3(0f, 0f, 0f) }
    var subSlot = 0
    for (i in 0 until count) {
        if (i == commanderIndex) {
            deskPositions[i] = Vec3(workCenterX, -hd + 1.28f, 0f)
            continue
        }
        val r = subSlot / cols
        // Serpentine ordering in SEQUENTIAL/RELAY so turn path snakes cleanly down tidy corridors!
        val rawCol = subSlot % cols
        val c = if ((group.workflowMode == WorkflowMode.SEQUENTIAL || group.workflowMode == WorkflowMode.RELAY) && r % 2 == 1) {
            val colsInRow = minOf(cols, subordinateCount - r * cols)
            (colsInRow - 1) - rawCol
        } else {
            rawCol
        }
        val colsInThisRow = minOf(cols, subordinateCount - r * cols).coerceAtLeast(1)
        val rowWidth = (colsInThisRow - 1) * cellX
        val x = workCenterX - rowWidth / 2f + c * cellX
        val y = deskStartY + r * cellY
        deskPositions[i] = Vec3(x, y, 0f)
        subSlot++
    }

    // 4. Assign activities cleanly & place every agent at their exact desk or tidy lounge slot
    val approvalByAccount = pendingApprovals.associateBy { it.accountId }
    val activeTurnIdx = if (count > 0) turnTick % count else 0

    var coffeeIdx = 0
    var napIdx = 0
    var playIdx = 0

    // Cap lounge occupancy so lounge rooms never get overcrowded even with 25+ agents
    val maxCoffee = coffeeSlots.size
    val maxNap = napSlots.size
    val maxPlay = playSlots.size

    roster.forEachIndexed { idx, member ->
        val desk = deskPositions[idx]
        val isCmd = idx == commanderIndex
        val approval = approvalByAccount[member.id]

        val rawActivity = when {
            approval != null -> AgentActivity.NEEDS_APPROVAL
            isCmd -> AgentActivity.WORKING
            group.workflowMode == WorkflowMode.SEQUENTIAL -> {
                if (idx == activeTurnIdx) AgentActivity.WORKING else pickBreakActivity(idx, turnTick)
            }
            group.workflowMode == WorkflowMode.RELAY -> {
                val activeWindow = if (count >= 12) 3 else 2
                val dist = (idx - activeTurnIdx + count) % count
                if (dist < activeWindow) AgentActivity.WORKING else pickBreakActivity(idx + 1, turnTick)
            }
            group.workflowMode == WorkflowMode.COMMANDER -> {
                if ((idx + turnTick) % 4 == 3) pickBreakActivity(idx, turnTick) else AgentActivity.WORKING
            }
            else -> {
                // PARALLEL: ~75% neatly typing at computers, ~25% distributed across Café, Nap, and Play!
                when {
                    count >= 16 && (idx + turnTick) % 6 == 4 -> AgentActivity.COFFEE
                    count >= 16 && (idx + turnTick) % 6 == 5 -> if (idx % 2 == 0) AgentActivity.SLEEPING else AgentActivity.PLAYING
                    count in 6..15 && idx == count - 1 -> AgentActivity.COFFEE
                    count in 6..15 && idx == count - 2 -> AgentActivity.SLEEPING
                    count in 6..15 && idx == count - 3 -> AgentActivity.PLAYING
                    count in 4..5 && idx == count - 1 -> AgentActivity.COFFEE
                    count in 4..5 && idx == count - 2 -> AgentActivity.PLAYING
                    count == 3 && idx == 2 && turnTick % 2 == 1 -> AgentActivity.COFFEE
                    else -> AgentActivity.WORKING
                }
            }
        }

        // Enforce lounge capacity so every relaxing agent gets a neat dedicated seat/spot; overflow stays working cleanly at desk!
        val activity = when (rawActivity) {
            AgentActivity.COFFEE -> if (coffeeIdx < maxCoffee) AgentActivity.COFFEE else AgentActivity.WORKING
            AgentActivity.SLEEPING -> if (napIdx < maxNap) AgentActivity.SLEEPING else AgentActivity.WORKING
            AgentActivity.PLAYING -> if (playIdx < maxPlay) AgentActivity.PLAYING else AgentActivity.WORKING
            else -> rawActivity
        }

        val deskKind = if (isCmd) FurnitureKind.COMMANDER_PODIUM else FurnitureKind.WORK_DESK
        val deskActive = activity == AgentActivity.WORKING || activity == AgentActivity.NEEDS_APPROVAL
        furniture += FurnitureItem(
            id = "desk_${member.id}",
            kind = deskKind,
            pos = desk,
            accent = if (isCmd) ToneColors.Amber else member.accent,
            isActive = deskActive,
            slotNumber = if (group.workflowMode == WorkflowMode.SEQUENTIAL || group.workflowMode == WorkflowMode.RELAY) idx + 1 else null,
        )

        val agentPos = when (activity) {
            AgentActivity.WORKING -> Vec3(desk.x, desk.y + 0.56f, 0f)
            AgentActivity.NEEDS_APPROVAL -> Vec3(desk.x + 0.08f, desk.y + 0.62f, 0f)
            AgentActivity.COFFEE -> coffeeSlots[coffeeIdx++]
            AgentActivity.SLEEPING -> napSlots[napIdx++]
            AgentActivity.PLAYING -> playSlots[playIdx++]
        }

        val speechText = approval?.let {
            when (it.kind) {
                ApprovalKind.APPROVAL -> "Tolong! Butuh approval"
                ApprovalKind.TAKEOVER -> "Tolong! Take over yuk"
                ApprovalKind.CAPTCHA -> "Tolong! Verifikasi"
            }
        }

        val roleTag = when {
            isCmd -> "Pemimpin"
            group.workflowMode == WorkflowMode.SEQUENTIAL -> "#${idx + 1}"
            group.workflowMode == WorkflowMode.RELAY -> "Hop ${idx + 1}"
            else -> null
        }

        actors += AgentActor3D(
            accountId = member.id,
            name = member.name,
            platformBadge = member.badge,
            accentColor = member.accent,
            pos = agentPos,
            deskPos = desk,
            activity = activity,
            roleTag = roleTag,
            isCommander = isCmd,
            turnOrder = if (group.workflowMode == WorkflowMode.SEQUENTIAL || group.workflowMode == WorkflowMode.RELAY) idx + 1 else null,
            speechBubble = speechText,
            approvalId = approval?.id,
            seedPhase = (idx * 1.13f) % (2f * PI.toFloat()),
        )
    }

    // 5. Neat architectural floor links (corridor-aligned for Commander, tidy serpentine chain for Sequential/Relay)
    if (count >= 2) {
        when (group.workflowMode) {
            WorkflowMode.COMMANDER -> {
                val cmdDesk = deskPositions[commanderIndex]
                // Clean architectural bus line from Commander down to the center corridor, then crisp row branches
                val busY = cmdDesk.y + 0.95f
                links += FloorLink(
                    from = Vec3(cmdDesk.x, cmdDesk.y + 0.35f, 0.03f),
                    to = Vec3(cmdDesk.x, busY, 0.03f),
                    color = ToneColors.Amber,
                    animatedOrb = true,
                )
                // Connect commander bus neatly to front row desks (avoids messy spaghetti when 20+ desks!)
                val targets = deskPositions.indices.filter { it != commanderIndex }.take(cols)
                targets.forEach { tIdx ->
                    val d = deskPositions[tIdx]
                    links += FloorLink(
                        from = Vec3(cmdDesk.x, busY, 0.03f),
                        to = Vec3(d.x, d.y - 0.18f, 0.03f),
                        color = ToneColors.Amber,
                        animatedOrb = true,
                    )
                }
            }
            WorkflowMode.SEQUENTIAL -> {
                for (i in 0 until deskPositions.lastIndex) {
                    links += FloorLink(
                        from = Vec3(deskPositions[i].x, deskPositions[i].y + 0.16f, 0.03f),
                        to = Vec3(deskPositions[i + 1].x, deskPositions[i + 1].y + 0.16f, 0.03f),
                        color = accentColor,
                        animatedOrb = i == activeTurnIdx,
                    )
                }
            }
            WorkflowMode.RELAY -> {
                for (i in 0 until deskPositions.lastIndex) {
                    links += FloorLink(
                        from = Vec3(deskPositions[i].x, deskPositions[i].y + 0.16f, 0.03f),
                        to = Vec3(deskPositions[i + 1].x, deskPositions[i + 1].y + 0.16f, 0.03f),
                        color = ToneColors.Cyan,
                        animatedOrb = i == activeTurnIdx,
                    )
                }
            }
            WorkflowMode.PARALLEL -> Unit
        }
    }

    val groupPendingCount = roster.count { it.id in approvalByAccount }

    return OfficeScene3D(
        groupId = group.id,
        groupName = group.name,
        workflowMode = group.workflowMode,
        floorSpec = floorSpec,
        accentColor = accentColor,
        zones = zones,
        furniture = furniture,
        actors = actors,
        floorLinks = links,
        activeTurnIndex = activeTurnIdx,
        pendingApprovalCount = groupPendingCount,
    )
}

private fun pickBreakActivity(index: Int, tick: Int): AgentActivity {
    return when ((index + tick) % 3) {
        0 -> AgentActivity.COFFEE
        1 -> AgentActivity.PLAYING
        else -> AgentActivity.SLEEPING
    }
}
