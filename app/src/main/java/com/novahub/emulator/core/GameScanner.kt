package com.novahub.emulator.core

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import com.novahub.emulator.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Automatically scans common Android folders (Downloads, Games, ROMs, Steam) or a user-picked SAF tree
 * to discover Windows .exe titles, Steam appmanifest_*.acf files, and retro ROMs.
 */
object GameScanner {

    private val IGNORED_EXE_NAMES = setOf(
        "unins000.exe", "uninstall.exe", "vcredist_x64.exe", "vcredist_x86.exe",
        "dxsetup.exe", "setup.exe", "crashhandler.exe", "unitycrashhandler64.exe",
        "unitycrashhandler32.exe", "ue4prereqsetup_x64.exe", "dotnetfx.exe"
    )

    private val RETRO_EXTENSIONS = mapOf(
        "iso" to GamePlatform.RETRO_PSP,
        "cso" to GamePlatform.RETRO_PSP,
        "chd" to GamePlatform.RETRO_PS2,
        "gba" to GamePlatform.RETRO_GBA,
        "sfc" to GamePlatform.RETRO_SNES,
        "smc" to GamePlatform.RETRO_SNES,
        "n64" to GamePlatform.RETRO_N64,
        "z64" to GamePlatform.RETRO_N64,
        "nds" to GamePlatform.RETRO_NDS,
        "rvz" to GamePlatform.RETRO_GC
    )

    private val ACCENT_PALETTE = listOf(
        0xFF00E5FF to 0xFF7C4DFF,
        0xFFFF6D00 to 0xFFFF1744,
        0xFF00E676 to 0xFF00B0FF,
        0xFFD500F9 to 0xFF651FFF,
        0xFFFFD600 to 0xFFFF6D00
    )

    suspend fun scanCommonFolders(): List<GameEntry> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        val folders = listOf("Download", "Downloads", "Games", "Jogos", "ROMs", "Roms", "PCGames", "Steam")
            .map { File(root, it) }
            .filter { it.exists() && it.canRead() }

        val found = mutableListOf<GameEntry>()
        val seenPaths = mutableSetOf<String>()

