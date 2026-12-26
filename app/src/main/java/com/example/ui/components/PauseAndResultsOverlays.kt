package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun PauseOverlay(
    cameraMode: CameraMode,
    timeOfDay: TimeOfDay,
    steeringStyle: SteeringStyle,
    soundEnabled: Boolean,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleCamera: () -> Unit,
    onSelectTime: (TimeOfDay) -> Unit,
    onToggleSteering: () -> Unit,
    onToggleSound: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PAUSED",
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary
                )

                // Quick settings rows
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingTile(
                        label = cameraMode.label,
                        icon = Icons.Default.Videocam,
                        tint = ElectricCyan,
                        modifier = Modifier.weight(1f),
                        tag = "pause_camera_button",
                        onClick = onToggleCamera
                    )
                    SettingTile(
                        label = steeringStyle.label,
                        icon = Icons.Default.SportsEsports,
                        tint = ArcadeGold,
                        modifier = Modifier.weight(1f),
                        tag = "pause_steering_button",
                        onClick = onToggleSteering
                    )
                    SettingTile(
                        label = if (soundEnabled) "SFX ON" else "MUTED",
                        icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        tint = if (soundEnabled) RepairGreen else TextMuted,
                        modifier = Modifier.weight(1f),
                        tag = "pause_sound_button",
                        onClick = onToggleSound
                    )
                }

                // Time of Day switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeOfDay.entries.forEach { tod ->
                        val active = tod == timeOfDay
                        FilterChip(
                            selected = active,
                            onClick = { onSelectTime(tod) },
                            label = {
                                Text(
                                    tod.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pause_time_${tod.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("resume_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonOrange, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.titleLarge)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("restart_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_restart), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onMainMenu,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_menu), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun ResultsOverlay(
    hud: HudSnapshot,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit
) {
    val isRace = hud.mode == GameMode.RACE
    val headline = when {
        hud.busted -> "BUSTED!"
        isRace && hud.finalRank == 1 -> "1ST PLACE!"
        isRace -> "FINISHED #${hud.finalRank}"
        hud.mode == GameMode.KINGPIN && hud.finalRank == 1 -> "KINGPIN CROWNED!"
        hud.mode == GameMode.KINGPIN -> "CROWN RUN OVER"
        hud.mode == GameMode.SWAG && hud.finalRank == 1 -> "HEIST COMPLETE!"
        hud.mode == GameMode.SWAG -> "TIME'S UP"
        hud.mode == GameMode.BRAWL && hud.finalRank == 1 -> "KO CHAMPION!"
        hud.mode == GameMode.BRAWL -> "BRAWL COMPLETE"
        hud.mode == GameMode.CONQUEST && hud.finalRank == 1 -> "TURF SECURED!"
        hud.mode == GameMode.CONQUEST -> "TURF WAR OVER"
        else -> "RAMPAGE COMPLETE!"
    }
    val accent = when {
        hud.busted -> SirenRed
        hud.finalRank == 1 && (hud.mode == GameMode.RACE || hud.mode == GameMode.KINGPIN) -> ArcadeGold
        hud.mode == GameMode.SWAG -> RepairGreen
        hud.mode == GameMode.BRAWL -> MagentaPulse
        hud.mode == GameMode.CONQUEST -> ElectricCyan
        else -> NeonOrange
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = androidx.compose.foundation.BorderStroke(2.dp, accent.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (hud.busted) Icons.Default.Gavel else Icons.Default.EmojiEvents,
                    contentDescription = if (hud.busted) "Arrested by police" else "Match trophy",
                    tint = accent,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp),
                    color = accent
                )
                if (hud.busted) {
                    Text(
                        text = "METRO PD INTERCEPTED YOU • BAIL -$150",
                        style = MaterialTheme.typography.labelSmall,
                        color = SirenBlue
                    )
                }
                if (hud.isNewRecord) {
                    Surface(
                        color = RepairGreen.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RepairGreen)
                    ) {
                        Text(
                            text = "NEW RECORD!",
                            style = MaterialTheme.typography.labelSmall,
                            color = RepairGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    color = SlateSurfaceElevated,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatRow(
                            label = if (isRace) "RACE TIME" else "FINAL SCORE",
                            value = if (isRace) String.format(Locale.US, "%.1fs", hud.finalTimeSeconds) else "${hud.score}",
                            valueColor = TextPrimary
                        )
                        StatRow(
                            label = if (hud.busted) "BAIL FINE" else "CASH EARNED",
                            value = if (hud.busted) "-$150" else "+$${hud.cash}",
                            valueColor = if (hud.busted) SirenRed else RepairGreen
                        )
                        if (hud.mode == GameMode.BRAWL) {
                            StatRow(label = "KNOCKOUTS", value = "${hud.knockouts}", valueColor = MagentaPulse)
                        } else {
                            StatRow(label = "BEST COMBO", value = "x${hud.bestCombo}", valueColor = ElectricCyan)
                        }
                        StatRow(label = "STUNTS / CRATES", value = "${hud.stuntsDone} / ${hud.cratesSmashed}", valueColor = ArcadeGold)
                    }
                }

                Button(
                    onClick = onPlayAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_again_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("PLAY AGAIN", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("results_menu_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.btn_menu), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp), color = valueColor)
    }
}

@Composable
private fun SettingTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = SlateSurfaceElevated,
        modifier = modifier
            .height(64.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
        }
    }
}
