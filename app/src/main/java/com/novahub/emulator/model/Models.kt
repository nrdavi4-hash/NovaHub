package com.novahub.emulator.model

enum class GamePlatform(val label: String) {
    PC_EXE("Windows .EXE"),
    STEAM("Steam"),
    RETRO_PSP("PSP"),
    RETRO_PS2("PS2"),
    RETRO_GBA("GBA"),
    RETRO_SNES("SNES"),
    RETRO_N64("N64"),
    RETRO_NDS("NDS"),
    RETRO_GC("GameCube")
}

enum class CpuTranslator(val label: String, val envPrefix: String) {
    BOX64("Box64 0.36", "BOX64"),
    FEX("FEX-Emu 2601", "FEX"),
    AUTO("Auto (FEX/Box64)", "AUTO")
}

enum class WineRuntime(val label: String, val tag: String) {
    PROTON_ARM64EC("Proton 10 ARM64EC", "proton-10-arm64ec"),
    PROTON_GE("Proton 9.0 GE", "proton-9-ge"),
    WINE_10("Wine 10.0 Staging", "wine-10.0"),
    WINE_9_20("Wine 9.20 Vanilla", "wine-9.20")
}

enum class GraphicsWrapper(val label: String) {
    DXVK_2_4("DXVK 2.4.1 (DX9–11)"),
    DXVK_ASYNC("DXVK 2.3 Async (DX9–11)"),
    VKD3D_PROTON("VKD3D-Proton 2.13 (DX12)"),
    WINED3D("WineD3D (OpenGL)"),
    NATIVE_VULKAN("Vulkan Nativo")
}

enum class GpuDriver(val label: String) {
    TURNIP_25("Turnip Mesa 25.0 (Adreno)"),
    TURNIP_24("Turnip Mesa 24.3 (Adreno)"),
    QUALCOMM_842("Qualcomm System Driver"),
    PANVK_MALI("PanVK / Wrapper (Mali)"),
    SYSTEM_DEFAULT("Driver Vulkan do Sistema")
}

enum class DynarecPreset(val label: String, val description: String) {
    SAFE("Seguro", "Máxima estabilidade para jogos antigos ou com anti-cheat leve"),
    BALANCED("Equilibrado", "Bom equilíbrio entre FPS, temperatura e compatibilidade"),
    PERFORMANCE("Desempenho", "JIT agressivo para jogos 3D exigentes"),
    AGGRESSIVE("Turbo (Extremo)", "Máximo clock lógico e otimizações de memória")
}

enum class OptimizationProfile(val label: String, val shortLabel: String) {
    ULTRA_FPS("Máximo FPS (720p/540p)", "FPS"),
    BALANCED("Equilibrado (720p)", "Equilib."),
    QUALITY("Alta Qualidade (1080p)", "Qualid."),
    BATTERY("Economia Térmica", "Frio"),
    CUSTOM("Personalizado", "Custom")
}

enum class CompatibilityTier(val label: String) {
    PERFECT("Perfeito"),
    PLAYABLE("Jogável"),
    EXPERIMENTAL("Experimental"),
    UNVERIFIED("A testar")
}

enum class ComponentCategory(val label: String) {
    WINE("Wine / Proton"),
    TRANSLATOR("Box64 / FEX"),
    DX_WRAPPER("DXVK / VKD3D"),
    GPU_DRIVER("Drivers GPU"),
    ROOTFS("Linux RootFS")
}

data class PeAnalysisResult(
    val fileName: String,
    val fileSizeBytes: Long,
    val isValidPe: Boolean,
    val architecture: String, // x86 (32-bit), x86_64 (64-bit), ARM64, Desconhecido
    val is64Bit: Boolean,
    val peType: String, // PE32, PE32+
    val subsystem: String, // GUI, Console
    val detectedApis: List<String>, // DirectX 12, DirectX 11, DirectX 9, Vulkan, OpenGL
    val detectedEngines: List<String>, // Unity, Unreal, Godot, Mono, etc.
    val importedDlls: List<String>,
    val missingRuntimeHints: List<String>,
    val recommendedTranslator: CpuTranslator,
    val recommendedRuntime: WineRuntime,
    val recommendedWrapper: GraphicsWrapper,
    val recommendedPreset: DynarecPreset,
    val summary: String
)

