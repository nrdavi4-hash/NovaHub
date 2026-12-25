package com.novahub.emulator.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * App-private storage and readiness checks for a future Termux-free runtime.
 * This class deliberately does not claim to execute Windows applications.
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
        val canLaunchWindowsGames: Boolean
            get() = winePresent && (box64Present || fexPresent) && graphicsBackendPresent
    }

    data class ImportedExecutable(val file: File, val sizeBytes: Long, val sha256: String)

    init {
        runtimeRoot.mkdirs()
        gamesRoot.mkdirs()
    }

    fun inspect(): Readiness {
        val wine = File(runtimeRoot, "wine/bin/wine").isExecutableFile()
        val box64 = File(runtimeRoot, "box64/box64").isExecutableFile()
        val fex = File(runtimeRoot, "fex/FEXInterpreter").isExecutableFile()
        val graphicsFile = File(runtimeRoot, "graphics/libnovahub_wine_surface.so")
        val graphics = graphicsFile.isFile && graphicsFile.length() > 0L
        val missing = buildList {
            if (!wine) add("Wine Android/Bionic: runtime/wine/bin/wine")
            if (!box64) add("Box64 Android/Bionic: runtime/box64/box64")
            if (!fex) add("FEX Android/Bionic: runtime/fex/FEXInterpreter")
            if (!graphics) add("Backend gráfico Android: runtime/graphics/libnovahub_wine_surface.so")
            if (!box64 && !fex) add("Tradutor x86/x86_64 compatível com Android")
        }
        return Readiness(wine, box64, fex, graphics, missing.distinct())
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
