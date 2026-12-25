package com.novahub.emulator.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.model.LiveTelemetry
import com.novahub.emulator.ui.theme.NovaColors

/**
 * Compact floating HUD shown during active game sessions with live FPS, RAM, Temp, CPU
 * and expandable quick-tuning drawer.
 */
@Composable
fun FloatingHudOverlay(
    telemetry: LiveTelemetry,
    engineBadge: String,
    controlsVisible: Boolean,
    controlsOpacity: Float,
    fpsLimit: Int,
    onToggleControls: () -> Unit,
    onOpacityChange: (Float) -> Unit,
    onCycleFpsLimit: () -> Unit,
    onExitSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val fpsColor = when {
        telemetry.fps >= 50 -> NovaColors.Emerald
        telemetry.fps >= 30 -> NovaColors.Amber
        else -> NovaColors.Coral
    }
    val tempColor = when {
        telemetry.batteryTempC >= 44f -> NovaColors.Coral
        telemetry.batteryTempC >= 39f -> NovaColors.Amber
        else -> NovaColors.Cyan
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xD80A0F17))
                .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(14.dp))
                .clickable { expanded = !expanded }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HudChip("FPS", "${telemetry.fps}", fpsColor)
            HudChip("CPU", "${telemetry.cpuLoadPercent}%", NovaColors.Cyan)
            HudChip("RAM", "${telemetry.ramUsedMb / 1024.0}".take(3) + "G", NovaColors.Violet)
            HudChip("TEMP", "${"%.1f".format(telemetry.batteryTempC)}°", tempColor)
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = "Painel rápido",
                tint = NovaColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .width(240.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEA0D131D))
                    .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = engineBadge,
                    color = NovaColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickActionPill(
                        label = if (controlsVisible) "Controles ON" else "Controles OFF",
                        icon = Icons.Default.Gamepad,
                        active = controlsVisible,
                        onClick = onToggleControls,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionPill(
                        label = "${fpsLimit} FPS",
                        icon = Icons.Default.Speed,
                        active = true,
                        onClick = onCycleFpsLimit,
                        modifier = Modifier.weight(1f)
                    )
                }
                Column {
                    Text(
                        text = "Opacidade dos botões: ${(controlsOpacity * 100).toInt()}%",
                        color = NovaColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Slider(
                        value = controlsOpacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.25f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = NovaColors.Cyan,
                            activeTrackColor = NovaColors.Cyan
                        )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NovaColors.Coral.copy(alpha = 0.16f))
                        .border(1.dp, NovaColors.Coral.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onExitSession)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = null,
                        tint = NovaColors.Coral,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Encerrar Sessão",
                        color = NovaColors.Coral,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HudChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = NovaColors.TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (active) NovaColors.Cyan else NovaColors.TextSecondary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
