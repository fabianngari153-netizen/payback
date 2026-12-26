package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.*
import com.example.ui.theme.*

@Composable
fun MainMenuOverlay(
    selectedMode: GameMode,
    matchConfig: MatchConfig,
    timeOfDay: TimeOfDay,
    selectedPaint: PaintColorOption,
    cameraMode: CameraMode,
    soundEnabled: Boolean,
    totalCash: Int,
    bestScore: Int,
    onSelectMode: (GameMode) -> Unit,
    onCycleTraffic: () -> Unit,
    onCycleHeatStart: () -> Unit,
    onSelectStartingVehicle: (VehicleKind) -> Unit,
    onSelectTime: (TimeOfDay) -> Unit,
    onSelectPaint: (PaintColorOption) -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSound: () -> Unit,
    onPlay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ObsidianBg.copy(alpha = 0.88f),
                        ObsidianBg.copy(alpha = 0.45f),
                        ObsidianBg.copy(alpha = 0.68f)
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // === LEFT PANE: Brand Wordmark + Custom Match Setup + PLAY CTA ===
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top chips + Title
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = HudGlassStrong,
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, RepairGreen.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "$$totalCash",
                                style = MaterialTheme.typography.labelMedium,
                                color = RepairGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (bestScore > 0) {
                            Surface(
                                color = HudGlassStrong,
                                shape = RoundedCornerShape(50),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ArcadeGold.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.EmojiEvents, null, tint = ArcadeGold, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = when (selectedMode) {
                                            GameMode.RACE -> "${bestScore}s"
                                            GameMode.SWAG -> "$bestScore bags"
                                            GameMode.BRAWL -> "$bestScore KOs"
                                            GameMode.CONQUEST -> "$bestScore pts"
                                            else -> "$bestScore"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ArcadeGold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.title_metro),
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.title_chaos),
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                            color = NeonOrange
                        )
                    }
                }

                // Compact Payback 2 Custom Match Setup Panel
                Surface(
                    color = HudGlassStrong,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SlateOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Starting Ride Selector Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VehicleKind.entries.forEach { kind ->
                                val active = matchConfig.startingVehicle == kind
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) ElectricCyan else SlateSurfaceElevated)
                                        .clickable { onSelectStartingVehicle(kind) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("ride_${kind.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = kind.shortName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) ObsidianBg else TextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Traffic Density + Starting Heat + Lighting Mood row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SetupCycleChip(
                                prefix = "TRAF",
                                value = matchConfig.trafficDensity.label,
                                accent = ElectricCyan,
                                modifier = Modifier.weight(1f),
                                tag = "cycle_traffic_button",
                                onClick = onCycleTraffic
                            )
                            SetupCycleChip(
                                prefix = "HEAT",
                                value = matchConfig.heatStart.label,
                                accent = if (matchConfig.heatStart.stars > 0) SirenRed else RepairGreen,
                                modifier = Modifier.weight(1f),
                                tag = "cycle_heat_button",
                                onClick = onCycleHeatStart
                            )
                        }

                        // Time of Day & Paint Swatches Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TimeOfDay.entries.forEach { tod ->
                                    val active = tod == timeOfDay
                                    val bg by animateColorAsState(if (active) NeonOrange else SlateSurfaceElevated, label = "tod")
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .clickable { onSelectTime(tod) }
                                            .padding(horizontal = 7.dp, vertical = 6.dp)
                                            .testTag("time_${tod.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tod.label.take(3),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) ObsidianBg else TextSecondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                PLAYER_PAINT_OPTIONS.take(5).forEach { opt ->
                                    val active = opt.id == selectedPaint.id
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(30.dp)
                                            .clickable { onSelectPaint(opt) }
                                            .testTag("paint_${opt.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (active) 22.dp else 16.dp)
                                                .clip(CircleShape)
                                                .background(Color(opt.hex))
                                                .border(
                                                    width = if (active) 2.dp else 1.dp,
                                                    color = if (active) Color.White else Color.White.copy(alpha = 0.25f),
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Giant Bold PLAY Button!
                Button(
                    onClick = onPlay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("play_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonOrange, contentColor = ObsidianBg),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.btn_play)}  ${selectedMode.displayLabel}",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // === RIGHT PANE: Utility Toggles + 6 Payback 2 Game Mode Cards Grid ===
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SELECT EVENT MODE",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onToggleCamera,
                            modifier = Modifier
                                .background(HudGlassStrong, CircleShape)
                                .testTag("menu_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = stringResource(R.string.cd_camera),
                                tint = if (cameraMode == CameraMode.CHASE) ElectricCyan else ArcadeGold
                            )
                        }
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier
                                .background(HudGlassStrong, CircleShape)
                                .testTag("menu_sound_button")
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = stringResource(R.string.cd_sound_toggle),
                                tint = if (soundEnabled) TextPrimary else TextMuted
                            )
                        }
                    }
                }

                // 2x3 Grid of ALL 6 Payback 2 Modes!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactModeCard(
                            title = stringResource(R.string.mode_free_roam),
                            desc = "Open sandbox city",
                            drawableRes = R.drawable.img_mode_freeroam_1798283054570,
                            icon = Icons.Default.Explore,
                            accent = ElectricCyan,
                            selected = selectedMode == GameMode.FREE_ROAM,
                            tag = "mode_free_roam",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.FREE_ROAM) }
                        )
                        CompactModeCard(
                            title = stringResource(R.string.mode_rampage),
                            desc = "90s smash & drift",
                            drawableRes = R.drawable.img_mode_blitz_1798283053768,
                            icon = Icons.Default.LocalFireDepartment,
                            accent = NeonOrange,
                            selected = selectedMode == GameMode.BLITZ,
                            tag = "mode_blitz",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.BLITZ) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactModeCard(
                            title = stringResource(R.string.mode_race),
                            desc = "3-lap rival circuit",
                            drawableRes = R.drawable.img_mode_race_1798283053616,
                            icon = Icons.Default.Flag,
                            accent = ArcadeGold,
                            selected = selectedMode == GameMode.RACE,
                            tag = "mode_race",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.RACE) }
                        )
                        CompactModeCard(
                            title = stringResource(R.string.mode_kingpin),
                            desc = "Hold the crown 45s",
                            drawableRes = R.drawable.img_mode_freeroam_1798283054570,
                            icon = Icons.Default.WorkspacePremium,
                            accent = ArcadeGold,
                            selected = selectedMode == GameMode.KINGPIN,
                            tag = "mode_kingpin",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.KINGPIN) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactModeCard(
                            title = stringResource(R.string.mode_swag),
                            desc = "Grab bags → base",
                            drawableRes = R.drawable.img_mode_blitz_1798283053768,
                            icon = Icons.Default.ShoppingBag,
                            accent = RepairGreen,
                            selected = selectedMode == GameMode.SWAG,
                            tag = "mode_swag",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.SWAG) }
                        )
                        CompactModeCard(
                            title = stringResource(R.string.mode_brawl),
                            desc = "10 pulse & ram KOs",
                            drawableRes = R.drawable.img_mode_race_1798283053616,
                            icon = Icons.Default.Bolt,
                            accent = MagentaPulse,
                            selected = selectedMode == GameMode.BRAWL,
                            tag = "mode_brawl",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMode(GameMode.BRAWL) }
                        )
                    }
                    CompactModeCard(
                        title = stringResource(R.string.mode_conquest),
                        desc = "Capture & hold zones A, B & C across the city",
                        drawableRes = R.drawable.img_mode_freeroam_1798283054570,
                        icon = Icons.Default.GpsFixed,
                        accent = ElectricCyan,
                        selected = selectedMode == GameMode.CONQUEST,
                        tag = "mode_conquest",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectMode(GameMode.CONQUEST) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupCycleChip(
    prefix: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = SlateSurfaceElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(40.dp)
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(prefix, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(value, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CompactModeCard(
    title: String,
    desc: String,
    drawableRes: Int,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.97f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "mScale"
    )
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null

    Surface(
        modifier = modifier
            .height(82.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = HudGlassStrong,
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) accent else SlateOutline
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = drawableRes,
                contentDescription = title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.90f),
                                ObsidianBg.copy(alpha = 0.62f),
                                ObsidianBg.copy(alpha = 0.35f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (selected) accent else TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
