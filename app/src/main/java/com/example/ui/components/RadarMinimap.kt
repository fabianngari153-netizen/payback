package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.CityConfig
import com.example.game.HudSnapshot
import com.example.game.RadarBlipKind
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MagentaPulse
import com.example.ui.theme.NeonOrange
import com.example.ui.theme.RepairGreen
import com.example.ui.theme.SirenBlue
import com.example.ui.theme.SirenRed
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarMinimap(
    hud: HudSnapshot,
    size: Dp = 104.dp,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(
                width = 2.dp,
                color = if (hud.heatLevel > 0) SirenRed.copy(alpha = 0.85f) else ElectricCyan.copy(alpha = 0.7f),
                shape = CircleShape
            )
            .semantics { contentDescription = "City radar minimap" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = w * 0.5f
        val viewRange = 88f
        val scale = radius / viewRange

        // Ocean / base background
        drawCircle(color = Color(0xD6081224), radius = radius, center = Offset(cx, cy))

        // Rotate world around player heading so "up" is always forward!
        val yawDeg = Math.toDegrees(hud.playerYaw.toDouble()).toFloat()

        rotate(degrees = yawDeg, pivot = Offset(cx, cy)) {
            // Draw road grid lines relative to player
            val roadStroke = (CityConfig.ROAD_WIDTH * scale).coerceAtLeast(3f)
            val roadColor = Color(0xFF283A5E)

            for (rc in CityConfig.ROAD_CENTERS) {
                val relX = (rc - hud.playerX) * scale
                val relZ = -(rc - hud.playerZ) * scale
                // Vertical road (North-South in world)
                val xScreen = cx - relX
                val zStart = cy - (-132f - hud.playerZ) * scale
                val zEnd = cy - (132f - hud.playerZ) * scale
                drawLine(
                    color = roadColor,
                    start = Offset(xScreen, zStart),
                    end = Offset(xScreen, zEnd),
                    strokeWidth = roadStroke
                )
                // Horizontal road (East-West in world)
                val yScreen = cy + relZ
                val xStart = cx - (-132f - hud.playerX) * scale
                val xEnd = cx - (132f - hud.playerX) * scale
                drawLine(
                    color = roadColor,
                    start = Offset(xStart, yScreen),
                    end = Offset(xEnd, yScreen),
                    strokeWidth = roadStroke
                )
            }

            // World perimeter outline
            val bLeft = cx - (-CityConfig.WORLD_LIMIT - hud.playerX) * scale
            val bRight = cx - (CityConfig.WORLD_LIMIT - hud.playerX) * scale
            val bTop = cy - (-CityConfig.WORLD_LIMIT - hud.playerZ) * scale
            val bBot = cy - (CityConfig.WORLD_LIMIT - hud.playerZ) * scale
            drawRect(
                color = ElectricCyan.copy(alpha = 0.25f),
                topLeft = Offset(minOf(bLeft, bRight), minOf(bTop, bBot)),
                size = Size(kotlin.math.abs(bRight - bLeft), kotlin.math.abs(bBot - bTop)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )

            // Draw entity blips
            val flashRed = ((System.currentTimeMillis() / 180L) % 2L == 0L)
            for (blip in hud.blips) {
                val dx = -(blip.x - hud.playerX) * scale
                val dz = -(blip.z - hud.playerZ) * scale
                val distSq = dx * dx + dz * dz
                val maxR = radius * 0.90f
                val bx: Float
                val by: Float
                val isObjective = blip.kind == RadarBlipKind.CHECKPOINT ||
                    blip.kind == RadarBlipKind.GARAGE ||
                    blip.kind == RadarBlipKind.CROWN ||
                    blip.kind == RadarBlipKind.SWAG_BAG ||
                    blip.kind == RadarBlipKind.SWAG_BASE ||
                    blip.kind == RadarBlipKind.TURF_ZONE
                if (isObjective) {
                    if (distSq > maxR * maxR) {
                        val d = kotlin.math.sqrt(distSq)
                        bx = cx + dx / d * maxR
                        by = cy + dz / d * maxR
                    } else {
                        bx = cx + dx
                        by = cy + dz
                    }
                } else {
                    if (distSq > maxR * maxR) continue
                    bx = cx + dx
                    by = cy + dz
                }

                when (blip.kind) {
                    RadarBlipKind.CAR -> drawCircle(Color(0xFFB5C7E8), radius = 2.6f, center = Offset(bx, by))
                    RadarBlipKind.PED -> drawCircle(Color(0xFF7D93B8).copy(alpha = 0.55f), radius = 1.6f, center = Offset(bx, by))
                    RadarBlipKind.PATROL -> drawCircle(
                        color = if (flashRed) SirenRed else SirenBlue,
                        radius = 4.5f,
                        center = Offset(bx, by)
                    )
                    RadarBlipKind.CHOPPER -> {
                        drawCircle(ElectricCyan.copy(alpha = 0.35f), radius = 7.4f, center = Offset(bx, by))
                        drawCircle(Color.White, radius = 3.2f, center = Offset(bx, by))
                    }
                    RadarBlipKind.RIVAL -> drawCircle(MagentaPulse, radius = 4.4f, center = Offset(bx, by))
                    RadarBlipKind.BRAWL_TARGET -> {
                        drawCircle(MagentaPulse.copy(alpha = 0.35f), radius = 7.2f, center = Offset(bx, by))
                        drawCircle(SirenRed, radius = 4.2f, center = Offset(bx, by))
                    }
                    RadarBlipKind.PICKUP -> drawCircle(ArcadeGold, radius = 3.0f, center = Offset(bx, by))
                    RadarBlipKind.GARAGE -> drawCircle(RepairGreen, radius = 5.0f, center = Offset(bx, by))
                    RadarBlipKind.CHECKPOINT -> {
                        drawCircle(ArcadeGold.copy(alpha = 0.35f), radius = 8f, center = Offset(bx, by))
                        drawCircle(ArcadeGold, radius = 4.8f, center = Offset(bx, by))
                    }
                    RadarBlipKind.CROWN -> {
                        drawCircle(ArcadeGold.copy(alpha = 0.42f), radius = 8.5f, center = Offset(bx, by))
                        drawCircle(Color.White, radius = 3.6f, center = Offset(bx, by))
                    }
                    RadarBlipKind.SWAG_BAG -> {
                        drawCircle(RepairGreen.copy(alpha = 0.40f), radius = 8.2f, center = Offset(bx, by))
                        drawCircle(RepairGreen, radius = 4.8f, center = Offset(bx, by))
                    }
                    RadarBlipKind.SWAG_BASE -> {
                        drawCircle(ElectricCyan.copy(alpha = 0.40f), radius = 8.6f, center = Offset(bx, by))
                        drawCircle(ElectricCyan, radius = 4.8f, center = Offset(bx, by))
                    }
                    RadarBlipKind.TURF_ZONE -> {
                        val zoneCol = if (flashRed) ElectricCyan else ArcadeGold
                        drawCircle(zoneCol.copy(alpha = 0.36f), radius = 8.8f, center = Offset(bx, by))
                        drawCircle(zoneCol, radius = 4.6f, center = Offset(bx, by))
                    }
                }
            }
        }

        // Subtle radar range ring
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = radius * 0.5f,
            center = Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f)
        )

        // Player directional arrow fixed at center pointing straight UP
        val arrowPath = Path().apply {
            moveTo(cx, cy - 8f)
            lineTo(cx - 5.5f, cy + 6f)
            lineTo(cx, cy + 2.8f)
            lineTo(cx + 5.5f, cy + 6f)
            close()
        }
        drawPath(arrowPath, color = NeonOrange)
        drawPath(
            arrowPath,
            color = Color.White,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
        )

        // Compass N indicator along top rim
        val nAngle = Math.toRadians((yawDeg - 90.0)).toFloat()
        val nx = cx + cos(nAngle) * (radius - 7f)
        val ny = cy + sin(nAngle) * (radius - 7f)
        drawCircle(color = NeonOrange.copy(alpha = 0.9f), radius = 2.6f, center = Offset(nx, ny))
    }
}
