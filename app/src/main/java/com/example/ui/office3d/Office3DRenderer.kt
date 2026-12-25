package com.example.ui.office3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ToneColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal class IsoCamera(
    val centerX: Float,
    val centerY: Float,
    val scale: Float,
    yawDeg: Float,
    pitchDeg: Float,
) {
    private val yawRad = yawDeg * (PI / 180.0).toFloat()
    private val pitchRad = pitchDeg * (PI / 180.0).toFloat()
    val cosYaw = cos(yawRad)
    val sinYaw = sin(yawRad)
    val sinPitch = sin(pitchRad)
    val cosPitch = cos(pitchRad)

    fun project(v: Vec3): Offset {
        val rx = v.x * cosYaw - v.y * sinYaw
        val ry = v.x * sinYaw + v.y * cosYaw
        val sx = centerX + rx * scale
        val sy = centerY + (ry * sinPitch - v.z * cosPitch) * scale
        return Offset(sx, sy)
    }

    fun project(x: Float, y: Float, z: Float): Offset = project(Vec3(x, y, z))

    /** Larger depth = closer to viewer (drawn later in painter's algorithm). */
    fun depth(v: Vec3): Float = v.x * sinYaw + v.y * cosYaw
}

private data class DrawableEntry(
    val depth: Float,
    val draw: DrawScope.() -> Unit,
)

