package com.novahub.emulator.core

import com.novahub.emulator.model.*
import java.io.File

/**
 * Generates the exact Wine / Box64 / FEX / DXVK / VKD3D / Mesa Turnip environment variables
 * and executable launch script for running a Windows .exe inside an Android PRoot/X11 container.
 */
object LaunchCommandBuilder {

    data class LaunchSpec(
        val envMap: Map<String, String>,
        val commandLine: String,
        val shellScript: String,
        val summaryLine: String
    )

    fun build(
        game: GameEntry,
        prefixPath: String,
        runtimeRoot: File,
        pairTermuxX11: Boolean = true,
        display: String = ":0"
    ): LaunchSpec {
        val cfg = game.config
        val env = linkedMapOf<String, String>()

        env["WINEPREFIX"] = prefixPath
        env["WINEARCH"] = "win64"
        env["WINEDEBUG"] = "-all"
        env["DISPLAY"] = display
        if (pairTermuxX11) {
            env["TMPDIR"] = "/data/data/com.termux/files/usr/tmp"
            env["XDG_RUNTIME_DIR"] = "/data/data/com.termux/files/usr/tmp"
            env["MESA_NO_ERROR"] = "1"
        }
        env["PULSE_SERVER"] = "127.0.0.1"
        env["WINE_LARGE_ADDRESS_AWARE"] = "1"
        env["STAGING_SHARED_MEMORY"] = "1"

        if (cfg.esyncEnabled) env["WINEESYNC"] = "1"
        if (cfg.fsyncEnabled) env["WINEFSYNC"] = "1"

        // Translator settings (Box64 / FEX)
        when (cfg.dynarecPreset) {
            DynarecPreset.SAFE -> {
                env["BOX64_DYNAREC_SAFEFLAGS"] = "2"
                env["BOX64_DYNAREC_FASTNAN"] = "0"
                env["BOX64_DYNAREC_STRONGMEM"] = "2"
                env["BOX64_DYNAREC_BIGBLOCK"] = "0"
                env["FEX_TSOENABLED"] = "1"
                env["FEX_MULTIBLOCK"] = "0"
            }
            DynarecPreset.BALANCED -> {
                env["BOX64_DYNAREC_SAFEFLAGS"] = "1"
                env["BOX64_DYNAREC_FASTNAN"] = "1"
                env["BOX64_DYNAREC_STRONGMEM"] = "1"
                env["BOX64_DYNAREC_BIGBLOCK"] = "1"
                env["FEX_TSOENABLED"] = "1"
                env["FEX_MULTIBLOCK"] = "1"
            }
            DynarecPreset.PERFORMANCE -> {
                env["BOX64_DYNAREC_SAFEFLAGS"] = "0"
                env["BOX64_DYNAREC_FASTNAN"] = "1"
                env["BOX64_DYNAREC_FASTROUND"] = "1"
                env["BOX64_DYNAREC_BIGBLOCK"] = "2"
                env["BOX64_DYNAREC_STRONGMEM"] = "0"
                env["FEX_TSOENABLED"] = "0"
                env["FEX_MULTIBLOCK"] = "1"
            }
            DynarecPreset.AGGRESSIVE -> {
                env["BOX64_DYNAREC_SAFEFLAGS"] = "0"
                env["BOX64_DYNAREC_FASTNAN"] = "1"
                env["BOX64_DYNAREC_FASTROUND"] = "1"
                env["BOX64_DYNAREC_BIGBLOCK"] = "3"
                env["BOX64_DYNAREC_FORWARD"] = "512"
                env["BOX64_DYNAREC_STRONGMEM"] = "0"
                env["BOX64_DYNAREC_BLEEDING_EDGE"] = "1"
                env["FEX_TSOENABLED"] = "0"
                env["FEX_MULTIBLOCK"] = "1"
                env["FEX_X87REDUCEDPRECISION"] = "1"
            }
        }

        // Graphics Wrapper
        when (cfg.graphicsWrapper) {
            GraphicsWrapper.DXVK_2_4, GraphicsWrapper.DXVK_ASYNC -> {
                env["WINEDLLOVERRIDES"] = "d3d9,d3d10core,d3d11,dxgi=n,b"
                if (cfg.dxvkAsync || cfg.graphicsWrapper == GraphicsWrapper.DXVK_ASYNC) {
                    env["DXVK_ASYNC"] = "1"
                }
                env["DXVK_STATE_CACHE"] = if (cfg.shaderCacheEnabled) "1" else "0"
                env["DXVK_FRAME_RATE"] = cfg.fpsLimit.toString()
            }
            GraphicsWrapper.VKD3D_PROTON -> {
                env["WINEDLLOVERRIDES"] = "d3d12,d3d12core=n,b"
                env["VKD3D_CONFIG"] = "no_upload_hvv"
                env["VKD3D_FEATURE_LEVEL"] = "12_1"
            }
            GraphicsWrapper.WINED3D -> {
                env["PROTON_USE_WINED3D"] = "1"
            }
            GraphicsWrapper.NATIVE_VULKAN -> {
                env["MESA_VK_WSI_PRESENT_MODE"] = "fifo"
            }
        }

        // GPU Driver hints
        when (cfg.gpuDriver) {
            GpuDriver.TURNIP_25, GpuDriver.TURNIP_24 -> {
                env["MESA_LOADER_DRIVER_OVERRIDE"] = "zink"
                env["TU_DEBUG"] = "noconform,sysmem"
                env["VK_ICD_FILENAMES"] = File(runtimeRoot, "turnip-25/freedreno_icd.aarch64.json").absolutePath
            }
            GpuDriver.PANVK_MALI -> {
                env["MESA_LOADER_DRIVER_OVERRIDE"] = "panfrost"
            }
            else -> Unit
        }

        if (cfg.fsrEnabled) {
            env["WINE_FULLSCREEN_FSR"] = "1"
            env["WINE_FULLSCREEN_FSR_STRENGTH"] = ((100 - cfg.fsrSharpness) / 20).coerceIn(0, 5).toString()
        }

        // Parse user custom env vars
        cfg.customEnvVars.lines()
            .map { it.trim() }
            .filter { it.contains('=') && !it.startsWith('#') }
            .forEach { line ->
                val key = line.substringBefore('=').trim()
                val value = line.substringAfter('=').trim()
                if (key.isNotEmpty()) env[key] = value
            }

        val runner = when (cfg.translator) {
            CpuTranslator.FEX -> "${runtimeRoot.absolutePath}/fex-emu-2601/FEXLoader"
            CpuTranslator.BOX64 -> "${runtimeRoot.absolutePath}/box64-036/box64"
            CpuTranslator.AUTO -> "${runtimeRoot.absolutePath}/proton-10-arm64ec/bin/wine"
        }

        val wineBin = "${runtimeRoot.absolutePath}/${cfg.wineRuntime.tag}/bin/wine"
        val resArg = "explorer /desktop=NovaHub,${cfg.resolution}"
        val quotedExe = "\"${game.executablePath}\""
        val extraArgs = if (cfg.launchArgs.isNotBlank()) " ${cfg.launchArgs.trim()}" else ""
        val command = if (cfg.translator == CpuTranslator.AUTO) {
            "$wineBin $resArg $quotedExe$extraArgs"
        } else {
            "$runner $wineBin $resArg $quotedExe$extraArgs"
        }

        val script = buildString {
            appendLine("#!/system/bin/sh")
            appendLine("# Script gerado automaticamente pelo NovaHub para: ${game.title}")
            env.forEach { (k, v) -> appendLine("export $k=\"$v\"") }
            if (pairTermuxX11) {
                val xNum = display.removePrefix(":")
                appendLine()
                appendLine("# Garante pareamento com o servidor Termux:X11 ($display)")
                appendLine("if [ ! -S \"\$TMPDIR/.X11-unix/X$xNum\" ] && command -v termux-x11 >/dev/null 2>&1; then")
                appendLine("    termux-x11 $display -ac &")
                appendLine("    sleep 2")
                appendLine("fi")
            }
            appendLine()
            appendLine("exec $command")
        }

        val pairTag = if (pairTermuxX11) " • X11($display)" else ""
        val summary = "${cfg.translator.label} • ${cfg.graphicsWrapper.label.substringBefore(' ')} • ${cfg.resolution} @ ${cfg.fpsLimit} FPS$pairTag"
        return LaunchSpec(env, command, script, summary)
    }
}
