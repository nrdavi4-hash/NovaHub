package com.novahub.emulator.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.core.DeviceOptimizer
import com.novahub.emulator.core.LaunchCommandBuilder
import com.novahub.emulator.model.*
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailSheet(
    game: GameEntry,
    specs: DeviceSpecs,
    containers: List<ContainerInfo>,
    onUpdateGame: (GameEntry) -> Unit,
    onDeleteGame: (GameEntry) -> Unit,
    onPlayGame: (GameEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var draft by remember(game.id) { mutableStateOf(game) }
    var showScript by remember { mutableStateOf(false) }

    val activeContainer = containers.firstOrNull { it.id == draft.config.containerId } ?: containers.firstOrNull()
    val launchSpec = remember(draft, activeContainer) {
        LaunchCommandBuilder.build(
            game = draft,
            prefixPath = activeContainer?.prefixPath ?: File(context.filesDir, "containers/default").absolutePath,
            runtimeRoot = File(context.filesDir, "runtime")
        )
    }

    ModalBottomSheet(
        onDismissRequest = {
            onUpdateGame(draft)
            onDismiss()
        },
        containerColor = NovaColors.Obsidian,
        dragHandle = { BottomSheetDefaults.DragHandle(color = NovaColors.BorderStrong) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(18.dp))
            ) {
                GameArtwork(game = draft, modifier = Modifier.fillMaxSize(), showInitials = false)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            draft = draft.copy(isFavorite = !draft.isFavorite)
                            onUpdateGame(draft)
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xB3090C11))
                    ) {
                        Icon(
                            if (draft.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favoritar",
                            tint = if (draft.isFavorite) NovaColors.Amber else Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            onDeleteGame(draft)
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xB3090C11))
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remover", tint = NovaColors.Coral)
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(draft.platform.label, NovaColors.Cyan)
                        StatusBadge("${draft.compatibility.label} ${draft.compatibilityScore}%", compatibilityColor(draft.compatibility))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(draft.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = draft.executablePath,
                        color = NovaColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // PE Analysis Card
            if (draft.peSummary.isNotBlank()) {
                NovaCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = NovaColors.Emerald, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Análise do Executável / Origem", color = NovaColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(draft.peSummary, color = NovaColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Quick Optimization Profile Selector
            Text("Perfil Rápido de Otimização", color = NovaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    OptimizationProfile.ULTRA_FPS,
                    OptimizationProfile.BALANCED,
                    OptimizationProfile.QUALITY,
                    OptimizationProfile.BATTERY
                ).forEach { mode ->
                    val selected = draft.config.profileMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) NovaColors.Cyan else NovaColors.Surface)
                            .border(1.dp, if (selected) NovaColors.Cyan else NovaColors.Border, RoundedCornerShape(12.dp))
                            .clickable {
                                val updated = draft.copy(config = DeviceOptimizer.applyProfile(draft.config, mode, specs))
                                draft = updated
                                onUpdateGame(updated)
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = mode.shortLabel,
                            color = if (selected) Color(0xFF04141A) else NovaColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Core Runtime Selectors
            NovaCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Engine de Tradução Windows (.EXE)", color = NovaColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    SelectorRow(
                        label = "Tradutor CPU",
                        options = CpuTranslator.entries.map { it.label },
                        selectedIndex = CpuTranslator.entries.indexOf(draft.config.translator),
                        onSelect = { draft = draft.copy(config = draft.config.copy(translator = CpuTranslator.entries[it], profileMode = OptimizationProfile.CUSTOM)) }
                    )
                    SelectorRow(
                        label = "Wine / Proton",
                        options = WineRuntime.entries.map { it.label },
                        selectedIndex = WineRuntime.entries.indexOf(draft.config.wineRuntime),
                        onSelect = { draft = draft.copy(config = draft.config.copy(wineRuntime = WineRuntime.entries[it])) }
                    )
                    SelectorRow(
                        label = "DirectX Wrapper",
                        options = GraphicsWrapper.entries.map { it.label },
                        selectedIndex = GraphicsWrapper.entries.indexOf(draft.config.graphicsWrapper),
                        onSelect = { draft = draft.copy(config = draft.config.copy(graphicsWrapper = GraphicsWrapper.entries[it])) }
                    )
                    SelectorRow(
                        label = "Driver Vulkan",
                        options = GpuDriver.entries.map { it.label },
                        selectedIndex = GpuDriver.entries.indexOf(draft.config.gpuDriver),
                        onSelect = { draft = draft.copy(config = draft.config.copy(gpuDriver = GpuDriver.entries[it])) }
                    )
                    SelectorRow(
                        label = "Dynarec Preset",
                        options = DynarecPreset.entries.map { it.label },
                        selectedIndex = DynarecPreset.entries.indexOf(draft.config.dynarecPreset),
                        onSelect = { draft = draft.copy(config = draft.config.copy(dynarecPreset = DynarecPreset.entries[it])) }
                    )
                }
            }

            // Video & Performance Toggles
            NovaCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Vídeo, Upscaling & HUD", color = NovaColors.Violet, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    val resolutions = listOf("960x544", "1280x720", "1600x900", "1920x1080")
                    SelectorRow(
                        label = "Resolução",
                        options = resolutions,
                        selectedIndex = resolutions.indexOf(draft.config.resolution).coerceAtLeast(1),
                        onSelect = { draft = draft.copy(config = draft.config.copy(resolution = resolutions[it])) }
                    )
                    val fpsOpts = listOf(30, 45, 60, 90, 120)
                    SelectorRow(
                        label = "Limite FPS",
                        options = fpsOpts.map { "$it FPS" },
                        selectedIndex = fpsOpts.indexOf(draft.config.fpsLimit).coerceAtLeast(2),
                        onSelect = { draft = draft.copy(config = draft.config.copy(fpsLimit = fpsOpts[it])) }
                    )
                    SettingSwitch("AMD FSR Upscaling", "Melhora nitidez em resoluções menores", draft.config.fsrEnabled) {
                        draft = draft.copy(config = draft.config.copy(fsrEnabled = it))
                    }
                    SettingSwitch("Frame Generation (Beta)", "Recomendado em chips Snapdragon 8 Gen 2+", draft.config.frameGenEnabled) {
                        draft = draft.copy(config = draft.config.copy(frameGenEnabled = it))
                    }
                    SettingSwitch("WINE ESync", "Reduz latência em jogos multi-thread", draft.config.esyncEnabled) {
                        draft = draft.copy(config = draft.config.copy(esyncEnabled = it))
                    }
                    SettingSwitch("DXVK Async Shaders", "Evita travamentos ao compilar shaders", draft.config.dxvkAsync) {
                        draft = draft.copy(config = draft.config.copy(dxvkAsync = it))
                    }
                    SettingSwitch("Controles Virtuais na Tela", "Sobreposição editável para toque", draft.config.virtualControlsEnabled) {
                        draft = draft.copy(config = draft.config.copy(virtualControlsEnabled = it))
                    }
                    SettingSwitch("HUD Flutuante (FPS/Temp)", "Mostra desempenho em tempo real", draft.config.hudEnabled) {
                        draft = draft.copy(config = draft.config.copy(hudEnabled = it))
                    }
                }
            }

            // Expandable generated launch.sh preview
            NovaCard(
                onClick = { showScript = !showScript },
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Terminal, contentDescription = null, tint = NovaColors.Emerald, modifier = Modifier.size(18.dp))
                        Text("Script Wine/Box64 gerado", color = NovaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Icon(
                        if (showScript) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = NovaColors.TextSecondary
                    )
                }
                AnimatedVisibility(visible = showScript) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF06080C))
                            .border(1.dp, NovaColors.Border, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = launchSpec.shellScript,
                            color = NovaColors.Emerald,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // Launch Button
            PrimaryGradientButton(
                text = "INICIAR ${draft.title.uppercase().take(18)}",
                icon = Icons.Default.PlayArrow,
                onClick = {
                    onUpdateGame(draft)
                    onPlayGame(draft)
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SelectorRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = NovaColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) NovaColors.Cyan.copy(alpha = 0.18f) else NovaColors.SurfaceHigh)
                        .border(
                            1.dp,
                            if (selected) NovaColors.Cyan else NovaColors.Border,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = opt,
                        color = if (selected) NovaColors.Cyan else NovaColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = NovaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NovaColors.TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04141A),
                checkedTrackColor = NovaColors.Cyan,
                uncheckedThumbColor = NovaColors.TextSecondary,
                uncheckedTrackColor = NovaColors.SurfaceHigh
            )
        )
    }
}
