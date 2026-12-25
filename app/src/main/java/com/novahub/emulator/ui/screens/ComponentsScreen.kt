package com.novahub.emulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.model.*
import com.novahub.emulator.core.DeviceRuntimeProbe
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors

@Composable
fun ComponentsScreen(
    components: List<RuntimeComponent>,
    containers: List<ContainerInfo>,
    deviceReport: DeviceRuntimeProbe.Report,
    onRefreshDeviceReport: () -> Unit,
    engineReady: Boolean,
    statusMessage: String?,
    onImportPackage: (RuntimeComponent) -> Unit,
    onDownloadPackage: (RuntimeComponent) -> Unit,
    onActivatePackage: (RuntimeComponent) -> Unit,
    onRemovePackage: (RuntimeComponent) -> Unit,
    onCreateContainer: (String, WineRuntime) -> Unit,
    onDeleteContainer: (ContainerInfo) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Obsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Engine & Containers", color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(
                "Wine/Proton, Box64/FEX, DXVK, VKD3D e Turnip",
                color = NovaColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        item {
            NovaCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Diagnóstico do aparelho", color = NovaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Dados lidos diretamente do Android", color = NovaColors.TextSecondary, fontSize = 11.sp)
                        }
                        IconButton(onClick = onRefreshDeviceReport) {
                            Icon(Icons.Default.Refresh, contentDescription = "Atualizar diagnóstico", tint = NovaColors.Cyan)
                        }
                    }
                    Text(deviceReport.summary, color = NovaColors.TextSecondary, fontSize = 11.sp, lineHeight = 17.sp)
                    val arm64Status = if (deviceReport.hasArm64 && deviceReport.is64BitProcess) "ARM64 disponível" else "ARM64 não confirmado"
                    Text(
                        arm64Status,
                        color = if (deviceReport.hasArm64 && deviceReport.is64BitProcess) NovaColors.Emerald else NovaColors.Amber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Este diagnóstico não confirma compatibilidade com Wine, Box64 ou jogos Windows.",
                        color = NovaColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Readiness Banner
        item {
            val accent = if (engineReady) NovaColors.Emerald else NovaColors.Amber
            NovaCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        if (engineReady) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (engineReady) "Runtime pronto para execução nativa" else "Importe os pacotes de runtime para rodar .EXE",
                            color = NovaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (engineReady) "Wine/Proton e tradutor x86 instalados no armazenamento interno."
                            else "O app já cria containers Wine reais. Importe arquivos .wcp, .tar.gz ou .zip de Proton/Box64/FEX/Turnip para ativar execução direta.",
                            color = NovaColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaColors.Cyan.copy(alpha = 0.12f))
                        .border(1.dp, NovaColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(statusMessage, color = NovaColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Containers Section
        item {
            SectionHeader(
                title = "Containers Windows",
                subtitle = "${containers.size} prefixos drive_c ativos",
                actionText = "+ Novo",
                onAction = { showCreateDialog = true }
            )
        }

        items(containers, key = { it.id }) { c ->
            NovaCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(NovaColors.Violet.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = NovaColors.Violet, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(c.name, color = NovaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${c.wineRuntime.label} • ${c.architecture} • ${c.windowsVersion.uppercase()}",
                                color = NovaColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (!c.id.startsWith("default-")) {
                        IconButton(onClick = { onDeleteContainer(c) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir", tint = NovaColors.Coral)
                        }
                    } else {
                        StatusBadge("PADRÃO", NovaColors.Emerald)
                    }
                }
            }
        }

        // Modular Runtime Components
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(
                title = "Componentes Modulares",
                subtitle = "Suporta importação de .wcp, .tar.gz e .zip"
            )
        }

        items(components, key = { it.id }) { comp ->
            ComponentCard(
                comp = comp,
                onImport = { onImportPackage(comp) },
                onDownload = { onDownloadPackage(comp) },
                onActivate = { onActivatePackage(comp) },
                onRemove = { onRemovePackage(comp) }
            )
        }
    }

    if (showCreateDialog) {
        CreateContainerDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, runtime ->
                showCreateDialog = false
                onCreateContainer(name, runtime)
            }
        )
    }
}

@Composable
private fun ComponentCard(
    comp: RuntimeComponent,
    onImport: () -> Unit,
    onDownload: () -> Unit,
    onActivate: () -> Unit,
    onRemove: () -> Unit
) {
    val categoryColor = when (comp.category) {
        ComponentCategory.WINE -> NovaColors.Violet
        ComponentCategory.TRANSLATOR -> NovaColors.Cyan
        ComponentCategory.DX_WRAPPER -> NovaColors.Amber
        ComponentCategory.GPU_DRIVER -> NovaColors.Emerald
        ComponentCategory.ROOTFS -> Color(0xFFFF4081)
    }

    NovaCard(contentPadding = PaddingValues(13.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(comp.category.label, categoryColor)
                        if (comp.isActive) StatusBadge("ATIVO", NovaColors.Emerald)
                        else if (comp.isInstalled) StatusBadge("INSTALADO", NovaColors.Cyan)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("${comp.name} ${comp.version}", color = NovaColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(comp.description, color = NovaColors.TextSecondary, fontSize = 11.sp)
                }
                Text("~${comp.sizeMb} MB", color = NovaColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (comp.isInstalled) {
                    if (!comp.isActive) {
                        MiniBtn("Ativar", Icons.Default.Check, NovaColors.Emerald, onActivate)
                    }
                    MiniBtn("Atualizar", Icons.Default.UploadFile, NovaColors.Cyan, onImport)
                    MiniBtn("Remover", Icons.Default.DeleteOutline, NovaColors.Coral, onRemove)
                } else {
                    MiniBtn("Importar Pacote", Icons.Default.UploadFile, NovaColors.Cyan, onImport)
                    MiniBtn("Releases", Icons.Default.CloudDownload, NovaColors.Violet, onDownload)
                }
            }
        }
    }
}

@Composable
private fun MiniBtn(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CreateContainerDialog(
    onDismiss: () -> Unit,
    onCreate: (String, WineRuntime) -> Unit
) {
    var name by remember { mutableStateOf("Novo Container PC") }
    var runtime by remember { mutableStateOf(WineRuntime.PROTON_ARM64EC) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NovaColors.Surface,
        title = { Text("Criar Container Windows", color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do container") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NovaColors.Cyan,
                        unfocusedBorderColor = NovaColors.Border,
                        focusedTextColor = NovaColors.TextPrimary,
                        unfocusedTextColor = NovaColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Runtime base:", color = NovaColors.TextSecondary, fontSize = 12.sp)
                WineRuntime.entries.forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (runtime == r) NovaColors.Cyan.copy(alpha = 0.16f) else NovaColors.SurfaceHigh)
                            .clickable { runtime = r }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(r.label, color = NovaColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        if (runtime == r) Icon(Icons.Default.Check, contentDescription = null, tint = NovaColors.Cyan, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, runtime) }) {
                Text("Criar", color = NovaColors.Cyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = NovaColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun PairSwitchRow(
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
            Text(title, color = NovaColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NovaColors.TextMuted, fontSize = 10.5.sp)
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

