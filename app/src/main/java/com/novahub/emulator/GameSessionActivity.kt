package com.novahub.emulator

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.novahub.emulator.core.ControllerManager
import com.novahub.emulator.core.LaunchCommandBuilder
import com.novahub.emulator.core.TermuxX11Bridge
import com.novahub.emulator.ui.components.FloatingHudOverlay
import com.novahub.emulator.ui.components.StatusBadge
import com.novahub.emulator.ui.components.VirtualControlsOverlay
import com.novahub.emulator.ui.theme.NovaColors
import com.novahub.emulator.ui.theme.NovaHubTheme
import kotlinx.coroutines.delay
import java.io.File

/**
 * Fullscreen landscape game session host.
 * Always pairs with Termux:X11 when enabled, exports the launch script for Termux/X11,
 * auto-dispatches RUN_COMMAND (or opens Termux:X11 + copies command), and renders
 * the live Floating HUD + Virtual Gamepad overlay.
 */
class GameSessionActivity : ComponentActivity() {

    companion object {
        const val EXTRA_GAME_ID = "game_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_EXE_PATH = "exe_path"
        const val EXTRA_CONTAINER_ID = "container_id"
        const val EXTRA_FPS_LIMIT = "fps_limit"
        const val EXTRA_RESOLUTION = "resolution"
        const val EXTRA_TRANSLATOR = "translator"
        const val EXTRA_WRAPPER = "wrapper"
        const val EXTRA_CONTROLS = "controls"
        const val EXTRA_HUD = "hud"
        const val EXTRA_AUTO_PAIR_NOW = "auto_pair_now"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val app = application as NovaHubApp
        val gameId = intent.getStringExtra(EXTRA_GAME_ID) ?: ""
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Sessão Windows"
        val translator = intent.getStringExtra(EXTRA_TRANSLATOR) ?: "FEX"
        val wrapper = intent.getStringExtra(EXTRA_WRAPPER) ?: "DXVK"
        val resolution = intent.getStringExtra(EXTRA_RESOLUTION) ?: "1280x720"
        val initialFpsLimit = intent.getIntExtra(EXTRA_FPS_LIMIT, 60)
        val initialControls = intent.getBooleanExtra(EXTRA_CONTROLS, true)
        val hudEnabled = intent.getBooleanExtra(EXTRA_HUD, true)
        val forcePairNow = intent.getBooleanExtra(EXTRA_AUTO_PAIR_NOW, false)

        val pairStatus = TermuxX11Bridge.getStatus(this)
        val shouldPairX11 = pairStatus.alwaysPairEnabled || forcePairNow

        val game = app.libraryRepository.loadGames().firstOrNull { it.id == gameId }
        val container = app.containerManager.listContainers().firstOrNull { it.id == game?.config?.containerId }
            ?: app.containerManager.listContainers().firstOrNull()
        val prefixPath = container?.prefixPath ?: File(filesDir, "containers/default").absolutePath
        val runtimeRoot = File(filesDir, "runtime")

        val launchScriptText = if (game != null) {
            LaunchCommandBuilder.build(
                game = game,
                prefixPath = prefixPath,
                runtimeRoot = runtimeRoot,
                pairTermuxX11 = shouldPairX11,
                display = pairStatus.display
            ).shellScript
        } else {
            "# Nenhum executável vinculado."
        }

        val scriptFile = TermuxX11Bridge.exportLaunchScript(
            context = this,
            gameId = gameId.ifEmpty { "session" },
            prefixPath = prefixPath,
            script = launchScriptText
        )
        val launchCmd = "sh \"${scriptFile.absolutePath}\""

        // Auto-pair with Termux:X11 right away if enabled
        val initialPairResult = if (shouldPairX11) {
            TermuxX11Bridge.pairAndLaunch(this, scriptFile, copyCommand = true)
        } else {
            null
        }

        app.performanceMonitor.startFrameSampling()

        setContent {
            NovaHubTheme {
                var telemetry by remember { mutableStateOf(app.performanceMonitor.sampleSystemNow()) }
                var controlsVisible by remember { mutableStateOf(initialControls) }
                var opacity by remember { mutableFloatStateOf(ControllerManager.loadOpacity(this)) }
                var fpsLimit by remember { mutableIntStateOf(initialFpsLimit) }
                var lastButton by remember { mutableStateOf("Aguardando entrada...") }
                var showLog by remember { mutableStateOf(false) }
                var pairingNote by remember {
                    mutableStateOf(initialPairResult?.message ?: "Pareamento Termux:X11 desativado.")
                }
                val layout = remember { ControllerManager.loadLayout(this) }

                LaunchedEffect(Unit) {
                    while (true) {
                        telemetry = app.performanceMonitor.sampleSystemNow()
                        delay(700L)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF132035), Color(0xFF070A0F))
                            )
                        )
                ) {
                    // Center session viewport / Termux:X11 pairing console
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 540.dp)
                            .padding(20.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xD80D131D))
                            .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, tint = NovaColors.Cyan, modifier = Modifier.size(20.dp))
                            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(
                                text = "Termux:X11 ${if (pairStatus.termuxX11Installed) "OK" else "Ausente"}",
                                color = if (pairStatus.termuxX11Installed) NovaColors.Emerald else NovaColors.Amber
                            )
                            StatusBadge(
                                text = "Termux ${if (pairStatus.termuxInstalled) "OK" else "Opcional"}",
                                color = if (pairStatus.termuxInstalled) NovaColors.Cyan else NovaColors.TextSecondary
                            )
                            StatusBadge(
                                text = "DISPLAY ${pairStatus.display}",
                                color = NovaColors.Violet
                            )
                        }

                        Text(
                            "$translator • ${wrapper.substringBefore(' ')} • $resolution @ ${fpsLimit} FPS",
                            color = NovaColors.Cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            pairingNote,
                            color = if (pairStatus.termuxX11Installed) NovaColors.Emerald else NovaColors.Amber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )

                        if (showLog) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 115.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF05070B))
                                    .border(1.dp, NovaColors.Border, RoundedCornerShape(10.dp))
                                    .padding(9.dp)
                            ) {
                                Text(
                                    text = launchScriptText.lines().take(10).joinToString("\n"),
                                    color = NovaColors.Emerald,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    lineHeight = 12.5.sp
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SessionChipButton(
                                label = "Testar tela nativa",
                                icon = Icons.Default.Terminal,
                                accent = NovaColors.Cyan
                            ) {
                                startActivity(Intent(this@GameSessionActivity, NativeViewportActivity::class.java))
                            }

                            if (pairStatus.termuxX11Installed) {
                                SessionChipButton(
                                    label = "Abrir Termux:X11",
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    accent = NovaColors.Cyan
                                ) {
                                    val res = TermuxX11Bridge.pairAndLaunch(this@GameSessionActivity, scriptFile, copyCommand = true)
                                    pairingNote = res.message
                                }
                            } else {
                                SessionChipButton(
                                    label = "Baixar Termux:X11",
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    accent = NovaColors.Amber
                                ) {
                                    runCatching {
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TermuxX11Bridge.TERMUX_X11_RELEASES_URL)))
                                    }
                                }
                            }

                            if (pairStatus.termuxInstalled) {
                                SessionChipButton(
                                    label = "Rodar no Termux",
                                    icon = Icons.Default.Link,
                                    accent = NovaColors.Emerald
                                ) {
                                    val sent = TermuxX11Bridge.sendRunCommandToTermux(this@GameSessionActivity, scriptFile)
                                    if (!sent) TermuxX11Bridge.openTermuxApp(this@GameSessionActivity)
                                    TermuxX11Bridge.copyToClipboard(this@GameSessionActivity, "NovaHub Launch", launchCmd)
                                    pairingNote = if (sent) "Comando enviado ao Termux!" else "Termux aberto! Cole o comando copiado."
                                }
                            }

                            SessionChipButton(
                                label = "Copiar Cmd",
                                icon = Icons.Default.ContentCopy,
                                accent = NovaColors.Violet
                            ) {
                                TermuxX11Bridge.copyToClipboard(this@GameSessionActivity, "NovaHub Launch", launchCmd)
                                pairingNote = "Comando copiado: $launchCmd"
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = if (showLog) "Ocultar script" else "Ver script gerado",
                                color = NovaColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { showLog = !showLog }
                            )
                            Text(
                                text = "Entrada: $lastButton",
                                color = NovaColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Virtual Gamepad Overlay
                    if (controlsVisible) {
                        VirtualControlsOverlay(
                            items = layout,
                            opacity = opacity,
                            editMode = false,
                            onButtonTrigger = { label ->
                                lastButton = label
                                ControllerManager.triggerRumbleTest(this@GameSessionActivity, 18L)
                            }
                        )
                    }

                    // Floating Live Telemetry HUD
                    if (hudEnabled) {
                        FloatingHudOverlay(
                            telemetry = telemetry,
                            engineBadge = "$translator • X11${pairStatus.display}",
                            controlsVisible = controlsVisible,
                            controlsOpacity = opacity,
                            fpsLimit = fpsLimit,
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onOpacityChange = {
                                opacity = it
                                ControllerManager.saveOpacity(this@GameSessionActivity, it)
                            },
                            onCycleFpsLimit = {
                                fpsLimit = when (fpsLimit) {
                                    30 -> 45
                                    45 -> 60
                                    60 -> 90
                                    90 -> 120
                                    else -> 30
                                }
                            },
                            onExitSession = { finish() },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 14.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        (application as NovaHubApp).performanceMonitor.stopFrameSampling()
        super.onDestroy()
    }
}

@Composable
private fun SessionChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
