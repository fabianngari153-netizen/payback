package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.*
import com.example.ui.theme.*
import kotlin.math.hypot

@Composable
fun GameHud(
    hud: HudSnapshot,
    steeringStyle: SteeringStyle,
    input: InputState,
    onToggleCamera: () -> Unit,
    onPause: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // 1. TOP-LEFT: Rotating Radar Minimap + Health & Nitro Bars
        Row(
            modifier = Modifier.align(Alignment.TopStart),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadarMinimap(
                hud = hud,
                size = 86.dp
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                HudMeterBar(
                    label = if (hud.inVehicle) "RIDE" else "HP",
                    ratio = hud.healthRatio,
                    color = if (hud.healthRatio > 0.35f) RepairGreen else SirenRed
                )
                HudMeterBar(
                    label = "N2O",
                    ratio = hud.nitroRatio,
                    color = ElectricCyan
                )
                if (hud.inVehicle) {
                    Surface(
                        color = HudGlassStrong,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonOrange.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (hud.inHelicopter) "ALT ${hud.altitudeMeters}M" else "${hud.speedKmh}",
                                style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
                                color = if (hud.inHelicopter) ElectricCyan else if (hud.speedKmh > 130) NeonOrange else TextPrimary
                            )
                            Text(
                                text = if (hud.inHelicopter) "• ${hud.speedKmh}K" else "KM/H",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. TOP-RIGHT: Heat Stars, Objective Badge, Timer, Score/Cash + Camera & Pause buttons
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mode countdown timer (Blitz, Kingpin, Swag, Brawl, Conquest)
                if (hud.mode == GameMode.BLITZ || hud.mode == GameMode.KINGPIN || hud.mode == GameMode.SWAG || hud.mode == GameMode.BRAWL || hud.mode == GameMode.CONQUEST) {
                    val sec = hud.modeTimerSeconds.toInt().coerceAtLeast(0)
                    Surface(
                        color = HudGlassStrong,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (sec <= 15) SirenRed else ArcadeGold
                        )
                    ) {
                        Text(
                            text = String.format("%d:%02d", sec / 60, sec % 60),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
                            color = if (sec <= 15) SirenRed else ArcadeGold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                // Dynamic Payback 2 objective badge!
                hud.objectiveBadge?.let { badge ->
                    val accent = Color(hud.objectiveAccentHex)
                    Surface(
                        color = HudGlassStrong,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, accent)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleCamera,
                    modifier = Modifier
                        .background(HudGlassStrong, CircleShape)
                        .testTag("hud_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = stringResource(R.string.cd_camera),
                        tint = ElectricCyan
                    )
                }
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .background(HudGlassStrong, CircleShape)
                        .testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = TextPrimary
                    )
                }
            }

            // Score & Cash pill
            Surface(
                color = HudGlassStrong,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateOutline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$${hud.cash}",
                        style = MaterialTheme.typography.labelLarge,
                        color = RepairGreen
                    )
                    Text(
                        text = "${hud.score}",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = TextPrimary
                    )
                    if (hud.combo > 1) {
                        Text(
                            text = "x${hud.combo}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonOrange
                        )
                    }
                }
            }

            // Heat Stars (1–5) — pulses red/blue when patrol is active!
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val flash = ((System.currentTimeMillis() / 220L) % 2L == 0L)
                for (starIdx in 1..5) {
                    val active = starIdx <= hud.heatLevel
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = when {
                            active && flash -> SirenRed
                            active -> SirenBlue
                            else -> Color.White.copy(alpha = 0.2f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 3. TOP-CENTER: Transient Stunt / Event Toast Banner
        AnimatedVisibility(
            visible = hud.eventBanner != null && hud.arrestProgress <= 0.02f,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 108.dp)
        ) {
            hud.eventBanner?.let { banner ->
                Surface(
                    color = HudGlassStrong,
                    shape = RoundedCornerShape(50),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(hud.eventBannerColor))
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                        color = Color(hud.eventBannerColor),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // 3b. TOP-CENTER: Police Arrest / BUSTED! Progress Indicator
        AnimatedVisibility(
            visible = hud.arrestProgress > 0.02f,
            enter = scaleIn() + fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
        ) {
            val flashRed = ((System.currentTimeMillis() / 160L) % 2L == 0L)
            val alertColor = if (flashRed) SirenRed else SirenBlue
            Surface(
                color = HudGlassStrong,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, alertColor)
            ) {
                Column(
                    modifier = Modifier
                        .width(220.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Police arresting warning",
                            tint = alertColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (hud.arrestProgress > 0.65f) "HOLD STILL! BUSTED!" else "POLICE ARRESTING...",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = alertColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(hud.arrestProgress.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(alertColor)
                        )
                    }
                }
            }
        }

        // 4. BOTTOM-CENTER: Dynamic Enter / Exit Vehicle Chip
        val showEnter = !hud.inVehicle && hud.nearbyVehicleName != null
        val showExit = hud.inVehicle && hud.mode != GameMode.RACE
        AnimatedVisibility(
            visible = showEnter || showExit,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            val nearIsHeli = hud.nearbyVehicleName?.let {
                it.contains("SKY") || it.contains("AIR") || it.contains("WARHAWK")
            } == true
            val label = if (showEnter) {
                if (nearIsHeli) "FLY ${hud.nearbyVehicleName}" else "DRIVE ${hud.nearbyVehicleName}"
            } else {
                if (hud.inHelicopter) "BAIL OUT" else "EXIT"
            }
            val accent = if (showEnter) NeonOrange else TextSecondary
            Button(
                onClick = { input.interactPressed = true },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (showEnter) NeonOrange else HudGlassStrong,
                    contentColor = if (showEnter) ObsidianBg else TextPrimary
                ),
                border = if (!showEnter) androidx.compose.foundation.BorderStroke(1.dp, SlateOutline) else null,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(if (showEnter) "enter_vehicle_button" else "exit_vehicle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsCar,
                    contentDescription = stringResource(
                        if (showEnter) R.string.cd_enter_vehicle else R.string.cd_exit_vehicle
                    ),
                    modifier = Modifier.size(18.dp),
                    tint = if (showEnter) ObsidianBg else accent
                )
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }

        // 5. BOTTOM-LEFT CONTROLS (Joystick on foot OR Steer buttons / Joystick when driving)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 6.dp)
        ) {
            if (!hud.inVehicle || steeringStyle == SteeringStyle.JOYSTICK) {
                VirtualThumbstick(
                    onMove = { mx, my ->
                        input.moveX = mx
                        input.moveY = my
                    },
                    modifier = Modifier.testTag("virtual_joystick")
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "L",
                        cd = stringResource(R.string.cd_steer_left),
                        size = 70.dp,
                        accent = ElectricCyan,
                        tag = "steer_left_button",
                        onHoldChanged = { input.steerLeft = it }
                    )
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "R",
                        cd = stringResource(R.string.cd_steer_right),
                        size = 70.dp,
                        accent = ElectricCyan,
                        tag = "steer_right_button",
                        onHoldChanged = { input.steerRight = it }
                    )
                }
            }
        }

        // 6. BOTTOM-RIGHT CONTROLS (Gas/Brake/Nitro/Pulse OR Jump/Pulse on foot)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (hud.inVehicle) {
                val weaponAccent = Color(hud.weaponAccentHex)
                // Helicopter altitude climb / descend row!
                if (hud.inHelicopter) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldControlButton(
                            icon = Icons.Default.KeyboardArrowDown,
                            label = "DOWN",
                            cd = "Descend",
                            size = 56.dp,
                            accent = ArcadeGold,
                            tag = "heli_down_button",
                            onHoldChanged = { input.altitudeDown = it }
                        )
                        HoldControlButton(
                            icon = Icons.Default.KeyboardArrowUp,
                            label = "UP",
                            cd = "Climb",
                            size = 56.dp,
                            accent = ElectricCyan,
                            tag = "heli_up_button",
                            onHoldChanged = { input.altitudeUp = it }
                        )
                    }
                }
                // Top action row: Weapon Switch (or RC Detonate!) + Fire + Nitro Boost
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hud.isRcCar) {
                        ActionTapButton(
                            icon = Icons.Default.LocalFireDepartment,
                            label = "BOOM",
                            cd = "Detonate RC Nitro",
                            size = 58.dp,
                            accent = SirenRed,
                            tag = "rc_detonate_button",
                            onClick = { input.detonatePressed = true }
                        )
                    } else if (!hud.isHeavyArmed) {
                        ActionTapButton(
                            icon = Icons.Default.SwapHoriz,
                            label = hud.weaponName,
                            cd = "Switch weapon",
                            size = 54.dp,
                            accent = weaponAccent,
                            tag = "weapon_cycle_button",
                            onClick = { input.weaponCyclePressed = true }
                        )
                    }
                    ActionTapButton(
                        icon = Icons.Default.Bolt,
                        label = if (hud.isHeavyArmed) hud.weaponName else "FIRE",
                        cd = stringResource(R.string.cd_pulse),
                        size = 58.dp,
                        accent = weaponAccent,
                        tag = "pulse_button",
                        onClick = { input.pulsePressed = true }
                    )
                    HoldControlButton(
                        icon = Icons.Default.LocalFireDepartment,
                        label = "N2O",
                        cd = stringResource(R.string.cd_nitro),
                        size = 60.dp,
                        accent = NeonOrange,
                        tag = "nitro_button",
                        onHoldChanged = { input.nitro = it }
                    )
                }
                // Main pedal row: Brake/Drift + Gas
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldControlButton(
                        icon = Icons.Default.Stop,
                        label = if (hud.inHelicopter) "BACK" else "DRIFT",
                        cd = stringResource(R.string.cd_brake),
                        size = 66.dp,
                        accent = SirenRed,
                        tag = "brake_button",
                        onHoldChanged = { input.brake = it }
                    )
                    HoldControlButton(
                        icon = Icons.Default.KeyboardArrowUp,
                        label = if (hud.inHelicopter) "FWD" else "GAS",
                        cd = stringResource(R.string.cd_gas),
                        size = 78.dp,
                        accent = RepairGreen,
                        tag = "gas_button",
                        onHoldChanged = { input.gas = it }
                    )
                }
            } else {
                // On-foot action controls: Weapon Switch, Fire, Jump
                val weaponAccent = Color(hud.weaponAccentHex)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionTapButton(
                        icon = Icons.Default.SwapHoriz,
                        label = hud.weaponName,
                        cd = "Switch weapon",
                        size = 56.dp,
                        accent = weaponAccent,
                        tag = "weapon_cycle_button",
                        onClick = { input.weaponCyclePressed = true }
                    )
                    ActionTapButton(
                        icon = Icons.Default.Bolt,
                        label = "FIRE",
                        cd = stringResource(R.string.cd_pulse),
                        size = 68.dp,
                        accent = weaponAccent,
                        tag = "pulse_button",
                        onClick = { input.pulsePressed = true }
                    )
                    ActionTapButton(
                        icon = Icons.Default.KeyboardDoubleArrowUp,
                        label = "JUMP",
                        cd = stringResource(R.string.cd_jump),
                        size = 76.dp,
                        accent = NeonOrange,
                        tag = "jump_button",
                        onClick = { input.jumpPressed = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun HudMeterBar(label: String, ratio: Float, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier.width(30.dp)
        )
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(HudGlassStrong)
                .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
private fun HoldControlButton(
    icon: ImageVector,
    label: String,
    cd: String,
    size: Dp,
    accent: Color,
    tag: String,
    onHoldChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val currentCallback by rememberUpdatedState(onHoldChanged)

    DisposableEffect(Unit) {
        onDispose { currentCallback(false) }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(20.dp))
            .background(if (pressed) accent.copy(alpha = 0.85f) else HudGlassStrong)
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (pressed) Color.White else accent.copy(alpha = 0.72f),
                shape = RoundedCornerShape(20.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentCallback(true)
                    waitForUpOrCancellation()
                    pressed = false
                    currentCallback(false)
                }
            }
            .semantics { contentDescription = cd }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) ObsidianBg else accent,
                modifier = Modifier.size((size.value * 0.40f).dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (pressed) ObsidianBg else TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ActionTapButton(
    icon: ImageVector,
    label: String,
    cd: String,
    size: Dp,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val currentClick by rememberUpdatedState(onClick)

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) accent else HudGlassStrong)
            .border(
                width = if (pressed) 2.5.dp else 1.8.dp,
                color = if (pressed) Color.White else accent.copy(alpha = 0.85f),
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentClick()
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
            .semantics { contentDescription = cd }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) ObsidianBg else accent,
                modifier = Modifier.size((size.value * 0.40f).dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (pressed) ObsidianBg else TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VirtualThumbstick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val currentMove by rememberUpdatedState(onMove)
    val maxRadius = 110f

    DisposableEffect(Unit) {
        onDispose { currentMove(0f, 0f) }
    }

    Box(
        modifier = modifier
            .size(124.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    fun update(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        currentMove(
                            (clamped.x / maxRadius).coerceIn(-1f, 1f),
                            (clamped.y / maxRadius).coerceIn(-1f, 1f)
                        )
                    }
                    update(down.position)
                    drag(down.id) { change ->
                        update(change.position)
                        change.consume()
                    }
                    knobOffset = Offset.Zero
                    currentMove(0f, 0f)
                }
            }
            .semantics { contentDescription = "Movement thumbstick" }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val baseR = this.size.minDimension * 0.44f
            // Outer base ring
            drawCircle(
                color = Color(0x9E091224),
                radius = baseR,
                center = center
            )
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.55f),
                radius = baseR,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
            // Inner knob
            val knobPos = Offset(
                x = center.x + (knobOffset.x / maxRadius) * (baseR * 0.65f),
                y = center.y + (knobOffset.y / maxRadius) * (baseR * 0.65f)
            )
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.85f),
                radius = baseR * 0.36f,
                center = knobPos
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.8f),
                radius = baseR * 0.16f,
                center = knobPos
            )
        }
    }
}
