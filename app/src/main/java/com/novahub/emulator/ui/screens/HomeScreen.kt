package com.novahub.emulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.core.TermuxX11Bridge
import com.novahub.emulator.model.*
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors

@Composable
fun HomeScreen(
    games: List<GameEntry>,
    specs: DeviceSpecs,
    telemetry: LiveTelemetry,
    engineReady: Boolean,
    installedComponentsCount: Int,
    termuxStatus: TermuxX11Bridge.PairingStatus,
    onSelectGame: (GameEntry) -> Unit,
    onPlayGame: (GameEntry) -> Unit,
    onImportExe: () -> Unit,
    onScanFolders: () -> Unit,
    onGoOptimize: () -> Unit,
    onGoComponents: () -> Unit,
    onGoLibrary: () -> Unit
) {
    val featured = games.firstOrNull { it.lastPlayedEpochMs > 0L } ?: games.firstOrNull()
    val pcGames = games.filter { it.platform == GamePlatform.PC_EXE || it.platform == GamePlatform.STEAM }
    val retroGames = games.filter { it.platform != GamePlatform.PC_EXE && it.platform != GamePlatform.STEAM }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Obsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "NOVA",
                            color = NovaColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "HUB",
                            color = NovaColors.Cyan,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        StatusBadge(
                            text = specs.deviceTier.uppercase(),
                            color = NovaColors.Violet
                        )
                    }
                    Text(
                        text = "${specs.model} • ${specs.cpuCores} núcleos • ${specs.totalRamMb / 1024} GB RAM",
                        color = NovaColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(NovaColors.Surface)
                        .border(1.dp, NovaColors.Border, RoundedCornerShape(999.dp))
                        .clickable(onClick = onGoComponents)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val x11Ok = termuxStatus.alwaysPairEnabled && termuxStatus.termuxX11Installed
                    GlowingDot(if (x11Ok) NovaColors.Emerald else if (termuxStatus.alwaysPairEnabled) NovaColors.Cyan else NovaColors.Amber, sizeDp = 6)
                    Text(
                        text = if (x11Ok) "X11 Pareado" else if (engineReady) "Engine Pronto" else "X11 ${termuxStatus.display}",
                        color = NovaColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Featured Hero Banner
        if (featured != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(22.dp))
                        .clickable { onSelectGame(featured) }
                ) {
                    GameArtwork(
                        game = featured,
                        modifier = Modifier.fillMaxSize(),
                        showInitials = false
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0f to Color(0xE6090C11),
                                        0.62f to Color(0x88090C11),
                                        1f to Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusBadge(
                                text = if (featured.isDemoEntry) "DEMO • ${featured.platform.label}" else featured.platform.label,
                                color = NovaColors.Cyan
                            )
                            StatusBadge(
                                text = "${featured.compatibility.label} ${featured.compatibilityScore}%",
                                color = compatibilityColor(featured.compatibility)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = featured.title,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${featured.config.translator.label} • ${featured.config.resolution} • ${featured.config.fpsLimit} FPS",
                                color = NovaColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryGradientButton(
                                    text = "JOGAR",
                                    icon = Icons.Default.PlayArrow,
                                    onClick = { onPlayGame(featured) },
                                    modifier = Modifier.height(42.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NovaColors.SurfaceGlass)
                                        .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(14.dp))
                                        .clickable { onSelectGame(featured) }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Configurar",
                                        color = NovaColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricPill(
                    label = "RAM Livre",
                    value = "${(specs.availableRamMb / 1024f).let { "%.1f".format(it) }} GB",
                    accent = NovaColors.Cyan,
                    icon = Icons.Default.Memory,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Temp.",
                    value = "${"%.1f".format(telemetry.batteryTempC)}°C",
                    accent = if (telemetry.batteryTempC >= 40f) NovaColors.Amber else NovaColors.Emerald,
                    icon = Icons.Default.Thermostat,
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "CPU",
                    value = "${telemetry.cpuLoadPercent}%",
                    accent = NovaColors.Violet,
                    icon = Icons.Default.Speed,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "Importar & Jogar",
                    subtitle = ".EXE direto no X11",
                    icon = Icons.Default.AddCircleOutline,
                    accent = NovaColors.Cyan,
                    onClick = onImportExe
                )
                QuickActionTile(
                    title = "Escanear Pastas",
                    subtitle = "PC, Steam e ROMs",
                    icon = Icons.Default.FolderOpen,
                    accent = NovaColors.Emerald,
                    onClick = onScanFolders
                )
                QuickActionTile(
                    title = "Otimizar Celular",
                    subtitle = "Boost RAM + GPU",
                    icon = Icons.Default.Bolt,
                    accent = NovaColors.Amber,
                    onClick = onGoOptimize
                )
                QuickActionTile(
                    title = "Containers",
                    subtitle = "Wine / FEX / Turnip",
                    icon = Icons.Default.Layers,
                    accent = NovaColors.Violet,
                    onClick = onGoComponents
                )
            }
        }

        // PC & Steam Carousel
        item {
            SectionHeader(
                title = "Jogos Windows & Steam",
                subtitle = "Compatibilidade verificada e perfis otimizados",
                actionText = "Ver todos",
                onAction = onGoLibrary
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(pcGames, key = { it.id }) { game ->
                    PosterCard(
                        game = game,
                        onClick = { onSelectGame(game) }
                    )
                }
            }
        }

        // Retro Hub Section
        if (retroGames.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Retro Game Hub",
                    subtitle = "PSP, PS2, GBA, SNES, N64 e GameCube",
                    actionText = "Abrir biblioteca",
                    onAction = onGoLibrary
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(retroGames, key = { it.id }) { game ->
                        PosterCard(
                            game = game,
                            onClick = { onSelectGame(game) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NovaColors.Surface)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Text(
            text = title,
            color = NovaColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = NovaColors.TextSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PosterCard(
    game: GameEntry,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(138.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NovaColors.Surface)
            .border(1.dp, NovaColors.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            GameArtwork(game = game, modifier = Modifier.fillMaxSize())
            StatusBadge(
                text = "${game.compatibilityScore}%",
                color = compatibilityColor(game.compatibility),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            )
            if (game.isFavorite) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = NovaColors.Amber,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(16.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = game.title,
                color = NovaColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = game.platform.label,
                color = NovaColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
