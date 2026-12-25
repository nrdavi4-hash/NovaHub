package com.novahub.emulator.core

import com.novahub.emulator.model.*
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Real Windows PE32 / PE32+ executable header & DLL hint scanner.
 * Parses DOS header (MZ), PE signature, COFF header, Optional Header,
 * and scans ASCII/UTF-16 strings for graphics APIs and game engine DLLs.
 */
object PeExecutableAnalyzer {

    private val KNOWN_DLL_REGEX = Regex(
        pattern = "(?i)\\b(d3d12|d3d11|d3d10|d3d9|d3d8|dxgi|vulkan-1|opengl32|xinput1_[34]|xinput9_1_0|" +
            "steam_api64|steam_api|unityplayer|mono-2\\.0-bdwgc|unrealengine|libcef|vcruntime140|" +
            "msvcp140|d3dcompiler_4[37]|openal32|fmod64?|sdl2|physx3|bink2w64|dinput8)\\.dll\\b"
    )

    fun analyzeFile(file: File): PeAnalysisResult {
        if (!file.exists() || !file.canRead()) {
            return fallbackResult(file.name, file.length(), "Arquivo inacessível para leitura.")
        }
        return RandomAccessFile(file, "r").use { raf ->
            val maxHeaderRead = min(file.length(), 4L * 1024L * 1024L).toInt()
            val bytes = ByteArray(maxHeaderRead)
            raf.readFully(bytes)

            // Run the bundled C++/JNI header inspector when available. Kotlin remains
            // the detailed parser and fallback, so devices without the native .so still work.
            val nativeValid = NativeEngine.inspectExecutable(file.absolutePath)?.let { json ->
                runCatching { JSONObject(json).optBoolean("valid", false) }.getOrNull()
            }
            val kotlinResult = analyzeBytes(file.name, file.length(), bytes)
            if (nativeValid == true && !kotlinResult.isValidPe) {
                fallbackResult(file.name, file.length(), "Inconsistência entre a validação PE nativa e a análise detalhada.")
            } else {
                kotlinResult
            }
        }
    }

    fun analyzeStream(fileName: String, fileSize: Long, input: InputStream): PeAnalysisResult {
        val maxRead = 3 * 1024 * 1024
        val buffer = ByteArray(maxRead)
        var total = 0
        while (total < maxRead) {
            val read = input.read(buffer, total, maxRead - total)
            if (read <= 0) break
            total += read
        }
        return analyzeBytes(fileName, if (fileSize > 0) fileSize else total.toLong(), buffer.copyOf(total))
    }

    fun analyzeBytes(fileName: String, fileSizeBytes: Long, data: ByteArray): PeAnalysisResult {
        if (data.size < 64) {
            return fallbackResult(fileName, fileSizeBytes, "Arquivo muito pequeno para ser um executável PE.")
        }
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)

        // Check DOS Magic 'MZ' (0x5A4D)
        val mz = buf.getShort(0).toInt() and 0xFFFF
        if (mz != 0x5A4D) {
            return fallbackResult(
                fileName,
                fileSizeBytes,
                "Assinatura MZ ausente. Pode ser ROM, script ou instalador compactado."
            )
        }

        val peOffset = buf.getInt(0x3C)
        if (peOffset < 0 || peOffset + 24 >= data.size) {
            return fallbackResult(fileName, fileSizeBytes, "Cabeçalho PE deslocado ou truncado.")
        }

        // Check PE signature 'PE\0\0'
        val peSig = buf.getInt(peOffset)
        if (peSig != 0x00004550) {
            return fallbackResult(fileName, fileSizeBytes, "Assinatura PE\\0\\0 inválida (possível DOS 16-bit).")
        }

        val coffOffset = peOffset + 4
        val machine = buf.getShort(coffOffset).toInt() and 0xFFFF
        val optHeaderSize = buf.getShort(coffOffset + 16).toInt() and 0xFFFF
        val optOffset = coffOffset + 20

        val (archLabel, is64Bit) = when (machine) {
            0x014C -> "x86 (32-bit)" to false
            0x8664 -> "x86_64 (64-bit)" to true
            0xAA64 -> "ARM64 Nativo" to true
            0x01C4 -> "ARM32 (Thumb-2)" to false
            else -> "Arquitetura 0x${machine.toString(16).uppercase()}" to false
        }

        var peType = "PE32"
        var subsystem = "Desconhecido"
        if (optOffset + 70 <= data.size && optHeaderSize >= 2) {
            val magic = buf.getShort(optOffset).toInt() and 0xFFFF
            peType = when (magic) {
                0x010B -> "PE32 (32-bit)"
                0x020B -> "PE32+ (64-bit)"
                else -> "PE (0x${magic.toString(16)})"
            }
            if (optOffset + 70 <= data.size) {
                val sub = buf.getShort(optOffset + 68).toInt() and 0xFFFF
                subsystem = when (sub) {
                    2 -> "Windows GUI"
                    3 -> "Windows Console"
                    else -> "Subsystem $sub"
                }
            }
        }

        // Extract ASCII runs to detect imported DLLs, graphics APIs and game engines
        val asciiSample = extractAsciiHintString(data)
        val dllSet = linkedSetOf<String>()
        KNOWN_DLL_REGEX.findAll(asciiSample).forEach { m ->
            dllSet.add(m.value.lowercase())
        }

