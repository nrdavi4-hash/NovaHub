package com.novahub.emulator.modules

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Local diagnostics and restricted settings backup.
 * Game executables and runtime binaries are deliberately excluded.
 */
class AdvancedManagerModule(private val context: Context) {
    private val allowedFiles = setOf(
        "game_library.json",
        "containers_meta.json",
        "components_state.json",
        "shared_prefs/novahub_controls.xml"
    )

    fun createSettingsBackup(): File {
        val outputDir = File(context.cacheDir, "novahub-backups").apply { mkdirs() }
        val output = File(outputDir, "novahub-settings-" + System.currentTimeMillis() + ".zip")
        ZipOutputStream(FileOutputStream(output)).use { zip ->
            allowedFiles.forEach { relative ->
                val source = File(context.filesDir, relative)
                if (source.isFile) {
                    zip.putNextEntry(ZipEntry(relative))
                    source.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry("backup-info.json"))
            zip.write(
                JSONObject()
                    .put("format", 1)
                    .put("createdAt", System.currentTimeMillis())
                    .put("createdBy", "NovaHub")
                    .toString()
                    .toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()
        }
        return output
    }

    /** Restores only allowlisted metadata files and rejects traversal or oversized archives. */
    fun restoreSettingsBackup(archive: File): Result<Int> = runCatching {
        require(archive.isFile) { "Arquivo de backup não encontrado." }
        var restored = 0
        var totalBytes = 0L
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory || name == "backup-info.json") {
                    zip.closeEntry()
                    continue
                }
                require(name in allowedFiles) { "Entrada não permitida no backup: $name" }
                val destination = File(context.filesDir, name)
                val root = context.filesDir.canonicalPath + File.separator
                require(destination.canonicalPath.startsWith(root)) { "Caminho inválido." }
                destination.parentFile?.mkdirs()
                val temp = File(destination.parentFile, destination.name + ".restore-tmp")
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        require(totalBytes <= MAX_BACKUP_BYTES) { "Backup excede 32 MiB." }
                        output.write(buffer, 0, count)
                    }
                }
                if (destination.exists()) destination.delete()
                check(temp.renameTo(destination)) { "Não foi possível gravar " + destination.name }
                restored++
                zip.closeEntry()
            }
        }
        restored
    }

    fun diagnosticReport(): String = buildString {
        appendLine("NovaHub diagnostic report")
        appendLine("Android SDK: " + Build.VERSION.SDK_INT)
        appendLine("Device: " + Build.MANUFACTURER + " " + Build.MODEL)
        appendLine("Library metadata: " + exists("game_library.json"))
        appendLine("Container metadata: " + exists("containers_meta.json"))
        appendLine("Component metadata: " + exists("components_state.json"))
        appendLine("Backup scope: settings metadata only")
        appendLine("Windows runtime execution: requires separate validation")
    }

    private fun exists(name: String): String =
        if (File(context.filesDir, name).isFile) "present" else "missing"

    private companion object {
        const val MAX_BACKUP_BYTES = 32L * 1024L * 1024L
    }
}
