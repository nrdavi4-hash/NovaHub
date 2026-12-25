package com.novahub.emulator

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.novahub.emulator.core.*
import com.novahub.emulator.model.*
import com.novahub.emulator.ui.screens.*
import com.novahub.emulator.ui.theme.NovaColors
import com.novahub.emulator.ui.theme.NovaHubTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

private enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Início", Icons.Default.Home),
    LIBRARY("Jogos", Icons.Default.SportsEsports),
    OPTIMIZE("Otimizar", Icons.Default.Bolt),
    COMPONENTS("Engine", Icons.Default.Layers),
    CONTROLS("Controles", Icons.Default.Gamepad)
}

class MainActivity : ComponentActivity() {

    private val incomingExeUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingExeUri.value = extractIncomingExeUri(intent)
        val app = application as NovaHubApp

        setContent {
            NovaHubTheme {
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current
                var currentTab by remember { mutableStateOf(NavTab.HOME) }
                var games by remember { mutableStateOf(app.libraryRepository.loadGames()) }
                var selectedGame by remember { mutableStateOf<GameEntry?>(null) }
                var containers by remember { mutableStateOf(app.containerManager.listContainers()) }
                var components by remember { mutableStateOf(app.componentManager.getCatalogWithState()) }
                var specs by remember { mutableStateOf(DeviceOptimizer.inspectDevice(this)) }
                var telemetry by remember { mutableStateOf(app.performanceMonitor.sampleSystemNow()) }
                var termuxStatus by remember { mutableStateOf(TermuxX11Bridge.getStatus(this)) }

                var isScanning by remember { mutableStateOf(false) }
                var isImportingExe by remember { mutableStateOf(false) }
                var isBoosting by remember { mutableStateOf(false) }
                var boostMessage by remember { mutableStateOf<String?>(null) }
                var componentStatus by remember { mutableStateOf<String?>(null) }
                var pendingImportComponent by remember { mutableStateOf<RuntimeComponent?>(null) }
                var analyzedPeDialog by remember { mutableStateOf<Pair<PeAnalysisResult, String>?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }

                fun notify(msg: String) {
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }

                fun saveGames(updated: List<GameEntry>) {
                    games = updated
                    app.libraryRepository.saveGames(updated)
                }

                fun launchGame(game: GameEntry, forcePairNow: Boolean = false) {
                    val now = System.currentTimeMillis()
                    saveGames(games.map { if (it.id == game.id) it.copy(lastPlayedEpochMs = now) else it })
                    val intent = Intent(this@MainActivity, GameSessionActivity::class.java).apply {
                        putExtra(GameSessionActivity.EXTRA_GAME_ID, game.id)
                        putExtra(GameSessionActivity.EXTRA_TITLE, game.title)
                        putExtra(GameSessionActivity.EXTRA_EXE_PATH, game.executablePath)
                        putExtra(GameSessionActivity.EXTRA_CONTAINER_ID, game.config.containerId)
                        putExtra(GameSessionActivity.EXTRA_FPS_LIMIT, game.config.fpsLimit)
                        putExtra(GameSessionActivity.EXTRA_RESOLUTION, game.config.resolution)
                        putExtra(GameSessionActivity.EXTRA_TRANSLATOR, game.config.translator.label)
                        putExtra(GameSessionActivity.EXTRA_WRAPPER, game.config.graphicsWrapper.label)
                        putExtra(GameSessionActivity.EXTRA_CONTROLS, game.config.virtualControlsEnabled)
                        putExtra(GameSessionActivity.EXTRA_HUD, game.config.hudEnabled)
                        putExtra(GameSessionActivity.EXTRA_AUTO_PAIR_NOW, forcePairNow || termuxStatus.alwaysPairEnabled)
                    }
                    startActivity(intent)
                }

                fun handleExeImport(uri: Uri) {
                    scope.launch {
                        isImportingExe = true
                        val (name, size) = queryDisplayNameAndSize(uri)
                        val pe = runCatching {
                            contentResolver.openInputStream(uri)?.use { stream ->
                                PeExecutableAnalyzer.analyzeStream(name, size, stream)
                            }
                        }.getOrNull()

                        if (pe == null) {
                            isImportingExe = false
                            notify("Não foi possível ler o arquivo selecionado.")
                            return@launch
                        }

                        // Copy content:// .exe to a real local path so Wine/Termux/Box64 can execute it
                        val localFile = TermuxX11Bridge.copyExeToLocalStorage(this@MainActivity, uri, name)
                        val resolvedPath = localFile?.absolutePath ?: uri.toString()
                        isImportingExe = false

                        val latestPair = TermuxX11Bridge.getStatus(this@MainActivity)
                        termuxStatus = latestPair

                        val detectedTitle = GameScanner.prettifyTitle(pe.fileName.substringBeforeLast('.'))
                        // Automatic public Steam metadata lookup: title, AppID and cover art.
                        // Import remains available when Steam has no matching result or the network is offline.
                        val steamMeta = SteamSyncHelper.findPublicAppMetadataByName(detectedTitle)
                        val title = steamMeta?.title ?: detectedTitle
                        val entry = GameEntry(
                            id = "exe-${UUID.randomUUID().toString().take(8)}",
                            title = title,
                            executablePath = resolvedPath,
                            platform = GamePlatform.PC_EXE,
                            genre = steamMeta?.genre ?: pe.detectedEngines.firstOrNull() ?: "Windows .EXE",
                            sizeMb = maxOf(1, (pe.fileSizeBytes / (1024L * 1024L)).toInt()),
                            steamAppId = steamMeta?.appId,
                            coverUrl = steamMeta?.coverUrl,
                            accentHex = 0xFF00E5FF,
                            secondaryHex = 0xFF7C4DFF,
                            compatibility = if (pe.isValidPe) CompatibilityTier.PLAYABLE else CompatibilityTier.EXPERIMENTAL,
                            compatibilityScore = if (pe.isValidPe) 88 else 68,
                            peSummary = pe.summary,
                            config = GameProfileConfig(
                                translator = pe.recommendedTranslator,
                                wineRuntime = pe.recommendedRuntime,
                                graphicsWrapper = pe.recommendedWrapper,
                                dynarecPreset = pe.recommendedPreset
                            )
                        )

                        if (latestPair.autoLaunchOnImport) {
                            saveGames(listOf(entry) + games)
                            notify("Importado ${entry.title} — abrindo com Termux:X11 (${latestPair.display})!")
                            launchGame(entry, forcePairNow = latestPair.alwaysPairEnabled)
                        } else {
                            analyzedPeDialog = pe to resolvedPath
                        }
                    }
                }

                // Refresh Termux:X11 status whenever the app resumes
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            termuxStatus = TermuxX11Bridge.getStatus(this@MainActivity)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Handle .exe opened directly from Android file manager ("Abrir com NovaHub")
                val pendingUri = incomingExeUri.value
                LaunchedEffect(pendingUri) {
                    if (pendingUri != null) {
                        incomingExeUri.value = null
                        handleExeImport(pendingUri)
                    }
                }

                // Live telemetry sampling every 2s
                LaunchedEffect(Unit) {
                    while (true) {
                        telemetry = app.performanceMonitor.sampleSystemNow()
                        delay(2000L)
                    }
                }

                // Single .EXE file picker (auto-analyzes, copies locally, adds and launches with Termux:X11)
                val exePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                    if (uri != null) {
                        handleExeImport(uri)
                    }
                }

                // Folder tree scanner
                val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri: Uri? ->
                    if (treeUri != null) {
                        scope.launch {
                            isScanning = true
                            val found = GameScanner.scanSafTree(this@MainActivity, treeUri)
                            isScanning = false
                            if (found.isEmpty()) {
                                notify("Nenhum .exe ou ROM compatível encontrado nesta pasta.")
                            } else {
                                val existingPaths = games.map { it.executablePath }.toSet()
                                val newOnes = found.filterNot { it.executablePath in existingPaths }
                                saveGames(newOnes + games)
                                notify("${newOnes.size} novos jogos importados da pasta!")
                            }
                        }
                    }
                }