        val apis = mutableListOf<String>()
        if (dllSet.any { it.startsWith("d3d12") }) apis.add("DirectX 12")
        if (dllSet.any { it.startsWith("d3d11") || it.startsWith("d3d10") }) apis.add("DirectX 11")
        if (dllSet.any { it.startsWith("d3d9") || it.startsWith("d3d8") }) apis.add("DirectX 9")
        if (dllSet.any { it.startsWith("vulkan") }) apis.add("Vulkan")
        if (dllSet.any { it.startsWith("opengl") }) apis.add("OpenGL")
        if (apis.isEmpty()) apis.add("DirectX / GDI (estimado)")

        val engines = mutableListOf<String>()
        if (dllSet.any { it.contains("unityplayer") || it.contains("mono-") }) engines.add("Unity")
        if (asciiSample.contains("UnrealEngine", ignoreCase = true) || asciiSample.contains("UE4", ignoreCase = false) || asciiSample.contains("UE5", ignoreCase = false)) {
            engines.add("Unreal Engine")
        }
        if (asciiSample.contains("Godot", ignoreCase = true)) engines.add("Godot")
        if (dllSet.any { it.contains("steam_api") }) engines.add("Steamworks")
        if (dllSet.any { it.contains("sdl2") }) engines.add("SDL2")
        if (dllSet.any { it.contains("xinput") }) engines.add("Suporte XInput")

        val hints = mutableListOf<String>()
        if (dllSet.any { it.contains("vcruntime140") || it.contains("msvcp140") }) {
            hints.add("Requer Visual C++ 2015–2022 Redistributable no container.")
        }
        if (dllSet.any { it.contains("d3dcompiler_47") || it.contains("d3dcompiler_43") }) {
            hints.add("Recomenda-se instalar d3dcompiler via winetricks.")
        }
        if (dllSet.any { it.contains("steam_api") }) {
            hints.add("Detectado Steamworks: ative bridge ou cliente Steam no container.")
        }

        // Smart engine recommendations
        val recommendedWrapper = when {
            "Vulkan" in apis && "DirectX 12" !in apis -> GraphicsWrapper.NATIVE_VULKAN
            "DirectX 12" in apis -> GraphicsWrapper.VKD3D_PROTON
            "DirectX 11" in apis || "DirectX 9" in apis -> GraphicsWrapper.DXVK_2_4
            "OpenGL" in apis -> GraphicsWrapper.WINED3D
            else -> GraphicsWrapper.DXVK_2_4
        }

        val recommendedTranslator = when {
            machine == 0xAA64 -> CpuTranslator.AUTO
            is64Bit -> CpuTranslator.FEX
            else -> CpuTranslator.BOX64
        }

        val recommendedRuntime = if (is64Bit) WineRuntime.PROTON_ARM64EC else WineRuntime.WINE_10
        val recommendedPreset = when {
            "DirectX 12" in apis || "Unreal Engine" in engines -> DynarecPreset.PERFORMANCE
            "DirectX 9" in apis && !is64Bit -> DynarecPreset.SAFE
            else -> DynarecPreset.BALANCED
        }

        val summary = buildString {
            append("$peType • $archLabel • ${apis.joinToString("/")}")
            if (engines.isNotEmpty()) append(" • ${engines.joinToString(", ")}")
        }

        return PeAnalysisResult(
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            isValidPe = true,
            architecture = archLabel,
            is64Bit = is64Bit,
            peType = peType,
            subsystem = subsystem,
            detectedApis = apis,
            detectedEngines = engines,
            importedDlls = dllSet.toList().sorted(),
            missingRuntimeHints = hints,
            recommendedTranslator = recommendedTranslator,
            recommendedRuntime = recommendedRuntime,
            recommendedWrapper = recommendedWrapper,
            recommendedPreset = recommendedPreset,
            summary = summary
        )
    }

    private fun extractAsciiHintString(data: ByteArray): String {
        val sb = StringBuilder(min(data.size / 2, 131072))
        var runStart = -1
        for (i in data.indices) {
            val b = data[i].toInt() and 0xFF
            val printable = b in 32..126
            if (printable) {
                if (runStart == -1) runStart = i
            } else {
                if (runStart != -1 && i - runStart >= 5) {
                    if (sb.length < 250_000) {
                        sb.append(String(data, runStart, i - runStart, Charsets.US_ASCII))
                        sb.append(' ')
                    }
                }
                runStart = -1
            }
        }
        return sb.toString()
    }

    private fun fallbackResult(fileName: String, sizeBytes: Long, reason: String): PeAnalysisResult {
        return PeAnalysisResult(
            fileName = fileName,
            fileSizeBytes = sizeBytes,
            isValidPe = false,
            architecture = "Não identificado",
            is64Bit = true,
            peType = "Binário",
            subsystem = "Desconhecido",
            detectedApis = listOf("Desconhecido"),
            detectedEngines = emptyList(),
            importedDlls = emptyList(),
            missingRuntimeHints = listOf(reason),
            recommendedTranslator = CpuTranslator.AUTO,
            recommendedRuntime = WineRuntime.PROTON_ARM64EC,
            recommendedWrapper = GraphicsWrapper.DXVK_2_4,
            recommendedPreset = DynarecPreset.BALANCED,
            summary = reason
        )
    }
}
