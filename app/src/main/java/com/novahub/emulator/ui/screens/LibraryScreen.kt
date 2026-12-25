package com.novahub.emulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.model.GameEntry
import com.novahub.emulator.model.GamePlatform
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors

private enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    PC("PC .EXE"),
    STEAM("Steam"),
    RETRO("Retrô"),
    FAVORITES("Favoritos")
}

@Composable
fun LibraryScreen(
    games: List<GameEntry>,
    isScanning: Boolean,
    onSelectGame: (GameEntry) -> Unit,
    onPlayGame: (GameEntry) -> Unit,
    onImportExe: () -> Unit,
    onScanFolderTree: () -> Unit,
    onAutoScan: () -> Unit,
    onSyncSteamAppId: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var showSteamDialog by remember { mutableStateOf(false) }

    val filtered = remember(games, query, filter) {
        games.filter { g ->
            val matchesQuery = query.isBlank() ||
                g.title.contains(query, ignoreCase = true) ||
                g.genre.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.PC -> g.platform == GamePlatform.PC_EXE
                LibraryFilter.STEAM -> g.platform == GamePlatform.STEAM
                LibraryFilter.RETRO -> g.platform != GamePlatform.PC_EXE && g.platform != GamePlatform.STEAM
                LibraryFilter.FAVORITES -> g.isFavorite
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Obsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Biblioteca",
                        color = NovaColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "${games.size} jogos cadastrados",
                        color = NovaColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = onImportExe,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaColors.Cyan.copy(alpha = 0.14f))
                        .border(1.dp, NovaColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Importar EXE", tint = NovaColors.Cyan)
                }
            }
        }

        // Import & Sync action row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactActionChip("Importar .EXE", Icons.Default.UploadFile, NovaColors.Cyan, onImportExe)
                CompactActionChip("Pasta de Jogos", Icons.Default.FolderOpen, NovaColors.Emerald, onScanFolderTree)
                CompactActionChip(
                    if (isScanning) "Escaneando..." else "Auto-Scan",
                    Icons.Default.Radar,
                    NovaColors.Violet,
                    onAutoScan
                )
                CompactActionChip("Steam AppID", Icons.Default.CloudDownload, NovaColors.Amber) {
                    showSteamDialog = true
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar jogo, gênero ou plataforma...", color = NovaColors.TextMuted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = NovaColors.TextSecondary) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = null, tint = NovaColors.TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = NovaColors.Surface,
                    unfocusedContainerColor = NovaColors.Surface,
                    focusedBorderColor = NovaColors.Cyan,
                    unfocusedBorderColor = NovaColors.Border,
                    focusedTextColor = NovaColors.TextPrimary,
                    unfocusedTextColor = NovaColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { item ->
                    val selected = filter == item
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) NovaColors.Cyan else NovaColors.Surface)
                            .border(
                                1.dp,
                                if (selected) NovaColors.Cyan else NovaColors.Border,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { filter = item }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = item.label,
                            color = if (selected) Color(0xFF04141A) else NovaColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                NovaCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null, tint = NovaColors.TextMuted, modifier = Modifier.size(38.dp))
                        Text("Nenhum jogo encontrado", color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "Importe um arquivo .exe local, escaneie suas pastas ou busque metadados Steam por AppID.",
                            color = NovaColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { game ->
                LibraryGameRow(
                    game = game,
                    onClick = { onSelectGame(game) },
                    onPlay = { onPlayGame(game) }
                )
            }
        }
    }

    if (showSteamDialog) {
        SteamAppIdDialog(
            onDismiss = { showSteamDialog = false },
            onConfirm = { appId ->
                showSteamDialog = false
                onSyncSteamAppId(appId)
            }
        )
    }
}

@Composable
private fun CompactActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(label, color = NovaColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun LibraryGameRow(
    game: GameEntry,
    onClick: () -> Unit,
    onPlay: () -> Unit
) {
    NovaCard(onClick = onClick, contentPadding = PaddingValues(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 66.dp, height = 84.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                GameArtwork(game = game, modifier = Modifier.fillMaxSize())
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = game.title,
                        color = NovaColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (game.isFavorite) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = NovaColors.Amber, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = "${game.genre} • ${if (game.sizeMb >= 1024) "${"%.1f".format(game.sizeMb / 1024f)} GB" else "${game.sizeMb} MB"}",
                    color = NovaColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(text = game.platform.label, color = NovaColors.Cyan)
                    StatusBadge(
                        text = "${game.compatibility.label} ${game.compatibilityScore}%",
                        color = compatibilityColor(game.compatibility)
                    )
                }
                if (game.peSummary.isNotBlank()) {
                    Text(
                        text = game.peSummary,
                        color = NovaColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NovaColors.Cyan)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Jogar", tint = Color(0xFF04141A))
            }
        }
    }
}

@Composable
private fun SteamAppIdDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var appId by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaColors.Surface,
        title = { Text("Sincronizar jogo Steam", color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Digite o AppID público da Steam para baixar nome, gênero e capa automaticamente (ex.: 1145350 para Hades II, 504230 para Celeste, 1057090 para Ori).",
                    color = NovaColors.TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = appId,
                    onValueChange = { appId = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Steam AppID") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NovaColors.Cyan,
                        unfocusedBorderColor = NovaColors.Border,
                        focusedTextColor = NovaColors.TextPrimary,
                        unfocusedTextColor = NovaColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (appId.isNotBlank()) onConfirm(appId) }) {
                Text("Buscar", color = NovaColors.Cyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = NovaColors.TextSecondary)
            }
        }
    )
}