                // Component package (.wcp, .tar.gz, .zip) importer
                val packagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                    val target = pendingImportComponent
                    if (uri != null && target != null) {
                        val (name, _) = queryDisplayNameAndSize(uri)
                        scope.launch {
                            componentStatus = "Extraindo $name para ${target.name}..."
                            val res = app.componentManager.importLocalArchive(target.id, name, uri)
                            components = app.componentManager.getCatalogWithState()
                            componentStatus = if (res.success) "✓ ${target.name}: ${res.message}" else "⚠ ${res.message}"
                        }
                    }
                }

                val engineReady = remember(components) { app.componentManager.isEngineReadyForNativeExecution() }
                val installedCount = remember(components) { components.count { it.isInstalled } }

                Scaffold(
                    containerColor = NovaColors.Obsidian,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NovaBottomBar(
                            current = currentTab,
                            onSelect = { currentTab = it }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            NavTab.HOME -> HomeScreen(
                                games = games,
                                specs = specs,
                                telemetry = telemetry,
                                engineReady = engineReady,
                                installedComponentsCount = installedCount,
                                termuxStatus = termuxStatus,
                                onSelectGame = { selectedGame = it },
                                onPlayGame = { launchGame(it) },
                                onImportExe = { exePicker.launch(arrayOf("*/*")) },
                                onScanFolders = { folderPicker.launch(null) },
                                onGoOptimize = { currentTab = NavTab.OPTIMIZE },
                                onGoComponents = { currentTab = NavTab.COMPONENTS },
                                onGoLibrary = { currentTab = NavTab.LIBRARY }
                            )
                            NavTab.LIBRARY -> LibraryScreen(
                                games = games,
                                isScanning = isScanning,
                                onSelectGame = { selectedGame = it },
                                onPlayGame = { launchGame(it) },
                                onImportExe = { exePicker.launch(arrayOf("*/*")) },
                                onScanFolderTree = { folderPicker.launch(null) },
                                onAutoScan = {
                                    scope.launch {
                                        isScanning = true
                                        val found = GameScanner.scanCommonFolders()
                                        isScanning = false
                                        if (found.isEmpty()) {
                                            notify("Nenhum jogo nas pastas padrão. Use 'Pasta de Jogos' para escolher.")
                                        } else {
                                            val existingPaths = games.map { it.executablePath }.toSet()
                                            val added = found.filterNot { it.executablePath in existingPaths }
                                            saveGames(added + games)
                                            notify("Auto-scan: ${added.size} novos jogos adicionados!")
                                        }
                                    }
                                },
                                onSyncSteamAppId = { appId ->
                                    scope.launch {
                                        notify("Buscando AppID $appId na Steam...")
                                        val meta = SteamSyncHelper.fetchPublicAppMetadata(appId)
                                        if (meta == null) {
                                            notify("Não foi possível consultar AppID $appId (verifique conexão).")
                                        } else {
                                            val entry = GameEntry(
                                                id = "steam-${meta.appId}-${UUID.randomUUID().toString().take(4)}",
                                                title = meta.title,
                                                executablePath = "/storage/emulated/0/Games/${meta.title.replace(" ", "")}/game.exe",
                                                platform = GamePlatform.STEAM,
                                                genre = meta.genre,
                                                steamAppId = meta.appId,
                                                coverUrl = meta.coverUrl,
                                                accentHex = 0xFF00E5FF,
                                                secondaryHex = 0xFF7C4DFF,
                                                compatibility = CompatibilityTier.UNVERIFIED,
                                                compatibilityScore = 84,
                                                peSummary = "Sincronizado via Steam Store API (AppID ${meta.appId})"
                                            )
                                            saveGames(listOf(entry) + games)
                                            notify("${meta.title} adicionado à biblioteca!")
                                        }
                                    }
                                }
                            )
                            NavTab.OPTIMIZE -> OptimizerScreen(
                                specs = specs,
                                telemetry = telemetry,
                                boostMessage = boostMessage,
                                isBoosting = isBoosting,
                                onRunBoost = {
                                    scope.launch {
                                        isBoosting = true
                                        val (cacheMb, ramMb) = DeviceOptimizer.performMemoryAndCacheBoost(this@MainActivity)
                                        specs = DeviceOptimizer.inspectDevice(this@MainActivity)
                                        telemetry = app.performanceMonitor.sampleSystemNow()
                                        isBoosting = false
                                        boostMessage = "Cache limpo (${cacheMb} MB) • +${ramMb} MB RAM liberados agora!"
                                    }
                                },
                                onApplyGlobalProfile = { mode ->
                                    val updated = games.map { g ->
                                        g.copy(config = DeviceOptimizer.applyProfile(g.config, mode, specs))
                                    }
                                    saveGames(updated)
                                    boostMessage = "Perfil '${mode.label}' aplicado em ${updated.size} jogos."
                                }
                            )
                            NavTab.COMPONENTS -> ComponentsScreen(
                                components = components,
                                containers = containers,
                                engineReady = engineReady,
                                statusMessage = componentStatus,
                                termuxStatus = termuxStatus,
                                onToggleAlwaysPairX11 = { enabled ->
                                    TermuxX11Bridge.setAlwaysPair(this@MainActivity, enabled)
                                    termuxStatus = TermuxX11Bridge.getStatus(this@MainActivity)
                                    componentStatus = if (enabled) "Pareamento automático com Termux:X11 ATIVADO." else "Pareamento automático com Termux:X11 desativado."
                                },
                                onToggleAutoLaunchImport = { enabled ->
                                    TermuxX11Bridge.setAutoLaunchOnImport(this@MainActivity, enabled)
                                    termuxStatus = TermuxX11Bridge.getStatus(this@MainActivity)
                                    componentStatus = if (enabled) "Importar .EXE agora abre o jogo imediatamente." else "Importar .EXE mostrará análise antes de abrir."
                                },
                                onToggleAutoDispatchTermux = { enabled ->
                                    TermuxX11Bridge.setAutoDispatchTermux(this@MainActivity, enabled)
                                    termuxStatus = TermuxX11Bridge.getStatus(this@MainActivity)
                                },
                                onOpenTermuxX11 = {
                                    val opened = TermuxX11Bridge.launchTermuxX11(this@MainActivity)
                                    if (!opened) {
                                        runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TermuxX11Bridge.TERMUX_X11_RELEASES_URL)))
                                        }
                                    }
                                },
                                onCopyTermuxSetup = {
                                    TermuxX11Bridge.copyToClipboard(
                                        this@MainActivity,
                                        "Termux Setup",
                                        TermuxX11Bridge.TERMUX_ENABLE_EXT_CMD
                                    )
                                    componentStatus = "Comando allow-external-apps copiado! Cole no Termux."
                                },
                                onImportPackage = { comp ->
                                    pendingImportComponent = comp
                                    packagePicker.launch(arrayOf("*/*"))
                                },
                                onDownloadPackage = { comp ->
                                    scope.launch {
                                        componentStatus = "Abrindo página oficial de releases de ${comp.name}..."
                                        runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(comp.sourceUrl)))
                                        }.onFailure {
                                            componentStatus = "Não foi possível abrir o navegador. Use 'Importar Pacote'."
                                        }
                                    }
                                },
                                onActivatePackage = { comp ->
                                    app.componentManager.setActiveComponent(comp.id)
                                    components = app.componentManager.getCatalogWithState()
                                    componentStatus = "${comp.name} definido como ativo."
                                },
                                onRemovePackage = { comp ->
                                    app.componentManager.removeComponent(comp.id)
                                    components = app.componentManager.getCatalogWithState()
                                    componentStatus = "${comp.name} removido."
                                },
                                onCreateContainer = { name, runtime ->
                                    app.containerManager.createContainer(name, runtime)
                                    containers = app.containerManager.listContainers()
                                    componentStatus = "Container '$name' criado com sucesso!"
                                },
                                onDeleteContainer = { c ->
                                    app.containerManager.deleteContainer(c.id)
                                    containers = app.containerManager.listContainers()
                                    componentStatus = "Container '${c.name}' excluído."
                                }
                            )
                            NavTab.CONTROLS -> ControlsScreen()
                        }

                        if (isImportingExe) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xAA070A0F)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(NovaColors.Surface)
                                        .border(1.dp, NovaColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                        .padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = NovaColors.Cyan)
                                    Text("Preparando .EXE & Termux:X11...", color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Analisando PE32/PE64 e copiando para execução", color = NovaColors.TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Game Details & Per-Game Settings Sheet
                val detail = selectedGame
                if (detail != null) {
                    GameDetailSheet(
                        game = detail,
                        specs = specs,
                        containers = containers,
                        onUpdateGame = { updated ->
                            saveGames(games.map { if (it.id == updated.id) updated else it })
                            selectedGame = updated
                        },
                        onDeleteGame = { toRemove ->
                            saveGames(games.filterNot { it.id == toRemove.id })
                            notify("${toRemove.title} removido da biblioteca.")
                        },
                        onPlayGame = { toLaunch ->
                            selectedGame = null
                            launchGame(toLaunch)
                        },
                        onDismiss = { selectedGame = null }
                    )
                }

                // Optional PE analysis dialog (shown only when auto-launch on import is turned off)
                val pePair = analyzedPeDialog
                if (pePair != null) {
                    val (pe, localPath) = pePair
                    AlertDialog(
                        onDismissRequest = { analyzedPeDialog = null },
                        containerColor = NovaColors.Surface,
                        title = {
                            Text(
                                if (pe.isValidPe) "Executável Windows Detectado" else "Análise do Arquivo",
                                color = NovaColors.Cyan,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(pe.fileName, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold)
                                Text("Tipo: ${pe.peType} • ${pe.architecture}", color = NovaColors.TextSecondary, fontSize = 12.sp)
                                Text("APIs detectadas: ${pe.detectedApis.joinToString(", ")}", color = NovaColors.Emerald, fontSize = 12.sp)
                                if (pe.detectedEngines.isNotEmpty()) {
                                    Text("Engine: ${pe.detectedEngines.joinToString(", ")}", color = NovaColors.Violet, fontSize = 12.sp)
                                }
                                Text(
                                    "Recomendado: ${pe.recommendedRuntime.label} • ${pe.recommendedTranslator.label} • ${pe.recommendedWrapper.label}",
                                    color = NovaColors.TextPrimary,
                                    fontSize = 11.sp
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val title = GameScanner.prettifyTitle(pe.fileName.substringBeforeLast('.'))
                                val entry = GameEntry(
                                    id = "exe-${UUID.randomUUID().toString().take(8)}",
                                    title = title,
                                    executablePath = localPath,
                                    platform = GamePlatform.PC_EXE,
                                    genre = pe.detectedEngines.firstOrNull() ?: "Windows .EXE",
                                    sizeMb = maxOf(1, (pe.fileSizeBytes / (1024L * 1024L)).toInt()),
                                    accentHex = 0xFF00E5FF,
                                    secondaryHex = 0xFF7C4DFF,
                                    compatibility = if (pe.isValidPe) CompatibilityTier.PLAYABLE else CompatibilityTier.EXPERIMENTAL,
                                    compatibilityScore = if (pe.isValidPe) 88 else 68,
                                    peSummary = pe.summary,
                                    config = GameProfileConfig(
                                        translator = pe.recommendedTranslator,
                                        wineRuntime = pe.recommendedRuntime,
                                        graphicsWrapper = pe.recommendedWrapper,
                                        dynarecPreset = pe.recommendedPreset
                                    )
                                )
                                saveGames(listOf(entry) + games)
                                analyzedPeDialog = null
                                launchGame(entry, forcePairNow = true)
                            }) {
                                Text("Adicionar e Jogar (X11)", color = NovaColors.Cyan, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { analyzedPeDialog = null }) {
                                Text("Cancelar", color = NovaColors.TextSecondary)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingExeUri(intent)?.let { incomingExeUri.value = it }
    }

    private fun extractIncomingExeUri(intent: Intent?): Uri? {
        return if (intent?.action == Intent.ACTION_VIEW) intent.data else null
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "jogo.exe"
        var size = 0L
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }
}

@Composable
private fun NovaBottomBar(
    current: NavTab,
    onSelect: (NavTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF0090C11))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NovaColors.Surface)
                .border(1.dp, NovaColors.Border, RoundedCornerShape(22.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) NovaColors.Cyan.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) NovaColors.Cyan else NovaColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) NovaColors.Cyan else NovaColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
