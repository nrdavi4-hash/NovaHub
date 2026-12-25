package com.novahub.emulator.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest

/**
 * App-private runtime storage for NovaHub's bundled Linux-userspace architecture.
 * Presence checks do not certify that the runtime can execute Windows programs.
 */
class NativeRuntimeManager(context: Context) {
    private val appContext = context.applicationContext
    val runtimeRoot: File = File(appContext.filesDir, "runtime")
    val gamesRoot: File = File(appContext.filesDir, "games")

    data class Readiness(
        val winePresent: Boolean,
        val box64Present: Boolean,
        val fexPresent: Boolean,
        val graphicsBackendPresent: Boolean,
        val missing: List<String>
    ) {
        // Intentionally false until the process supervisor and graphics bridge
        // have passed real-device execution tests.
        val canLaunchWindowsGames: Boolean
            get() = false
        val runtimeFilesPresent: Boolean
            get() = winePresent && box64Present && graphicsBackendPresent
    }

    data class ImportedExecutable(val file: File, val sizeBytes: Long, val sha256: String)

    init {
        runtimeRoot.mkdirs()
        gamesRoot.mkdirs()
    }

    fun inspect(): Readiness {
        val proot = File(runtimeRoot, "proot/proot").isExecutableFile()
        val rootfs = File(runtimeRoot, "rootfs")
        val rootfsLoader = File(rootfs, "lib64/ld-linux-x86-64.so.2").isFile ||
            File(rootfs, "lib/x86_64-linux-gnu/ld-linux-x86-64.so.2").isFile
        val wineFile = File(rootfs, "opt/wine/bin/wine")
        val wine = wineFile.isFile && wineFile.length() > 0L
        val box64File = File(runtimeRoot, "box64/box64")
        val box64 = box64File.isFile && box64File.length() > 0L
        val fex = false
        val graphicsFile = File(runtimeRoot, "graphics/libnovahub_display.so")
        val graphics = graphicsFile.isFile && graphicsFile.length() > 0L

        val missing = buildList {
            if (!proot) add("PRoot Android ARM64: runtime/proot/proot")
            if (!rootfs.isDirectory || !rootfsLoader) add("Rootfs x86_64/glibc com loader: runtime/rootfs/")
            if (!wine) add("Wine x86_64: runtime/rootfs/opt/wine/bin/wine")
            if (!box64) add("Box64 Android ARM64/Bionic: runtime/box64/box64")
            if (!graphics) add("Bridge de display Android: runtime/graphics/libnovahub_display.so")
        }

        return Readiness(wine, box64, fex, graphics, missing)
    }

    /**
     * Installs the launcher bundled in the APK into app-private storage.
     * The script is executed by Android's own /system/bin/sh, not Termux.
     */
    fun installLauncher(): File {
        val scriptsDir = File(runtimeRoot, "scripts").apply { mkdirs() }
        val launcher = File(scriptsDir, "run-windows-game.sh")
        appContext.assets.open("runtime/run-windows-game.sh").use { input ->
            FileOutputStream(launcher).use { output -> input.copyTo(output) }
        }
        launcher.setExecutable(true, true)
        return launcher
    }

    /**
     * Starts a supervised launch attempt. The script performs strict runtime,
     * PE, and display-bridge checks and exits with a diagnostic if incomplete.
     */
    fun startWindowsGame(executablePath: String): Process {
        val executable = File(executablePath).canonicalFile
        val gamesCanonical = gamesRoot.canonicalFile
        require(executable.isFile) { "Executável não encontrado: ${executable.name}" }
        require(executable.path.startsWith(gamesCanonical.path + File.separator)) {
            "Importe o jogo para a biblioteca privada do NovaHub antes de iniciar."
        }
        val launcher = installLauncher()
        val logDir = File(appContext.filesDir, "logs").apply { mkdirs() }
        val logFile = File(logDir, "windows-game-${System.currentTimeMillis()}.log")
        return ProcessBuilder("/system/bin/sh", launcher.absolutePath, executable.absolutePath, "--launch")
            .directory(appContext.filesDir)
            .redirectErrorStream(true)
            .redirectOutput(logFile)
            .apply {
                environment()["NOVAHUB_RUNTIME_ROOT"] = runtimeRoot.absolutePath
                environment()["NOVAHUB_GAMES_ROOT"] = gamesRoot.absolutePath
                environment()["NOVAHUB_LOG_DIR"] = logDir.absolutePath
                // NOVAHUB_DISPLAY_READY is intentionally not set here:
                // GameSessionActivity has no native Surface bridge yet.
            }
            .start()
    }

    /** Copies a SAF-selected executable into filesDir/games without Termux. */
    fun importExecutable(uri: Uri, preferredName: String? = null): ImportedExecutable {
        val resolver = appContext.contentResolver
        val displayName = preferredName
            ?: resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: "imported-game.exe"

        val safeName = displayName.substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .trim()
            .ifBlank { "imported-game.exe" }
            .let { if (it.endsWith(".exe", ignoreCase = true)) it else "$it.exe" }

        val original = File(gamesRoot, safeName)
        val target = if (!original.exists()) original else {
            val base = original.nameWithoutExtension
            val ext = original.extension
            var index = 1
            var candidate: File
            do {
                candidate = File(gamesRoot, "$base-$index.$ext")
                index++
            } while (candidate.exists())
            candidate
        }

        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            val input = resolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Não foi possível abrir o arquivo selecionado.")
            input.use { source ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        copied += count
                    }
                    output.fd.sync()
                }
            }
            if (copied < 64L || !hasPortableExecutableHeader(target)) {
                target.delete()
                throw IllegalArgumentException("O arquivo selecionado não contém um cabeçalho PE/Windows válido.")
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            return ImportedExecutable(target, copied, hash)
        } catch (error: Exception) {
            if (target.exists()) target.delete()
            throw error
        }
    }

    private fun hasPortableExecutableHeader(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(2)
            input.read(header) == 2 &&
                header[0] == 'M'.code.toByte() &&
                header[1] == 'Z'.code.toByte()
        }
    }.getOrDefault(false)

    private fun File.isExecutableFile(): Boolean = isFile && length() > 0L && canExecute()
}