        folders.forEach { folder ->
            folder.walkTopDown().maxDepth(4).forEach { file ->
                if (!file.isFile || !file.canRead()) return@forEach
                val lower = file.name.lowercase()

                if (lower.endsWith(".exe") && lower !in IGNORED_EXE_NAMES) {
                    if (seenPaths.add(file.absolutePath)) {
                        val pe = runCatching { PeExecutableAnalyzer.analyzeFile(file) }.getOrNull()
                        found.add(buildEntryFromExe(file, pe))
                    }
                } else if (lower.startsWith("appmanifest_") && lower.endsWith(".acf")) {
                    val acfGame = SteamSyncHelper.parseLocalAcf(file)
                    if (acfGame != null && seenPaths.add(acfGame.executablePath)) {
                        found.add(acfGame)
                    }
                } else {
                    val ext = lower.substringAfterLast('.', "")
                    val retroPlatform = RETRO_EXTENSIONS[ext]
                    if (retroPlatform != null && seenPaths.add(file.absolutePath)) {
                        val (a1, a2) = ACCENT_PALETTE[found.size % ACCENT_PALETTE.size]
                        found.add(
                            GameEntry(
                                id = "rom-${UUID.randomUUID().toString().take(8)}",
                                title = prettifyTitle(file.nameWithoutExtension),
                                executablePath = file.absolutePath,
                                platform = retroPlatform,
                                genre = "Clássico • ${retroPlatform.label}",
                                sizeMb = maxOf(1, (file.length() / (1024L * 1024L)).toInt()),
                                accentHex = a1,
                                secondaryHex = a2,
                                compatibility = CompatibilityTier.PERFECT,
                                compatibilityScore = 96,
                                peSummary = "ROM ${ext.uppercase()} detectada automaticamente."
                            )
                        )
                    }
                }
            }
        }
        found
    }

    suspend fun scanSafTree(context: Context, treeUri: Uri): List<GameEntry> = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val found = mutableListOf<GameEntry>()
        traverseDoc(context, rootDoc, 0, found)
        found
    }

    private fun traverseDoc(
        context: Context,
        doc: DocumentFile,
        depth: Int,
        out: MutableList<GameEntry>
    ) {
        if (depth > 3 || out.size >= 40) return
        doc.listFiles().forEach { child ->
            if (child.isDirectory) {
                traverseDoc(context, child, depth + 1, out)
            } else {
                val name = child.name ?: return@forEach
                val lower = name.lowercase()
                if (lower.endsWith(".exe") && lower !in IGNORED_EXE_NAMES) {
                    val pe = runCatching {
                        context.contentResolver.openInputStream(child.uri)?.use { stream ->
                            PeExecutableAnalyzer.analyzeStream(name, child.length(), stream)
                        }
                    }.getOrNull()
                    val (a1, a2) = ACCENT_PALETTE[out.size % ACCENT_PALETTE.size]
                    val cfg = if (pe != null) {
                        GameProfileConfig(
                            translator = pe.recommendedTranslator,
                            wineRuntime = pe.recommendedRuntime,
                            graphicsWrapper = pe.recommendedWrapper,
                            dynarecPreset = pe.recommendedPreset
                        )
                    } else GameProfileConfig()
                    out.add(
                        GameEntry(
                            id = "exe-${UUID.randomUUID().toString().take(8)}",
                            title = prettifyTitle(name.substringBeforeLast('.')),
                            executablePath = child.uri.toString(),
                            platform = GamePlatform.PC_EXE,
                            genre = "PC Windows",
                            sizeMb = maxOf(1, (child.length() / (1024L * 1024L)).toInt()),
                            accentHex = a1,
                            secondaryHex = a2,
                            compatibility = CompatibilityTier.PLAYABLE,
                            compatibilityScore = if (pe?.isValidPe == true) 86 else 70,
                            peSummary = pe?.summary ?: "Executável selecionado via pasta.",
                            config = cfg
                        )
                    )
                } else {
                    val ext = lower.substringAfterLast('.', "")
                    val retro = RETRO_EXTENSIONS[ext]
                    if (retro != null) {
                        val (a1, a2) = ACCENT_PALETTE[out.size % ACCENT_PALETTE.size]
                        out.add(
                            GameEntry(
                                id = "rom-${UUID.randomUUID().toString().take(8)}",
                                title = prettifyTitle(name.substringBeforeLast('.')),
                                executablePath = child.uri.toString(),
                                platform = retro,
                                genre = "Clássico • ${retro.label}",
                                sizeMb = maxOf(1, (child.length() / (1024L * 1024L)).toInt()),
                                accentHex = a1,
                                secondaryHex = a2,
                                compatibility = CompatibilityTier.PERFECT,
                                compatibilityScore = 95,
                                peSummary = "ROM ${ext.uppercase()} pronta para emulação."
                            )
                        )
                    }
                }
            }
        }
    }

    private fun buildEntryFromExe(file: File, pe: PeAnalysisResult?): GameEntry {
        val parentTitle = file.parentFile?.name?.takeIf {
            it.lowercase() !in setOf("bin", "bin64", "win64", "x64", "binaries", "download", "downloads", "games")
        }
        val title = prettifyTitle(parentTitle ?: file.nameWithoutExtension)
        val (a1, a2) = ACCENT_PALETTE[(title.hashCode().and(0x7fffffff)) % ACCENT_PALETTE.size]
        val cfg = if (pe != null) {
            GameProfileConfig(
                translator = pe.recommendedTranslator,
                wineRuntime = pe.recommendedRuntime,
                graphicsWrapper = pe.recommendedWrapper,
                dynarecPreset = pe.recommendedPreset
            )
        } else GameProfileConfig()

        return GameEntry(
            id = "exe-${UUID.randomUUID().toString().take(8)}",
            title = title,
            executablePath = file.absolutePath,
            platform = GamePlatform.PC_EXE,
            genre = "PC Windows",
            sizeMb = maxOf(1, (file.length() / (1024L * 1024L)).toInt()),
            accentHex = a1,
            secondaryHex = a2,
            compatibility = CompatibilityTier.PLAYABLE,
            compatibilityScore = if (pe?.isValidPe == true) 88 else 72,
            peSummary = pe?.summary ?: "Executável Windows detectado.",
            config = cfg
        )
    }

    fun prettifyTitle(raw: String): String {
        return raw
            .replace('_', ' ')
            .replace('.', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .split(' ')
            .joinToString(" ") { word ->
                if (word.length <= 2) word.uppercase()
                else word.replaceFirstChar { it.uppercase() }
            }
    }
}