@Composable
fun Office3DCanvas(
    scene: OfficeScene3D,
    animTimeSec: Float,
    yawDeg: Float = 36f,
    pitchDeg: Float = 34f,
    zoomMultiplier: Float = 1f,
    panOffset: Offset = Offset.Zero,
    isDarkSurface: Boolean = isSystemInDarkTheme(),
    selectedActorId: String? = null,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    val palette = remember(isDarkSurface, scene.accentColor) {
        if (isDarkSurface) {
            OfficePalette(
                bgTop = Color(0xFF0C111E),
                bgBottom = Color(0xFF131A2C),
                floorTop = Color(0xFF1E273B),
                floorGrid = Color(0xFF2B3752),
                floorRim = Color(0xFF3E4E73),
                floorLeft = Color(0xFF131929),
                floorRight = Color(0xFF0E1320),
                wallBack = Color(0xFF182034),
                wallSide = Color(0xFF121829),
                wallTrim = Color(0xFF334162),
                windowGlow = Color(0xFF3B82F6).copy(alpha = 0.22f),
                deskWood = Color(0xFF6A5140),
                deskDark = Color(0xFF283247),
                chairColor = Color(0xFF35415C),
                labelBg = Color(0xE60B0F1A),
                labelBorder = Color(0x5594A3B8),
                labelText = Color(0xFFF8FAFC),
            )
        } else {
            OfficePalette(
                bgTop = Color(0xFFEDF1FB),
                bgBottom = Color(0xFFE0E6F6),
                floorTop = Color(0xFFF7F9FD),
                floorGrid = Color(0xFFDCE3F0),
                floorRim = Color(0xFFFFFFFF),
                floorLeft = Color(0xFFCFE0F5),
                floorRight = Color(0xFFB9CAE3),
                wallBack = Color(0xFFE7EDF9),
                wallSide = Color(0xFFD9E1F2),
                wallTrim = Color(0xFFBDC9E2),
                windowGlow = Color(0xFF6366F1).copy(alpha = 0.16f),
                deskWood = Color(0xFFCBA37F),
                deskDark = Color(0xFF475569),
                chairColor = Color(0xFF334155),
                labelBg = Color(0xEB0F172A),
                labelBorder = Color(0x55FFFFFF),
                labelText = Color(0xFFFFFFFF),
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Clean editorial studio backdrop
        drawRect(
            brush = Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(scene.accentColor.copy(alpha = if (isDarkSurface) 0.16f else 0.12f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = min(w, h) * 0.68f,
            ),
            radius = min(w, h) * 0.68f,
            center = Offset(w * 0.5f, h * 0.45f),
        )

        val spec = scene.floorSpec
        val baseScale = min(w / 11.4f, h / 6.7f) * spec.baseCameraZoom * zoomMultiplier
        val camera = IsoCamera(
            centerX = w * 0.50f + panOffset.x,
            centerY = h * 0.56f + panOffset.y,
            scale = baseScale,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
        )

        val hw = spec.halfWidth
        val hd = spec.halfDepth

        // 1. Floating diorama soft ambient drop shadow
        drawFloorShadow(camera, hw, hd)

        // 2. Crisp architectural floorplate, corridor stripe, grid & zoned carpets
        drawOfficeFloor(camera, spec, scene, palette)

        // 3. Architectural glass walls (auto-culled to always sit cleanly behind room on 360° orbit)
        drawBackWalls(camera, hw, hd, palette, scene.accentColor, animTimeSec)

        // 4. Clean floor energy pathways (Commander bus / Sequential / Relay)
        drawFloorLinks(camera, scene.floorLinks, animTimeSec)

        // 5. Painter's-algorithm depth-sorted 3D Furniture & Articulated Agents
        val drawables = mutableListOf<DrawableEntry>()

        scene.furniture.forEach { item ->
            val d = camera.depth(item.pos)
            drawables += DrawableEntry(d) {
                drawFurniture(camera, item, palette, animTimeSec)
            }
        }

        scene.actors.forEach { actor ->
            val d = camera.depth(actor.pos) + 0.08f
            val isSelected = actor.accountId == selectedActorId
            drawables += DrawableEntry(d) {
                draw3DAgent(
                    camera = camera,
                    actor = actor,
                    animTime = animTimeSec,
                    isSelected = isSelected,
                    textMeasurer = textMeasurer,
                )
            }
        }

        drawables.sortBy { it.depth }
        drawables.forEach { it.draw(this) }

        // 6. Top-layer collision-avoided Nameplates + urgent "Tolong!" Speech Bubbles
        drawAllAgentOverlayLabels(
            camera = camera,
            actors = scene.actors,
            palette = palette,
            animTime = animTimeSec,
            selectedActorId = selectedActorId,
            zoomMultiplier = zoomMultiplier,
            textMeasurer = textMeasurer,
        )
    }
}

private data class OfficePalette(
    val bgTop: Color,
    val bgBottom: Color,
    val floorTop: Color,
    val floorGrid: Color,
    val floorRim: Color,
    val floorLeft: Color,
    val floorRight: Color,
    val wallBack: Color,
    val wallSide: Color,
    val wallTrim: Color,
    val windowGlow: Color,
    val deskWood: Color,
    val deskDark: Color,
    val chairColor: Color,
    val labelBg: Color,
    val labelBorder: Color,
    val labelText: Color,
)

private fun DrawScope.drawFloorShadow(camera: IsoCamera, hw: Float, hd: Float) {
    val drop = -0.62f
    val pad = 0.28f
    val p0 = camera.project(-hw - pad, -hd - pad, drop)
    val p1 = camera.project(hw + pad, -hd - pad, drop)
    val p2 = camera.project(hw + pad, hd + pad, drop)
    val p3 = camera.project(-hw - pad, hd + pad, drop)
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(path, Color.Black.copy(alpha = 0.22f))
}

private fun DrawScope.drawOfficeFloor(
    camera: IsoCamera,
    spec: OfficeFloorSpec,
    scene: OfficeScene3D,
    palette: OfficePalette,
) {
    val hw = spec.halfWidth
    val hd = spec.halfDepth

    // Main floating architectural floor slab
    drawIsoBox(
        camera = camera,
        minX = -hw,
        maxX = hw,
        minY = -hd,
        maxY = hd,
        minZ = -0.36f,
        maxZ = 0f,
        topColor = palette.floorTop,
        leftColor = palette.floorLeft,
        rightColor = palette.floorRight,
    )

    // Architectural modular grid
    val step = 1.25f
    var gx = -hw + step
    while (gx < hw - 0.1f) {
        drawLine(
            color = palette.floorGrid.copy(alpha = 0.45f),
            start = camera.project(gx, -hd, 0.004f),
            end = camera.project(gx, hd, 0.004f),
            strokeWidth = 0.9f,
        )
        gx += step
    }
    var gy = -hd + step
    while (gy < hd - 0.1f) {
        drawLine(
            color = palette.floorGrid.copy(alpha = 0.45f),
            start = camera.project(-hw, gy, 0.004f),
            end = camera.project(hw, gy, 0.004f),
            strokeWidth = 0.9f,
        )
        gy += step
    }

    // Clean central corridor walkway between Work Wing and Amenity Wing
    drawFloorQuad(
        camera = camera,
        minX = spec.workZoneMaxX - 0.05f,
        maxX = spec.amenityStartX - 0.05f,
        minY = -hd + 0.30f,
        maxY = hd - 0.30f,
        z = 0.008f,
        color = palette.floorGrid.copy(alpha = 0.42f),
    )

    // Neat Zoned Carpets (Work Wing + Café + Nap + Play + Commander Stage)
    scene.zones.forEach { zone ->
        drawFloorQuad(camera, zone.minX, zone.maxX, zone.minY, zone.maxY, 0.012f, zone.color)
    }

    // Crisp outer rim highlight on top face
    val r0 = camera.project(-hw, -hd, 0.014f)
    val r1 = camera.project(hw, -hd, 0.014f)
    val r2 = camera.project(hw, hd, 0.014f)
    val r3 = camera.project(-hw, hd, 0.014f)
    val rimPath = Path().apply {
        moveTo(r0.x, r0.y); lineTo(r1.x, r1.y); lineTo(r2.x, r2.y); lineTo(r3.x, r3.y); close()
    }
    drawPath(rimPath, palette.floorRim.copy(alpha = 0.55f), style = Stroke(width = 1.4f))
}

private fun DrawScope.drawBackWalls(
    camera: IsoCamera,
    hw: Float,
    hd: Float,
    palette: OfficePalette,
    accent: Color,
    animTime: Float,
) {
    val wallH = 1.90f
    val wallT = 0.14f

    val northIsBack = camera.depth(Vec3(0f, -hd, 0f)) < camera.depth(Vec3(0f, hd, 0f))
    val westIsBack = camera.depth(Vec3(-hw, 0f, 0f)) < camera.depth(Vec3(hw, 0f, 0f))

    if (northIsBack) {
        drawIsoBox(
            camera = camera,
            minX = -hw,
            maxX = hw,
            minY = -hd - wallT,
            maxY = -hd,
            minZ = 0f,
            maxZ = wallH,
            topColor = palette.wallTrim,
            leftColor = palette.wallBack,
            rightColor = palette.wallSide,
        )
        val winCount = (hw / 1.85f).toInt().coerceIn(2, 5)
        val span = (hw * 1.66f) / winCount
        for (i in 0 until winCount) {
            val wx0 = -hw * 0.83f + i * span + 0.18f
            val wx1 = wx0 + span - 0.36f
            val pulse = 0.86f + 0.14f * sin(animTime * 1.0f + i)
            drawWallPanelY(
                camera,
                wx0,
                wx1,
                -hd + 0.012f,
                0.38f,
                wallH - 0.28f,
                palette.windowGlow.copy(alpha = palette.windowGlow.alpha * pulse),
            )
            drawLine(
                color = accent.copy(alpha = 0.42f),
                start = camera.project(wx0, -hd + 0.018f, wallH - 0.12f),
                end = camera.project(wx1, -hd + 0.018f, wallH - 0.12f),
                strokeWidth = 2f,
                cap = StrokeCap.Round,
            )
        }
    }

    if (westIsBack) {
        drawIsoBox(
            camera = camera,
            minX = -hw - wallT,
            maxX = -hw,
            minY = -hd,
            maxY = hd,
            minZ = 0f,
            maxZ = wallH,
            topColor = palette.wallTrim,
            leftColor = palette.wallSide,
            rightColor = palette.wallBack,
        )
        val sideWins = (hd / 2.2f).toInt().coerceIn(1, 3)
        val sideSpan = (hd * 1.56f) / sideWins
        for (i in 0 until sideWins) {
            val wy0 = -hd * 0.78f + i * sideSpan + 0.20f
            val wy1 = wy0 + sideSpan - 0.40f
            drawWallPanelX(camera, -hw + 0.012f, wy0, wy1, 0.38f, wallH - 0.28f, palette.windowGlow)
        }
    }
}

private fun DrawScope.drawFloorLinks(
    camera: IsoCamera,
    links: List<FloorLink>,
    animTime: Float,
) {
    links.forEachIndexed { idx, link ->
        val p0 = camera.project(link.from)
        val p1 = camera.project(link.to)
        drawLine(
            color = link.color.copy(alpha = 0.22f),
            start = p0,
            end = p1,
            strokeWidth = 4.2f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = link.color.copy(alpha = 0.75f),
            start = p0,
            end = p1,
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
        if (link.animatedOrb) {
            val t = ((animTime * 0.48f + idx * 0.23f) % 1f)
            val orbPos = Vec3(
                x = link.from.x + (link.to.x - link.from.x) * t,
                y = link.from.y + (link.to.y - link.from.y) * t,
                z = 0.08f,
            )
            val o = camera.project(orbPos)
            drawCircle(color = link.color.copy(alpha = 0.32f), radius = 6.5f, center = o)
            drawCircle(color = Color.White, radius = 2.6f, center = o)
        }
    }
}

private fun DrawScope.drawFurniture(
    camera: IsoCamera,
    item: FurnitureItem,
    palette: OfficePalette,
    animTime: Float,
) {
    val p = item.pos
    when (item.kind) {
        FurnitureKind.GLASS_DIVIDER -> {
            val halfL = item.sizeY * 0.5f
            // Sleek metallic floor rail
            drawIsoBox(
                camera,
                p.x - 0.05f,
                p.x + 0.05f,
                p.y - halfL,
                p.y + halfL,
                0f,
                0.10f,
                palette.wallTrim,
                palette.deskDark,
                darken(palette.deskDark, 0.2f),
            )
            // Frosted translucent glass wall
            drawWallPanelX(
                camera,
                p.x,
                p.y - halfL + 0.04f,
                p.y + halfL - 0.04f,
                0.10f,
                1.08f,
                item.accent.copy(alpha = 0.14f),
            )
            // Top subtle rim bar
            drawLine(
                color = item.accent.copy(alpha = 0.45f),
                start = camera.project(p.x, p.y - halfL, 1.08f),
                end = camera.project(p.x, p.y + halfL, 1.08f),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
        }

        FurnitureKind.WORK_DESK -> {
            if (item.slotNumber != null) {
                val padColor = if (item.isActive) item.accent.copy(alpha = 0.28f) else item.accent.copy(alpha = 0.10f)
                drawFloorQuad(camera, p.x - 0.60f, p.x + 0.60f, p.y - 0.38f, p.y + 0.84f, 0.018f, padColor)
            }
            // Ergonomic office chair behind desk
            val cy = p.y + 0.62f
            drawIsoBox(camera, p.x - 0.18f, p.x + 0.18f, cy - 0.16f, cy + 0.16f, 0.02f, 0.26f, palette.chairColor, darken(palette.chairColor, 0.18f), darken(palette.chairColor, 0.30f))
            drawIsoBox(camera, p.x - 0.18f, p.x + 0.18f, cy + 0.10f, cy + 0.20f, 0.26f, 0.62f, lighten(palette.chairColor, 0.08f), palette.chairColor, darken(palette.chairColor, 0.22f))

            // Clean steel sled legs
            val legC = palette.deskDark
            drawIsoBox(camera, p.x - 0.54f, p.x - 0.46f, p.y - 0.28f, p.y + 0.28f, 0f, 0.50f, legC, darken(legC, 0.15f), darken(legC, 0.28f))
            drawIsoBox(camera, p.x + 0.46f, p.x + 0.54f, p.y - 0.28f, p.y + 0.28f, 0f, 0.50f, legC, darken(legC, 0.15f), darken(legC, 0.28f))

            // Minimalist oak desktop
            drawIsoBox(
                camera = camera,
                minX = p.x - 0.58f,
                maxX = p.x + 0.58f,
                minY = p.y - 0.32f,
                maxY = p.y + 0.32f,
                minZ = 0.50f,
                maxZ = 0.57f,
                topColor = palette.deskWood,
                leftColor = darken(palette.deskWood, 0.16f),
                rightColor = darken(palette.deskWood, 0.28f),
            )

            // Keyboard
            drawIsoBox(camera, p.x - 0.22f, p.x + 0.22f, p.y + 0.04f, p.y + 0.20f, 0.57f, 0.61f, Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF090D16))

            // Slim monitor stand & bezel
            drawIsoBox(camera, p.x - 0.05f, p.x + 0.05f, p.y - 0.22f, p.y - 0.14f, 0.57f, 0.70f, Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155))
            drawIsoBox(camera, p.x - 0.34f, p.x + 0.34f, p.y - 0.22f, p.y - 0.15f, 0.70f, 1.12f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))

            // Glowing live display
            val glowAlpha = if (item.isActive) (0.82f + 0.18f * sin(animTime * 4.5f + p.x)) else 0.24f
            val screenColor = if (item.isActive) item.accent.copy(alpha = glowAlpha) else Color(0xFF475569).copy(alpha = 0.38f)
            drawWallPanelY(camera, p.x - 0.29f, p.x + 0.29f, p.y - 0.14f, 0.75f, 1.07f, screenColor)

            if (item.isActive) {
                for (lineIdx in 0..2) {
                    val lz = 1.00f - lineIdx * 0.085f
                    val barLen = 0.16f + 0.22f * abs(sin(animTime * 2.8f + lineIdx * 1.4f + p.x))
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = camera.project(p.x - 0.23f, p.y - 0.135f, lz),
                        end = camera.project(p.x - 0.23f + barLen, p.y - 0.135f, lz),
                        strokeWidth = 1.8f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        FurnitureKind.COMMANDER_PODIUM -> {
            drawIsoBox(
                camera = camera,
                minX = p.x - 1.05f,
                maxX = p.x + 1.05f,
                minY = p.y - 0.52f,
                maxY = p.y + 0.90f,
                minZ = 0f,
                maxZ = 0.16f,
                topColor = Color(0xFF282238),
                leftColor = ToneColors.Amber.copy(alpha = 0.72f),
                rightColor = ToneColors.Amber.copy(alpha = 0.45f),
            )
            val cy = p.y + 0.62f
            drawIsoBox(camera, p.x - 0.22f, p.x + 0.22f, cy - 0.16f, cy + 0.20f, 0.16f, 0.42f, Color(0xFF4C1D95), Color(0xFF3B0764), Color(0xFF2E1065))
            drawIsoBox(camera, p.x - 0.22f, p.x + 0.22f, cy + 0.12f, cy + 0.23f, 0.42f, 0.88f, ToneColors.Amber, Color(0xFFB45309), Color(0xFF78350F))
            drawIsoBox(camera, p.x - 0.84f, p.x + 0.84f, p.y - 0.38f, p.y + 0.30f, 0.16f, 0.72f, Color(0xFF332944), Color(0xFF241D33), Color(0xFF1A1426))
            drawIsoBox(camera, p.x - 0.56f, p.x + 0.56f, p.y - 0.24f, p.y - 0.16f, 0.80f, 1.28f, Color(0xFF1E1B4B), Color(0xFF0F172A), Color(0xFF090D16))
            val holoPulse = 0.78f + 0.22f * sin(animTime * 3.5f)
            drawWallPanelY(camera, p.x - 0.50f, p.x + 0.50f, p.y - 0.15f, 0.86f, 1.22f, ToneColors.Amber.copy(alpha = holoPulse))
        }

        FurnitureKind.COFFEE_BAR -> {
            drawIsoBox(camera, p.x - 0.65f, p.x + 0.65f, p.y - 0.34f, p.y + 0.34f, 0f, 0.60f, Color(0xFFD6A87C), Color(0xFF78523A), Color(0xFF5A3B28))
            drawIsoBox(camera, p.x - 0.32f, p.x + 0.16f, p.y - 0.20f, p.y + 0.14f, 0.60f, 1.02f, Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF64748B))
            val dot = camera.project(p.x - 0.08f, p.y + 0.15f, 0.92f)
            drawCircle(ToneColors.Emerald, radius = 2.4f, center = dot)
            drawIsoBox(camera, p.x + 0.28f, p.x + 0.42f, p.y - 0.06f, p.y + 0.08f, 0.60f, 0.75f, Color(0xFFFFFBEB), Color(0xFFFDE68A), Color(0xFFD97706))
            for (s in 0..1) {
                val st = ((animTime * 0.7f + s * 0.5f) % 1f)
                val sx = p.x + 0.35f + sin(animTime * 3f + s) * 0.05f
                val sz = 0.82f + st * 0.42f
                val sp = camera.project(sx, p.y + 0.01f, sz)
                drawCircle(Color.White.copy(alpha = (1f - st) * 0.62f), radius = 2.8f + st * 2.5f, center = sp)
            }
        }

        FurnitureKind.CAFE_TABLE -> {
            // Minimalist bistro pedestal & tabletop
            drawIsoBox(camera, p.x - 0.06f, p.x + 0.06f, p.y - 0.06f, p.y + 0.06f, 0f, 0.52f, palette.deskDark, darken(palette.deskDark, 0.2f), darken(palette.deskDark, 0.3f))
            drawIsoBox(camera, p.x - 0.34f, p.x + 0.34f, p.y - 0.34f, p.y + 0.34f, 0.52f, 0.58f, Color(0xFFE2B98F), Color(0xFFB88A5E), Color(0xFF946943))
            // Tiny coffee mug on table
            drawIsoBox(camera, p.x - 0.06f, p.x + 0.08f, p.y - 0.06f, p.y + 0.08f, 0.58f, 0.70f, Color(0xFFFFFBEB), ToneColors.Amber, Color(0xFFB45309))
        }

        FurnitureKind.NAP_SOFA -> {
            val sofaTop = Color(0xFF8B5CF6)
            val sofaSide = Color(0xFF6D28D9)
            val sofaDark = Color(0xFF4C1D95)
            drawIsoBox(camera, p.x - 0.72f, p.x + 0.72f, p.y - 0.34f, p.y + 0.34f, 0f, 0.32f, sofaTop, sofaSide, sofaDark)
            drawIsoBox(camera, p.x - 0.72f, p.x + 0.72f, p.y + 0.18f, p.y + 0.38f, 0.32f, 0.68f, lighten(sofaTop, 0.1f), sofaSide, sofaDark)
            drawIsoBox(camera, p.x - 0.80f, p.x - 0.64f, p.y - 0.34f, p.y + 0.38f, 0.14f, 0.50f, lighten(sofaTop, 0.05f), sofaSide, sofaDark)
            drawIsoBox(camera, p.x + 0.64f, p.x + 0.80f, p.y - 0.34f, p.y + 0.38f, 0.14f, 0.50f, lighten(sofaTop, 0.05f), sofaSide, sofaDark)
            drawIsoBox(camera, p.x - 0.58f, p.x - 0.28f, p.y - 0.12f, p.y + 0.16f, 0.32f, 0.46f, Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFD97706))
        }

        FurnitureKind.ARCADE_MACHINE -> {
            drawIsoBox(camera, p.x - 0.32f, p.x + 0.32f, p.y - 0.32f, p.y + 0.32f, 0f, 0.70f, Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF090D16))
            drawIsoBox(camera, p.x - 0.32f, p.x + 0.32f, p.y - 0.32f, p.y + 0.04f, 0.70f, 1.32f, item.accent, darken(item.accent, 0.22f), darken(item.accent, 0.38f))
            val flash = if (((animTime * 3.5f).toInt() % 2) == 0) ToneColors.Cyan else Color(0xFFF472B6)
            drawWallPanelY(camera, p.x - 0.23f, p.x + 0.23f, p.y + 0.05f, 0.80f, 1.18f, flash.copy(alpha = 0.92f))
            val hoverZ = 1.54f + sin(animTime * 4f + p.y) * 0.09f
            drawIsoBox(camera, p.x - 0.10f, p.x + 0.10f, p.y - 0.10f, p.y + 0.10f, hoverZ, hoverZ + 0.20f, Color(0xFF67E8F9), ToneColors.Cyan, Color(0xFF0284C7))
        }

        FurnitureKind.PLAY_TABLE -> {
            // Sleek ping-pong / holo recreation table
            drawIsoBox(camera, p.x - 0.42f, p.x + 0.42f, p.y - 0.30f, p.y + 0.30f, 0f, 0.46f, palette.deskDark, darken(palette.deskDark, 0.2f), darken(palette.deskDark, 0.32f))
            drawIsoBox(camera, p.x - 0.50f, p.x + 0.50f, p.y - 0.38f, p.y + 0.38f, 0.46f, 0.54f, Color(0xFF0E7490), Color(0xFF155E75), Color(0xFF164E63))
            // Center net line + bouncing ping-pong ball
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = camera.project(p.x - 0.48f, p.y, 0.58f),
                end = camera.project(p.x + 0.48f, p.y, 0.58f),
                strokeWidth = 1.6f,
            )
            val ballY = p.y + sin(animTime * 5.2f) * 0.28f
            val ballZ = 0.62f + abs(cos(animTime * 5.2f)) * 0.22f
            drawCircle(Color.White, radius = 2.6f, center = camera.project(p.x, ballY, ballZ))
        }

        FurnitureKind.PLANT_POT -> {
            drawIsoBox(camera, p.x - 0.20f, p.x + 0.20f, p.y - 0.20f, p.y + 0.20f, 0f, 0.34f, Color(0xFFE7E5E4), Color(0xFFD6D3D1), Color(0xFFA8A29E))
            drawIsoBox(camera, p.x - 0.28f, p.x + 0.28f, p.y - 0.28f, p.y + 0.28f, 0.34f, 0.74f, Color(0xFF34D399), ToneColors.Emerald, Color(0xFF047857))
            drawIsoBox(camera, p.x - 0.16f, p.x + 0.16f, p.y - 0.16f, p.y + 0.16f, 0.74f, 1.00f, Color(0xFF6EE7B7), Color(0xFF10B981), Color(0xFF059669))
        }

        FurnitureKind.WHITEBOARD_ISLAND -> {
            drawIsoBox(camera, p.x - 1.15f, p.x + 1.15f, p.y - 0.08f, p.y + 0.08f, 0.26f, 1.42f, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
            drawWallPanelY(camera, p.x - 0.84f, p.x - 0.44f, p.y + 0.09f, 0.88f, 1.20f, ToneColors.Amber.copy(alpha = 0.85f))
            drawWallPanelY(camera, p.x - 0.28f, p.x + 0.14f, p.y + 0.09f, 0.86f, 1.18f, ToneColors.Indigo.copy(alpha = 0.82f))
            drawWallPanelY(camera, p.x + 0.30f, p.x + 0.76f, p.y + 0.09f, 0.90f, 1.20f, ToneColors.Emerald.copy(alpha = 0.82f))
        }
    }
}

private fun DrawScope.draw3DAgent(
    camera: IsoCamera,
    actor: AgentActor3D,
    animTime: Float,
    isSelected: Boolean,
    textMeasurer: TextMeasurer,
) {
    val phase = animTime + actor.seedPhase
    val p = actor.pos

    if (actor.activity == AgentActivity.NEEDS_APPROVAL || isSelected) {
        val ringColor = if (actor.activity == AgentActivity.NEEDS_APPROVAL) ToneColors.Rose else ToneColors.Indigo
        val pulse = 1f + 0.22f * sin(animTime * 6.5f)
        val center = camera.project(p.x, p.y, 0.03f)
        drawCircle(color = ringColor.copy(alpha = 0.24f), radius = camera.scale * 0.45f * pulse, center = center)
        drawCircle(color = ringColor.copy(alpha = 0.88f), radius = camera.scale * 0.38f * pulse, center = center, style = Stroke(width = 2.2f))
    }

    // Soft ground shadow
    val shadowCenter = camera.project(p.x, p.y, 0.02f)
    drawOval(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(shadowCenter.x - camera.scale * 0.25f, shadowCenter.y - camera.scale * 0.12f),
        size = Size(camera.scale * 0.50f, camera.scale * 0.24f),
    )

    val bodyTop = lighten(actor.accentColor, 0.16f)
    val bodyLeft = actor.accentColor
    val bodyRight = darken(actor.accentColor, 0.24f)
    val skinTop = Color(0xFFFFF4E6)
    val skinLeft = Color(0xFFFDE2C4)
    val skinRight = Color(0xFFE7C29E)
    val hairTop = Color(0xFF1E293B)
    val hairLeft = Color(0xFF0F172A)

    if (actor.activity == AgentActivity.SLEEPING) {
        val breath = sin(phase * 2.2f) * 0.02f
        val zBase = p.z + 0.12f
        drawIsoBox(camera, p.x - 0.28f, p.x + 0.20f, p.y - 0.12f, p.y + 0.12f, zBase, zBase + 0.24f + breath, bodyTop, bodyLeft, bodyRight)
        drawIsoBox(camera, p.x - 0.50f, p.x - 0.22f, p.y - 0.12f, p.y + 0.14f, zBase + 0.04f, zBase + 0.32f, skinTop, skinLeft, skinRight)
        drawIsoBox(camera, p.x - 0.52f, p.x - 0.30f, p.y - 0.13f, p.y + 0.15f, zBase + 0.22f, zBase + 0.34f, hairTop, hairLeft, hairLeft)

        for (zi in 0..1) {
            val zt = ((animTime * 0.45f + zi * 0.48f) % 1f)
            val zzPos = camera.project(p.x - 0.34f + zt * 0.28f, p.y, zBase + 0.42f + zt * 0.68f)
            val zStyle = TextStyle(
                color = ToneColors.Purple.copy(alpha = (1f - zt) * 0.95f),
                fontSize = (8f + zi * 2f).sp,
                fontWeight = FontWeight.Bold,
            )
            val m = textMeasurer.measure(if (zi == 1) "Z" else "z", zStyle)
            drawText(m, topLeft = Offset(zzPos.x - m.size.width / 2f, zzPos.y - m.size.height / 2f))
        }
        return
    }

    val bounceZ = when (actor.activity) {
        AgentActivity.PLAYING -> abs(sin(phase * 5.8f)) * 0.16f
        AgentActivity.NEEDS_APPROVAL -> abs(sin(phase * 6.5f)) * 0.08f
        AgentActivity.WORKING -> sin(phase * 4.2f) * 0.012f
        else -> sin(phase * 2.5f) * 0.018f
    }
    val seatedDrop = if (actor.activity == AgentActivity.WORKING) -0.09f else 0f
    val z0 = p.z + bounceZ + seatedDrop

    // Legs
    val legColor = Color(0xFF1E293B)
    drawIsoBox(camera, p.x - 0.14f, p.x - 0.03f, p.y - 0.07f, p.y + 0.07f, z0.coerceAtLeast(0f), z0 + 0.28f, legColor, darken(legColor, 0.2f), darken(legColor, 0.35f))
    drawIsoBox(camera, p.x + 0.03f, p.x + 0.14f, p.y - 0.07f, p.y + 0.07f, z0.coerceAtLeast(0f), z0 + 0.28f, legColor, darken(legColor, 0.2f), darken(legColor, 0.35f))

    // Torso
    drawIsoBox(camera, p.x - 0.19f, p.x + 0.19f, p.y - 0.13f, p.y + 0.13f, z0 + 0.28f, z0 + 0.74f, bodyTop, bodyLeft, bodyRight)

    // Articulated Arms
    when (actor.activity) {
        AgentActivity.WORKING -> {
            val leftType = sin(animTime * 14f + actor.seedPhase) * 0.04f
            val rightType = sin(animTime * 14f + actor.seedPhase + PI.toFloat()) * 0.04f
            drawIsoBox(camera, p.x - 0.26f, p.x - 0.17f, p.y - 0.30f, p.y + 0.02f, z0 + 0.52f + leftType, z0 + 0.64f + leftType, bodyTop, bodyLeft, bodyRight)
            drawIsoBox(camera, p.x + 0.17f, p.x + 0.26f, p.y - 0.30f, p.y + 0.02f, z0 + 0.52f + rightType, z0 + 0.64f + rightType, bodyTop, bodyLeft, bodyRight)
            val sparkT = (animTime * 1.1f + actor.seedPhase) % 1f
            val sparkPt = camera.project(p.x + sin(sparkT * 5f) * 0.12f, p.y - 0.26f, z0 + 0.82f + sparkT * 0.36f)
            drawCircle(actor.accentColor.copy(alpha = (1f - sparkT) * 0.85f), radius = 2.2f, center = sparkPt)
        }

        AgentActivity.NEEDS_APPROVAL -> {
            val wave = sin(animTime * 11f + actor.seedPhase) * 0.08f
            drawIsoBox(camera, p.x + 0.17f + wave * 0.4f, p.x + 0.28f + wave * 0.4f, p.y - 0.05f, p.y + 0.07f, z0 + 0.66f, z0 + 1.32f, bodyTop, bodyLeft, bodyRight)
            drawIsoBox(camera, p.x + 0.17f + wave * 0.6f, p.x + 0.29f + wave * 0.6f, p.y - 0.06f, p.y + 0.08f, z0 + 1.32f, z0 + 1.44f, skinTop, skinLeft, skinRight)
            drawIsoBox(camera, p.x - 0.28f - wave * 0.3f, p.x - 0.17f - wave * 0.3f, p.y - 0.05f, p.y + 0.07f, z0 + 0.58f, z0 + 1.04f, bodyTop, bodyLeft, bodyRight)
        }

        AgentActivity.COFFEE -> {
            val sip = ((sin(phase * 2.2f) + 1f) * 0.5f) * 0.15f
            drawIsoBox(camera, p.x - 0.26f, p.x - 0.17f, p.y - 0.07f, p.y + 0.07f, z0 + 0.36f, z0 + 0.68f, bodyTop, bodyLeft, bodyRight)
            drawIsoBox(camera, p.x + 0.17f, p.x + 0.28f, p.y - 0.16f, p.y + 0.04f, z0 + 0.52f + sip, z0 + 0.68f + sip, bodyTop, bodyLeft, bodyRight)
            drawIsoBox(camera, p.x + 0.18f, p.x + 0.32f, p.y - 0.24f, p.y - 0.10f, z0 + 0.58f + sip, z0 + 0.72f + sip, Color(0xFFFFFBEB), ToneColors.Amber, Color(0xFFB45309))
            val st = (animTime * 0.9f + actor.seedPhase) % 1f
            val steamPt = camera.project(p.x + 0.25f, p.y - 0.17f, z0 + 0.80f + sip + st * 0.32f)
            drawCircle(Color.White.copy(alpha = (1f - st) * 0.7f), radius = 2.2f, center = steamPt)
        }

        AgentActivity.PLAYING -> {
            val cheer = sin(phase * 8f) * 0.11f
            drawIsoBox(camera, p.x - 0.28f, p.x - 0.17f, p.y - 0.08f, p.y + 0.07f, z0 + 0.58f + cheer, z0 + 0.92f + cheer, bodyTop, bodyLeft, bodyRight)
            drawIsoBox(camera, p.x + 0.17f, p.x + 0.28f, p.y - 0.08f, p.y + 0.07f, z0 + 0.58f - cheer, z0 + 0.92f - cheer, bodyTop, bodyLeft, bodyRight)
        }

        AgentActivity.SLEEPING -> Unit
    }

    // Head
    drawIsoBox(camera, p.x - 0.18f, p.x + 0.18f, p.y - 0.16f, p.y + 0.16f, z0 + 0.76f, z0 + 1.12f, skinTop, skinLeft, skinRight)
    // Hair cap
    drawIsoBox(camera, p.x - 0.19f, p.x + 0.19f, p.y - 0.17f, p.y + 0.17f, z0 + 1.02f, z0 + 1.18f, hairTop, hairLeft, Color(0xFF020617))

    // Eyes
    val blink = ((animTime + actor.seedPhase * 2f) % 4.2f) > 4.05f
    if (!blink) {
        val eyeL = camera.project(p.x - 0.07f, p.y + 0.17f, z0 + 0.93f)
        val eyeR = camera.project(p.x + 0.07f, p.y + 0.17f, z0 + 0.93f)
        val eyeRadius = if (actor.activity == AgentActivity.NEEDS_APPROVAL) 2.2f else 1.7f
        drawCircle(Color(0xFF0F172A), radius = eyeRadius, center = eyeL)
        drawCircle(Color(0xFF0F172A), radius = eyeRadius, center = eyeR)
    }

    // Commander Crown
    if (actor.isCommander) {
        val crownZ = z0 + 1.24f + sin(animTime * 3.5f) * 0.04f
        drawIsoBox(camera, p.x - 0.12f, p.x + 0.12f, p.y - 0.10f, p.y + 0.10f, crownZ, crownZ + 0.11f, Color(0xFFFDE047), ToneColors.Amber, Color(0xFFD97706))
    }
}

/**
 * Draws crisp floating Nameplates above EVERY agent with 2D screen-space anti-overlap nudging
 * so even 20–30+ agents stay cleanly legible, followed by top-priority "Tolong!" speech bubbles.
 */
private fun DrawScope.drawAllAgentOverlayLabels(
    camera: IsoCamera,
    actors: List<AgentActor3D>,
    palette: OfficePalette,
    animTime: Float,
    selectedActorId: String?,
    zoomMultiplier: Float,
    textMeasurer: TextMeasurer,
) {
    val denseOverview = actors.size >= 14 && zoomMultiplier < 1.25f
    val fontSizeSp = if (denseOverview) 7.4.sp else 9.0.sp
    val padH = if (denseOverview) 8f else 12f
    val padV = if (denseOverview) 3.5f else 5.5f
    val dotSpace = if (denseOverview) 8f else 11f
    val dotRadius = if (denseOverview) 2.6f else 3.6f

    // Sort priority: Selected & Needs-Approval first so they get ideal anchor positions, then front-to-back
    val ordered = actors.sortedWith(
        compareByDescending<AgentActor3D> { it.accountId == selectedActorId }
            .thenByDescending { it.activity == AgentActivity.NEEDS_APPROVAL }
            .thenByDescending { it.isCommander }
            .thenByDescending { camera.depth(it.pos) },
    )

    val placedRects = mutableListOf<Rect>()
    val placedAnchors = mutableMapOf<String, Pair<Offset, Float>>() // id -> (anchor, pillTop)

    ordered.forEach { actor ->
        val isSelected = actor.accountId == selectedActorId
        val headTopZ = when (actor.activity) {
            AgentActivity.SLEEPING -> actor.pos.z + 0.70f
            AgentActivity.NEEDS_APPROVAL -> actor.pos.z + 1.54f
            else -> actor.pos.z + if (actor.isCommander) 1.52f else 1.34f
        }
        val anchor = camera.project(actor.pos.x, actor.pos.y, headTopZ)
        if (anchor.x < -40f || anchor.x > size.width + 40f || anchor.y < -40f || anchor.y > size.height + 40f) {
            return@forEach
        }

        val shortName = if (denseOverview && actor.name.length > 12) {
            actor.name.take(11) + "…"
        } else {
            actor.name
        }
        val displayLabel = buildString {
            if (actor.isCommander) append("★ ")
            else if (actor.turnOrder != null && (!denseOverview || actor.activity == AgentActivity.WORKING)) append("#${actor.turnOrder} ")
            append(shortName)
        }

        val nameStyle = TextStyle(
            color = palette.labelText,
            fontSize = fontSizeSp,
            fontWeight = FontWeight.SemiBold,
        )
        val measured = textMeasurer.measure(displayLabel, nameStyle)
        val pillW = measured.size.width + padH * 2f + dotSpace
        val pillH = measured.size.height + padV * 2f
        val pillLeft = (anchor.x - pillW / 2f).coerceIn(6f, (size.width - pillW - 6f).coerceAtLeast(6f))
        var pillTop = (anchor.y - pillH - 4f).coerceIn(6f, (size.height - pillH - 6f).coerceAtLeast(6f))

        // Gentle vertical anti-overlap nudge so labels never stack illegibly in 20+ agent offices
        var nudged = false
        for (attempt in 0..3) {
            val candidate = Rect(pillLeft - 2f, pillTop - 1f, pillLeft + pillW + 2f, pillTop + pillH + 1f)
            val collides = placedRects.any { it.overlaps(candidate) }
            if (!collides) break
            pillTop = (pillTop - (pillH + 3f)).coerceAtLeast(6f)
            nudged = true
        }
        placedRects += Rect(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        placedAnchors[actor.accountId] = anchor to pillTop

        // Subtle vertical stem when nudged upward so user sees exactly who the name belongs to
        if (nudged && anchor.y > pillTop + pillH + 3f) {
            drawLine(
                color = actor.activity.badgeColor.copy(alpha = 0.55f),
                start = Offset(anchor.x, pillTop + pillH),
                end = Offset(anchor.x, anchor.y - 2f),
                strokeWidth = 1.2f,
            )
        }

        drawRoundRect(
            color = palette.labelBg,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
        )
        drawRoundRect(
            color = if (isSelected) actor.accentColor else if (actor.activity == AgentActivity.NEEDS_APPROVAL) ToneColors.Rose else palette.labelBorder,
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
            style = Stroke(width = if (isSelected || actor.activity == AgentActivity.NEEDS_APPROVAL) 1.8f else 0.9f),
        )
        drawCircle(
            color = actor.activity.badgeColor,
            radius = dotRadius,
            center = Offset(pillLeft + padH * 0.72f + dotRadius * 0.5f, pillTop + pillH / 2f),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(pillLeft + padH * 0.72f + dotSpace + 1f, pillTop + padV),
        )
    }

    // Final top-most pass: Urgent "Tolong!" Speech Bubbles for agents raising their hand
    ordered.filter { it.speechBubble != null }.forEach { actor ->
        val bubbleText = actor.speechBubble ?: return@forEach
        val (anchor, pillTop) = placedAnchors[actor.accountId] ?: return@forEach
        val bobY = sin(animTime * 6f + actor.seedPhase) * 3.5f
        val bubbleStyle = TextStyle(
            color = Color.White,
            fontSize = 9.2.sp,
            fontWeight = FontWeight.Bold,
        )
        val bMeasured = textMeasurer.measure(bubbleText, bubbleStyle)
        val bPadH = 14f
        val bPadV = 6f
        val bw = bMeasured.size.width + bPadH * 2f
        val bh = bMeasured.size.height + bPadV * 2f
        val bLeft = (anchor.x - bw / 2f).coerceIn(8f, (size.width - bw - 8f).coerceAtLeast(8f))
        val bTop = (pillTop - bh - 10f + bobY).coerceIn(6f, (size.height - bh - 12f).coerceAtLeast(6f))

        drawRoundRect(
            color = Color.Black.copy(alpha = 0.26f),
            topLeft = Offset(bLeft, bTop + 3f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
            color = ToneColors.Rose,
            topLeft = Offset(bLeft, bTop),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(12f, 12f),
        )
        val tailX = anchor.x.coerceIn(bLeft + 12f, bLeft + bw - 12f)
        val tail = Path().apply {
            moveTo(tailX - 5.5f, bTop + bh - 1f)
            lineTo(tailX + 5.5f, bTop + bh - 1f)
            lineTo(tailX, bTop + bh + 7f)
            close()
        }
        drawPath(tail, ToneColors.Rose)
        drawText(bMeasured, topLeft = Offset(bLeft + bPadH, bTop + bPadV))
    }
}

// ---- Core 3D Isometric Geometry Primitives ----

private fun DrawScope.drawFloorQuad(
    camera: IsoCamera,
    minX: Float,
    maxX: Float,
    minY: Float,
    maxY: Float,
    z: Float,
    color: Color,
) {
    val p0 = camera.project(minX, minY, z)
    val p1 = camera.project(maxX, minY, z)
    val p2 = camera.project(maxX, maxY, z)
    val p3 = camera.project(minX, maxY, z)
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawWallPanelY(
    camera: IsoCamera,
    minX: Float,
    maxX: Float,
    y: Float,
    minZ: Float,
    maxZ: Float,
    color: Color,
) {
    val p0 = camera.project(minX, y, minZ)
    val p1 = camera.project(maxX, y, minZ)
    val p2 = camera.project(maxX, y, maxZ)
    val p3 = camera.project(minX, y, maxZ)
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawWallPanelX(
    camera: IsoCamera,
    x: Float,
    minY: Float,
    maxY: Float,
    minZ: Float,
    maxZ: Float,
    color: Color,
) {
    val p0 = camera.project(x, minY, minZ)
    val p1 = camera.project(x, maxY, minZ)
    val p2 = camera.project(x, maxY, maxZ)
    val p3 = camera.project(x, minY, maxZ)
    val path = Path().apply {
        moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawIsoBox(
    camera: IsoCamera,
    minX: Float,
    maxX: Float,
    minY: Float,
    maxY: Float,
    minZ: Float,
    maxZ: Float,
    topColor: Color,
    leftColor: Color,
    rightColor: Color,
) {
    val b00 = camera.project(minX, minY, minZ)
    val b10 = camera.project(maxX, minY, minZ)
    val b11 = camera.project(maxX, maxY, minZ)
    val b01 = camera.project(minX, maxY, minZ)

    val t00 = camera.project(minX, minY, maxZ)
    val t10 = camera.project(maxX, minY, maxZ)
    val t11 = camera.project(maxX, maxY, maxZ)
    val t01 = camera.project(minX, maxY, maxZ)

    val showPosY = camera.cosYaw >= 0f
    val showPosX = camera.sinYaw >= 0f

    val yFacePath = if (showPosY) {
        Path().apply { moveTo(b01.x, b01.y); lineTo(b11.x, b11.y); lineTo(t11.x, t11.y); lineTo(t01.x, t01.y); close() }
    } else {
        Path().apply { moveTo(b00.x, b00.y); lineTo(b10.x, b10.y); lineTo(t10.x, t10.y); lineTo(t00.x, t00.y); close() }
    }
    drawPath(yFacePath, leftColor)

    val xFacePath = if (showPosX) {
        Path().apply { moveTo(b10.x, b10.y); lineTo(b11.x, b11.y); lineTo(t11.x, t11.y); lineTo(t10.x, t10.y); close() }
    } else {
        Path().apply { moveTo(b00.x, b00.y); lineTo(b01.x, b01.y); lineTo(t01.x, t01.y); lineTo(t00.x, t00.y); close() }
    }
    drawPath(xFacePath, rightColor)

    val topPath = Path().apply { moveTo(t00.x, t00.y); lineTo(t10.x, t10.y); lineTo(t11.x, t11.y); lineTo(t01.x, t01.y); close() }
    drawPath(topPath, topColor)
}

private fun lighten(color: Color, factor: Float): Color = Color(
    red = (color.red + (1f - color.red) * factor).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * factor).coerceIn(0f, 1f),
    blue = (color.blue + (1f - color.blue) * factor).coerceIn(0f, 1f),
    alpha = color.alpha,
)

private fun darken(color: Color, factor: Float): Color = Color(
    red = (color.red * (1f - factor)).coerceIn(0f, 1f),
    green = (color.green * (1f - factor)).coerceIn(0f, 1f),
    blue = (color.blue * (1f - factor)).coerceIn(0f, 1f),
    alpha = color.alpha,
)