data class GameProfileConfig(
    val resolution: String = "1280x720",
    val fpsLimit: Int = 60,
    val fsrEnabled: Boolean = true,
    val fsrSharpness: Int = 60,
    val frameGenEnabled: Boolean = false,
    val translator: CpuTranslator = CpuTranslator.FEX,
    val wineRuntime: WineRuntime = WineRuntime.PROTON_ARM64EC,
    val graphicsWrapper: GraphicsWrapper = GraphicsWrapper.DXVK_2_4,
    val gpuDriver: GpuDriver = GpuDriver.TURNIP_25,
    val dynarecPreset: DynarecPreset = DynarecPreset.BALANCED,
    val esyncEnabled: Boolean = true,
    val fsyncEnabled: Boolean = false,
    val dxvkAsync: Boolean = true,
    val shaderCacheEnabled: Boolean = true,
    val customEnvVars: String = "WINEDEBUG=-all\nDXVK_HUD=fps,gpuload",
    val launchArgs: String = "",
    val virtualControlsEnabled: Boolean = true,
    val hudEnabled: Boolean = true,
    val profileMode: OptimizationProfile = OptimizationProfile.BALANCED,
    val containerId: String = "default-proton10"
)

data class GameEntry(
    val id: String,
    val title: String,
    val executablePath: String,
    val platform: GamePlatform = GamePlatform.PC_EXE,
    val genre: String = "Ação",
    val sizeMb: Int = 0,
    val steamAppId: String? = null,
    val coverUrl: String? = null,
    val accentHex: Long = 0xFF00E5FF,
    val secondaryHex: Long = 0xFF7C4DFF,
    val compatibility: CompatibilityTier = CompatibilityTier.PLAYABLE,
    val compatibilityScore: Int = 85,
    val lastPlayedEpochMs: Long = 0L,
    val playTimeMinutes: Int = 0,
    val isFavorite: Boolean = false,
    val isDemoEntry: Boolean = false,
    val peSummary: String = "",
    val config: GameProfileConfig = GameProfileConfig()
)

data class ContainerInfo(
    val id: String,
    val name: String,
    val wineRuntime: WineRuntime,
    val architecture: String, // ARM64EC / x86_64 / WoW64
    val createdAtMs: Long,
    val prefixPath: String,
    val sizeMb: Int,
    val isReady: Boolean,
    val windowsVersion: String = "win10"
)

data class RuntimeComponent(
    val id: String,
    val name: String,
    val version: String,
    val category: ComponentCategory,
    val sizeMb: Int,
    val description: String,
    val sourceUrl: String,
    val isInstalled: Boolean = false,
    val isActive: Boolean = false,
    val localPath: String = ""
)

data class DeviceSpecs(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val socName: String,
    val cpuAbis: String,
    val cpuCores: Int,
    val maxCpuMhz: Int,
    val gpuVendorHint: String,
    val hasVulkan: Boolean,
    val vulkanLevel: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val storageTotalGb: Long,
    val storageFreeGb: Long,
    val batteryPercent: Int,
    val batteryTempC: Float,
    val recommendedDriver: GpuDriver,
    val recommendedTranslator: CpuTranslator,
    val deviceTier: String // Flagship, Intermediário+, Intermediário, Básico
)

data class LiveTelemetry(
    val fps: Int = 0,
    val frameTimeMs: Float = 0f,
    val cpuLoadPercent: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val batteryTempC: Float = 0f,
    val batteryPercent: Int = 0,
    val thermalStatus: String = "Normal"
)

data class ConnectedController(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isGamepad: Boolean,
    val isJoystick: Boolean,
    val hasVibrator: Boolean,
    val descriptor: String
)

data class VirtualControlItem(
    val id: String,
    val label: String,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1f,
    val kind: String // DPAD, STICK_L, STICK_R, BTN, SHOULDER, SYSTEM
)
