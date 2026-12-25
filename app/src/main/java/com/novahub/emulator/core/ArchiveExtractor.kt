package com.novahub.emulator.core

import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/**
 * Extracts .zip, .tar, .tar.gz, .tgz and .wcp (Winlator Component Package) archives
 * securely (with Zip-Slip path traversal protection) using pure JDK APIs.
 */
object ArchiveExtractor {

    data class ExtractResult(
        val success: Boolean,
        val filesExtracted: Int,
        val totalBytes: Long,
        val message: String
    )

    fun extract(fileName: String, input: InputStream, destDir: File): ExtractResult {
        if (!destDir.exists()) destDir.mkdirs()
        val lower = fileName.lowercase()
        return runCatching {
            when {
                lower.endsWith(".zip") || lower.endsWith(".wcp") -> extractZip(input, destDir)
                lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> extractTar(GZIPInputStream(BufferedInputStream(input)), destDir)
                lower.endsWith(".tar") -> extractTar(BufferedInputStream(input), destDir)
                else -> {
                    // Save single binary/library file directly
                    val outFile = safeResolve(destDir, File(fileName).name)
                    var bytes = 0L
                    FileOutputStream(outFile).use { out ->
                        bytes = input.copyTo(out)
                    }
                    outFile.setExecutable(true, false)
                    ExtractResult(true, 1, bytes, "Arquivo salvo em ${outFile.name}")
                }
            }
        }.getOrElse { ex ->
            ExtractResult(false, 0, 0L, "Falha ao extrair: ${ex.message ?: ex.javaClass.simpleName}")
        }
    }

    private fun extractZip(input: InputStream, destDir: File): ExtractResult {
        var count = 0
        var totalBytes = 0L
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val target = safeResolve(destDir, entry.name)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { out ->
                        totalBytes += zis.copyTo(out)
                    }
                    if (isLikelyExecutable(target.name)) {
                        target.setExecutable(true, false)
                    }
                    count++
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return ExtractResult(true, count, totalBytes, "$count arquivos extraídos com sucesso.")
    }

    private fun extractTar(input: InputStream, destDir: File): ExtractResult {
        var count = 0
        var totalBytes = 0L
        val header = ByteArray(512)
        while (true) {
            val read = readFully(input, header, 512)
            if (read < 512) break
            if (header.all { it.toInt() == 0 }) break

            val name = readTarString(header, 0, 100)
            val prefix = readTarString(header, 345, 155)
            val fullPath = if (prefix.isNotEmpty()) "$prefix/$name" else name
            val sizeStr = readTarString(header, 124, 12).trim()
            val size = if (sizeStr.isEmpty()) 0L else sizeStr.toLongOrNull(8) ?: 0L
            val typeFlag = header[156].toInt().toChar()

            if (fullPath.isNotEmpty() && !fullPath.contains("PaxHeaders")) {
                val target = safeResolve(destDir, fullPath)
                if (typeFlag == '5') {
                    target.mkdirs()
                } else if (typeFlag == '0' || typeFlag == '\u0000') {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { out ->
                        var remaining = size
                        val buf = ByteArray(8192)
                        while (remaining > 0) {
                            val chunk = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                            if (chunk <= 0) break
                            out.write(buf, 0, chunk)
                            remaining -= chunk
                            totalBytes += chunk
                        }
                    }
                    if (isLikelyExecutable(target.name)) {
                        target.setExecutable(true, false)
                    }
                    count++
                } else {
                    skipFully(input, size)
                }
            } else {
                skipFully(input, size)
            }

            val padding = (512 - (size % 512)) % 512
            if (padding > 0) skipFully(input, padding)
        }
        return ExtractResult(true, count, totalBytes, "$count arquivos TAR extraídos.")
    }

    private fun safeResolve(destDir: File, entryName: String): File {
        val cleaned = entryName.trimStart('/').replace('\\', '/')
        val candidate = File(destDir, cleaned).canonicalFile
        val root = destDir.canonicalFile
        if (!candidate.path.startsWith(root.path)) {
            throw SecurityException("Caminho inválido no pacote: $entryName")
        }
        return candidate
    }

    private fun readFully(input: InputStream, buffer: ByteArray, length: Int): Int {
        var offset = 0
        while (offset < length) {
            val n = input.read(buffer, offset, length - offset)
            if (n <= 0) return offset
            offset += n
        }
        return offset
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var rem = bytes
        val trash = ByteArray(4096)
        while (rem > 0) {
            val n = input.read(trash, 0, minOf(trash.size.toLong(), rem).toInt())
            if (n <= 0) break
            rem -= n
        }
    }

    private fun readTarString(header: ByteArray, offset: Int, len: Int): String {
        var end = offset
        val limit = offset + len
        while (end < limit && header[end].toInt() != 0) end++
        return String(header, offset, end - offset, Charsets.UTF_8)
    }

    private fun isLikelyExecutable(name: String): Boolean {
        val l = name.lowercase()
        return l.endsWith(".so") || l in setOf("wine", "wine64", "wineserver", "box64", "fex", "fexloader", "proot")
    }
}
