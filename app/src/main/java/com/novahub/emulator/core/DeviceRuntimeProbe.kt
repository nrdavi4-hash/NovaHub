package com.novahub.emulator.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.util.Locale

/**
 * Read-only hardware and OS probe used to build a truthful runtime compatibility report.
 *
 * These values describe Android's advertised capabilities. They do not prove that
 * Wine, Box64, Vulkan translation, or a Windows game can run on this device.
 */
object DeviceRuntimeProbe {

    data class Report(
        val manufacturer: String,
        val model: String,
        val device: String,
        val androidVersion: String,
        val sdkInt: Int,
        val supportedAbis: List<String>,
        val totalRamBytes: Long,
        val availableRamBytes: Long,
        val internalStorageAvailableBytes: Long,
        val internalStorageTotalBytes: Long,
        val glEsVersion: String,
        val vulkanFeatures: List<String>,
        val is64BitProcess: Boolean
    ) {
        val hasArm64: Boolean
            get() = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }

        val summary: String
            get() = buildString {
                appendLine("$manufacturer $model ($device)")
                appendLine("Android $androidVersion (API $sdkInt)")
                appendLine("ABIs: ${supportedAbis.joinToString().ifBlank { "não informado" }}")
                appendLine("RAM: ${formatBytes(availableRamBytes)} livre / ${formatBytes(totalRamBytes)} total")
                appendLine("Armazenamento: ${formatBytes(internalStorageAvailableBytes)} livre / ${formatBytes(internalStorageTotalBytes)} total")
                appendLine("OpenGL ES: ${glEsVersion.ifBlank { "não informado" }}")
                appendLine("Vulkan: ${vulkanFeatures.joinToString().ifBlank { "não anunciado pelo Android" }}")
                append("Processo 64-bit: ${if (is64BitProcess) "sim" else "não"}")
            }
    }

    fun inspect(context: Context): Report {
        val appContext = context.applicationContext
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val storage = StatFs(Environment.getDataDirectory().absolutePath)
        val packageManager = appContext.packageManager
        val vulkan = packageManager.systemAvailableFeatures
            .mapNotNull { it.name }
            .filter { it.startsWith("android.hardware.vulkan", ignoreCase = true) }
            .sorted()

        return Report(
            manufacturer = Build.MANUFACTURER.orUnknown(),
            model = Build.MODEL.orUnknown(),
            device = Build.DEVICE.orUnknown(),
            androidVersion = Build.VERSION.RELEASE.orUnknown(),
            sdkInt = Build.VERSION.SDK_INT,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            totalRamBytes = memory.totalMem,
            availableRamBytes = memory.availMem,
            internalStorageAvailableBytes = storage.availableBytes,
            internalStorageTotalBytes = storage.totalBytes,
            glEsVersion = packageManager.systemAvailableFeatures
                .firstOrNull { it.name == null }
                ?.glEsVersion
                ?.let { String.format(Locale.US, "%.1f", it / 10.0) }
                .orEmpty(),
            vulkanFeatures = vulkan,
            is64BitProcess = android.os.Process.is64Bit()
        )
    }

    private fun String?.orUnknown(): String = this?.takeIf { it.isNotBlank() } ?: "Desconhecido"

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val gib = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gib >= 1.0) String.format(Locale.US, "%.2f GB", gib)
        else String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))
    }
}
