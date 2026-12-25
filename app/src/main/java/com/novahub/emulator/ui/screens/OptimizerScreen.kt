package com.novahub.emulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.model.DeviceSpecs
import com.novahub.emulator.model.LiveTelemetry
import com.novahub.emulator.model.OptimizationProfile
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors

@Composable
fun OptimizerScreen(
    specs: DeviceSpecs,
    telemetry: LiveTelemetry,
    boostMessage: String?,
    isBoosting: Boolean,
    onRunBoost: () -> Unit,
    onApplyGlobalProfile: (OptimizationProfile) -> Unit
) {
    var selectedGlobal by remember { mutableStateOf(OptimizationProfile.BALANCED) }

    val ramRatio = if (telemetry.ramTotalMb > 0) {
        (telemetry.ramUsedMb.toFloat() / telemetry.ramTotalMb.toFloat()).coerceIn(0f, 1f)
    } else 0.4f

    val storageRatio = if (specs.storageTotalGb > 0) {
        ((specs.storageTotalGb - specs.storageFreeGb).toFloat() / specs.storageTotalGb.toFloat()).coerceIn(0f, 1f)
    } else 0.5f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Obsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Otimização", color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(
                "Diagnóstico real de hardware e ajustes para máximo FPS no celular",
                color = NovaColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        // Boost Hero Card
        item {
            NovaCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(specs.deviceTier.uppercase(), NovaColors.Emerald)
                                StatusBadge(telemetry.thermalStatus, if (telemetry.batteryTempC >= 40f) NovaColors.Amber else NovaColors.Cyan)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${specs.manufacturer} ${specs.model}",
                                color = NovaColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(specs.socName, color = NovaColors.TextSecondary, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(NovaColors.Cyan.copy(alpha = 0.14f))
                                .border(1.dp, NovaColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = NovaColors.Cyan, modifier = Modifier.size(30.dp))
                        }
                    }

                    UsageMeter(
                        label = "Memória RAM em uso",
                        detail = "${telemetry.ramUsedMb / 1024.0}".take(4) + " / ${telemetry.ramTotalMb / 1024.0}".take(7) + " GB",
                        progress = ramRatio,
                        color = NovaColors.Cyan
                    )
                    UsageMeter(
                        label = "Armazenamento interno",
                        detail = "${specs.storageFreeGb} GB livres de ${specs.storageTotalGb} GB",
                        progress = storageRatio,
                        color = NovaColors.Violet
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricPill("Bateria", "${telemetry.batteryPercent}%", NovaColors.Emerald, Icons.Default.BatteryChargingFull, Modifier.weight(1f))
                        MetricPill("Temp.", "${"%.1f".format(telemetry.batteryTempC)}°C", if (telemetry.batteryTempC >= 40f) NovaColors.Amber else NovaColors.Cyan, Icons.Default.Thermostat, Modifier.weight(1f))
                        MetricPill("CPU", "${telemetry.cpuLoadPercent}%", NovaColors.Violet, Icons.Default.Speed, Modifier.weight(1f))
                    }

                    if (!boostMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(NovaColors.Emerald.copy(alpha = 0.12f))
                                .border(1.dp, NovaColors.Emerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NovaColors.Emerald, modifier = Modifier.size(16.dp))
                            Text(boostMessage, color = NovaColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    PrimaryGradientButton(
                        text = if (isBoosting) "OTIMIZANDO MEMÓRIA..." else "OTIMIZAR RAM & CACHE AGORA",
                        icon = Icons.Default.RocketLaunch,
                        enabled = !isBoosting,
                        onClick = onRunBoost,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Apply Global Profile to All Games
        item {
            SectionHeader(
                title = "Perfil Global de Desempenho",
                subtitle = "Aplica automaticamente para todos os jogos da biblioteca"
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlobalPresetRow(
                    title = "Máximo FPS (Competitivo)",
                    desc = "720p/540p + FSR + Dynarec Agressivo + DXVK Async",
                    accent = NovaColors.Amber,
                    selected = selectedGlobal == OptimizationProfile.ULTRA_FPS,
                    onClick = {
                        selectedGlobal = OptimizationProfile.ULTRA_FPS
                        onApplyGlobalProfile(OptimizationProfile.ULTRA_FPS)
                    }
                )
                GlobalPresetRow(
                    title = "Equilibrado (Recomendado)",
                    desc = "720p • 60 FPS • Melhor relação visual e temperatura",
                    accent = NovaColors.Cyan,
                    selected = selectedGlobal == OptimizationProfile.BALANCED,
                    onClick = {
                        selectedGlobal = OptimizationProfile.BALANCED
                        onApplyGlobalProfile(OptimizationProfile.BALANCED)
                    }
                )
                GlobalPresetRow(
                    title = "Alta Qualidade Visual",
                    desc = "1080p/900p • Ideal para chips Snapdragon 8 Gen 2/3/Elite",
                    accent = NovaColors.Violet,
                    selected = selectedGlobal == OptimizationProfile.QUALITY,
                    onClick = {
                        selectedGlobal = OptimizationProfile.QUALITY
                        onApplyGlobalProfile(OptimizationProfile.QUALITY)
                    }
                )
                GlobalPresetRow(
                    title = "Modo Frio / Economia",
                    desc = "540p • 30 FPS • Reduz aquecimento e consumo de bateria",
                    accent = NovaColors.Emerald,
                    selected = selectedGlobal == OptimizationProfile.BATTERY,
                    onClick = {
                        selectedGlobal = OptimizationProfile.BATTERY
                        onApplyGlobalProfile(OptimizationProfile.BATTERY)
                    }
                )
            }
        }

        // Detected Hardware Details
        item {
            NovaCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Especificações Detectadas", color = NovaColors.Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    SpecLine("Android", "${specs.androidVersion} (API ${specs.sdkInt})")
                    SpecLine("Arquitetura ABI", specs.cpuAbis)
                    SpecLine("Núcleos / Clock máx.", "${specs.cpuCores} cores • ${specs.maxCpuMhz} MHz")
                    SpecLine("GPU / Hint", specs.gpuVendorHint)
                    SpecLine("Suporte Vulkan", if (specs.hasVulkan) "Sim (nível ${specs.vulkanLevel})" else "Não detectado")
                    SpecLine("Driver recomendado", specs.recommendedDriver.label)
                    SpecLine("Tradutor recomendado", specs.recommendedTranslator.label)
                }
            }
        }
    }
}

@Composable
private fun UsageMeter(label: String, detail: String, progress: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = NovaColors.TextSecondary, fontSize = 12.sp)
            Text(detail, color = NovaColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = NovaColors.SurfaceHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun GlobalPresetRow(
    title: String,
    desc: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else NovaColors.Surface)
            .border(1.dp, if (selected) accent else NovaColors.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = NovaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(desc, color = NovaColors.TextSecondary, fontSize = 11.sp)
        }
        Icon(
            if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) accent else NovaColors.TextMuted
        )
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = NovaColors.TextMuted, fontSize = 12.sp)
        Text(value, color = NovaColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
