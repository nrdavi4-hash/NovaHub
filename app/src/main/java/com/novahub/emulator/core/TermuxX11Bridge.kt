package com.novahub.emulator.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pairs NovaHub seamlessly with Termux:X11 (and Termux when installed):
 * - Persists pairing preferences (alwaysPairTermuxX11 = true, autoLaunchOnImport = true, display = ":0")
 * - Copies imported content:// .exe files into a real local executable path usable by Wine/Termux
 * - Exports launch scripts both into the container and into an accessible launcher folder
 * - Starts Termux:X11 automatically and optionally dispatches RUN_COMMAND to Termux
 */
object TermuxX11Bridge {

    const val PKG_TERMUX_X11 = "com.termux.x11"
    const val PKG_TERMUX = "com.termux"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    const val TERMUX_X11_RELEASES_URL = "https://github.com/termux/termux-x11/releases"
    const val TERMUX_RELEASES_URL = "https://github.com/termux/termux-app/releases"
    const val TERMUX_ENABLE_EXT_CMD =
        "mkdir -p ~/.termux && echo \"allow-external-apps = true\" >> ~/.termux/termux.properties && termux-reload-settings"

    private const val PREFS = "novahub_termux_x11"
    private const val KEY_ALWAYS_PAIR = "always_pair_termux_x11"
    private const val KEY_AUTO_LAUNCH_IMPORT = "auto_launch_on_import"
    private const val KEY_AUTO_DISPATCH_TERMUX = "auto_dispatch_termux_cmd"
    private const val KEY_DISPLAY = "x11_display"

    data class PairingStatus(
        val termuxX11Installed: Boolean,
        val termuxInstalled: Boolean,
        val hasRunCommandPermission: Boolean,
        val alwaysPairEnabled: Boolean,
        val autoLaunchOnImport: Boolean,
        val autoDispatchTermux: Boolean,
        val display: String,
        val x11SocketHint: String
    )

    data class PairResult(
        val x11Launched: Boolean,
        val termuxDispatched: Boolean,
        val commandCopied: Boolean,
        val scriptPath: String,
        val message: String
    )

    fun getStatus(context: Context): PairingStatus {
        val pm = context.packageManager
        val x11Installed = isPackageInstalled(pm, PKG_TERMUX_X11)
        val termuxInstalled = isPackageInstalled(pm, PKG_TERMUX)
        val hasRunPerm = context.checkSelfPermission("com.termux.permission.RUN_COMMAND") ==
            PackageManager.PERMISSION_GRANTED
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val display = prefs.getString(KEY_DISPLAY, ":0") ?: ":0"
        return PairingStatus(
            termuxX11Installed = x11Installed,
            termuxInstalled = termuxInstalled,
            hasRunCommandPermission = hasRunPerm,
            alwaysPairEnabled = prefs.getBoolean(KEY_ALWAYS_PAIR, true),
            autoLaunchOnImport = prefs.getBoolean(KEY_AUTO_LAUNCH_IMPORT, true),
            autoDispatchTermux = prefs.getBoolean(KEY_AUTO_DISPATCH_TERMUX, true),
            display = display,
            x11SocketHint = "/data/data/com.termux/files/usr/tmp/.X11-unix/X${display.removePrefix(":")}"
        )
    }

    fun setAlwaysPair(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ALWAYS_PAIR, enabled)
            .apply()
    }

    fun setAutoLaunchOnImport(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_LAUNCH_IMPORT, enabled)
            .apply()
    }

    fun setAutoDispatchTermux(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_DISPATCH_TERMUX, enabled)
            .apply()
    }

    fun setDisplay(context: Context, display: String) {
        val normalized = display.trim().ifEmpty { ":0" }.let { if (it.startsWith(":")) it else ":$it" }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DISPLAY, normalized)
            .apply()
    }

    /**
     * Copies a SAF content:// .exe into a real internal file path so Wine/Box64/FEX/Termux
     * can execute it without Android scoped-storage URI restrictions.
     */
    suspend fun copyExeToLocalStorage(context: Context, uri: Uri, fileName: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifEmpty { "game.exe" }
                val slug = safeName.substringBeforeLast('.').lowercase().take(28).ifEmpty { "game" }
                val targetDir = File(context.filesDir, "games/$slug").apply { mkdirs() }
                val destFile = File(targetDir, safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                destFile.setReadable(true, false)
                destFile.setExecutable(true, false)
                destFile
            }.getOrNull()
        }

    /**
     * Saves the generated launch script both inside the Wine container and in a shared
     * Downloads/NovaHub folder (best-effort) for easy execution from Termux.
     */
    fun exportLaunchScript(context: Context, gameId: String, prefixPath: String, script: String): File {
        val containerScript = File(prefixPath, "launch_${gameId}.sh").apply {
            parentFile?.mkdirs()
            writeText(script)
            setReadable(true, false)
            setExecutable(true, false)
        }

        // Also mirror to Download/NovaHub if writable so Termux can run it directly
        runCatching {
            val dlDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "NovaHub"
            )
            if (dlDir.exists() || dlDir.mkdirs()) {
                val shared = File(dlDir, "launch_${gameId}.sh")
                shared.writeText(script)
                shared.setReadable(true, false)
                shared.setExecutable(true, false)
                return shared
            }
        }

        return containerScript
    }

    /**
     * Launches Termux:X11 display server app and optionally dispatches the launch script to Termux.
     * Always copies the ready-to-run shell command to the clipboard as a reliable fallback.
     */
    fun pairAndLaunch(context: Context, scriptFile: File, copyCommand: Boolean = true): PairResult {
        val status = getStatus(context)
        val cmd = "sh \"${scriptFile.absolutePath}\""

        var copied = false
        if (copyCommand) {
            copied = copyToClipboard(context, "NovaHub Launch", cmd)
        }

        var x11Launched = false
        if (status.termuxX11Installed) {
            x11Launched = launchTermuxX11(context)
        }

        var termuxDispatched = false
        if (status.termuxInstalled && status.autoDispatchTermux) {
            termuxDispatched = sendRunCommandToTermux(context, scriptFile)
        }

        val message = when {
            x11Launched && termuxDispatched ->
                "Termux:X11 pareado e comando enviado ao Termux!"
            x11Launched && status.termuxInstalled ->
                "Termux:X11 aberto! Comando copiado para colar no Termux."
            x11Launched ->
                "Termux:X11 aberto (${status.display})! Comando copiado."
            !status.termuxX11Installed ->
                "Termux:X11 não instalado no celular. Instale para pareamento automático."
            else ->
                "Não foi possível abrir o Termux:X11. Comando copiado para a área de transferência."
        }

        return PairResult(
            x11Launched = x11Launched,
            termuxDispatched = termuxDispatched,
            commandCopied = copied,
            scriptPath = scriptFile.absolutePath,
            message = message
        )
    }

    fun launchTermuxX11(context: Context): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(PKG_TERMUX_X11)
                ?: Intent(Intent.ACTION_MAIN).apply {
                    component = ComponentName(PKG_TERMUX_X11, "$PKG_TERMUX_X11.MainActivity")
                }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun sendRunCommandToTermux(context: Context, scriptFile: File): Boolean {
        return runCatching {
            val intent = Intent(ACTION_RUN_COMMAND).apply {
                setClassName(PKG_TERMUX, "com.termux.app.RunCommandService")
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf(scriptFile.absolutePath))
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
                putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
            }
            context.startService(intent)
            true
        }.getOrDefault(false)
    }

    fun openTermuxApp(context: Context): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(PKG_TERMUX) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return runCatching {
            pm.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }
}
