package com.novahub.emulator.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.novahub.emulator.model.*
import java.io.File

/**
 * Reads real Android hardware telemetry (SoC, CPU cores/freq, RAM, Storage, Vulkan, Battery/Temp)
 * and computes optimal Windows emulation presets per device tier.
 */
object DeviceOptimizer {

    fun inspectDevice(context: Context): DeviceSpecs {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val storageTotalGb = (stat.blockCountLong * stat.blockSizeLong) / (1024L * 1024L * 1024L)
        val storageFreeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L * 1024L)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) ?: 320
        val tempC = tempTenths / 10f

        val pm = context.packageManager
        val hasVulkan = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val vulkanLevel = pm.systemAvailableFeatures
            .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL }
            ?.version ?: if (hasVulkan) 1 else 0

        val cores = Runtime.getRuntime().availableProcessors()
        val maxMhz = readMaxCpuFreqMhz(cores)
        val socName = readSocName()
        val gpuHint = inferGpuVendor(socName, Build.HARDWARE, Build.BOARD)

        val recommendedDriver = when {
            gpuHint.contains("Adreno", ignoreCase = true) -> GpuDriver.TURNIP_25
            gpuHint.contains("Mali", ignoreCase = true) -> GpuDriver.PANVK_MALI
            else -> GpuDriver.SYSTEM_DEFAULT
        }

        val recommendedTranslator = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) {
            if (totalRamMb >= 7500) CpuTranslator.FEX else CpuTranslator.BOX64
        } else {
            CpuTranslator.BOX64
        }

        val tier = when {
            totalRamMb >= 10000 && maxMhz >= 2800 -> "Flagship"
            totalRamMb >= 7000 && maxMhz >= 2200 -> "Intermediário+"
            totalRamMb >= 4500 -> "Intermediário"
            else -> "Básico"
        }

        return DeviceSpecs(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            socName = socName,
            cpuAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCores = cores,
            maxCpuMhz = maxMhz,
            gpuVendorHint = gpuHint,
            hasVulkan = hasVulkan,
            vulkanLevel = vulkanLevel,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            storageTotalGb = storageTotalGb,
            storageFreeGb = storageFreeGb,
            batteryPercent = batteryPct,
            batteryTempC = tempC,
            recommendedDriver = recommendedDriver,
            recommendedTranslator = recommendedTranslator,
            deviceTier = tier
        )
    }

    fun applyProfile(base: GameProfileConfig, profile: OptimizationProfile, specs: DeviceSpecs): GameProfileConfig {
        return when (profile) {
            OptimizationProfile.ULTRA_FPS -> base.copy(
                resolution = if (specs.deviceTier == "Flagship") "1280x720" else "960x544",
                fpsLimit = 60,
                fsrEnabled = true,
                fsrSharpness = 70,
                frameGenEnabled = specs.deviceTier == "Flagship",
                translator = specs.recommendedTranslator,
                gpuDriver = specs.recommendedDriver,
                dynarecPreset = DynarecPreset.AGGRESSIVE,
                esyncEnabled = true,
                dxvkAsync = true,
                shaderCacheEnabled = true,
                profileMode = profile
            )
            OptimizationProfile.BALANCED -> base.copy(
                resolution = "1280x720",
                fpsLimit = 60,
                fsrEnabled = true,
                fsrSharpness = 55,
                frameGenEnabled = false,
                translator = specs.recommendedTranslator,
                gpuDriver = specs.recommendedDriver,
                dynarecPreset = DynarecPreset.BALANCED,
                esyncEnabled = true,
                dxvkAsync = true,
                shaderCacheEnabled = true,
                profileMode = profile
            )
            OptimizationProfile.QUALITY -> base.copy(
                resolution = if (specs.deviceTier == "Flagship") "1920x1080" else "1600x900",
                fpsLimit = 45,
                fsrEnabled = false,
                fsrSharpness = 40,
                frameGenEnabled = false,
                translator = specs.recommendedTranslator,
                gpuDriver = specs.recommendedDriver,
                dynarecPreset = DynarecPreset.PERFORMANCE,
                esyncEnabled = true,
                dxvkAsync = true,
                shaderCacheEnabled = true,
                profileMode = profile
            )
            OptimizationProfile.BATTERY -> base.copy(
                resolution = "960x544",
                fpsLimit = 30,
                fsrEnabled = true,
                fsrSharpness = 50,
                frameGenEnabled = false,
                translator = CpuTranslator.BOX64,
                gpuDriver = specs.recommendedDriver,
                dynarecPreset = DynarecPreset.SAFE,
                esyncEnabled = true,
                dxvkAsync = true,
                shaderCacheEnabled = true,
                profileMode = profile
            )
            OptimizationProfile.CUSTOM -> base.copy(profileMode = profile)
        }
    }

    /**
     * Frees app caches, trims JVM memory, and returns MB reclaimed (plus RAM delta).
     */
    fun performMemoryAndCacheBoost(context: Context): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

        var cacheBytes = 0L
        context.cacheDir?.walkTopDown()?.forEach { file ->
            if (file.isFile && !file.name.endsWith(".cover")) {
                cacheBytes += file.length()
                file.delete()
            }
        }
        System.gc()
        Thread.sleep(150)

        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val reclaimedCacheMb = cacheBytes / (1024L * 1024L)
        val freedRamMb = maxOf(0L, (after.availMem - before.availMem) / (1024L * 1024L))
        return reclaimedCacheMb to freedRamMb
    }

    private fun readSocName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socModel = Build.SOC_MODEL
            if (!socModel.isNullOrBlank() && socModel != "unknown") {
                val mfg = Build.SOC_MANUFACTURER.takeIf { !it.isNullOrBlank() && it != "unknown" } ?: ""
                return "$mfg $socModel".trim()
            }
        }
        val cpuInfo = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        val hwLine = cpuInfo.lines().firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
            ?.substringAfter(':')?.trim()
        return hwLine?.takeIf { it.isNotEmpty() } ?: "${Build.HARDWARE} (${Build.BOARD})"
    }

    private fun inferGpuVendor(soc: String, hw: String, board: String): String {
        val combined = "$soc $hw $board".lowercase()
        return when {
            combined.contains("qcom") || combined.contains("snapdragon") || combined.contains("sm8") ||
                combined.contains("sm7") || combined.contains("kalama") || combined.contains("pineapple") ||
                combined.contains("taro") || combined.contains("lahaina") || combined.contains("adreno") ->
                "Qualcomm Adreno (Turnip suportado)"
            combined.contains("dimensity") || combined.contains("mt6") || combined.contains("mt8") ||
                combined.contains("kirin") || combined.contains("mali") ->
                "ARM Mali (PanVK/Wrapper)"
            combined.contains("exynos") || combined.contains("s5e") ->
                "Samsung Xclipse / Mali"
            combined.contains("tensor") ->
                "Google Tensor (Immortalis/Mali)"
            combined.contains("goldfish") || combined.contains("ranchu") ->
                "GPU Virtual (SwiftShader/Host)"
            else -> "GPU Vulkan Móvel (${Build.HARDWARE})"
        }
    }

    private fun readMaxCpuFreqMhz(cores: Int): Int {
        var maxKhz = 0
        for (i in 0 until cores) {
            val file = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (file.exists()) {
                val khz = runCatching { file.readText().trim().toInt() }.getOrDefault(0)
                if (khz > maxKhz) maxKhz = khz
            }
        }
        return if (maxKhz > 0) maxKhz / 1000 else 2400
    }
}
