package com.novahub.emulator

import android.content.Intent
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
import androidx.compose.material.icons.filled.OpenInNew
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.novahub.emulator.core.ControllerManager
import com.novahub.emulator.core.LaunchCommandBuilder
import com.novahub.emulator.ui.components.FloatingHudOverlay
import com.novahub.emulator.ui.components.VirtualControlsOverlay
import com.novahub.emulator.ui.theme.NovaColors
import com.novahub.emulator.ui.theme.NovaHubTheme
import kotlinx.coroutines.delay
import java.io.File

/**
 * Fullscreen landscape game session host.
 * Generates the real Wine/Box64/FEX launch script inside the container, attempts native launch
 * or Termux:X11 handoff when installed, and renders the live Floating HUD + Virtual Gamepad overlay.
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

        val game = app.libraryRepository.loadGames().firstOrNull { it.id == gameId }
        val container = app.containerManager.listContainers().firstOrNull { it.id == game?.config?.containerId }
            ?: app.containerManager.listContainers().firstOrNull()
        val prefixPath = container?.prefixPath ?: File(filesDir, "containers/default").absolutePath
        val runtimeRoot = File(filesDir, "runtime")

        val launchScript = if (game != null) {
            val spec = LaunchCommandBuilder.build(game, prefixPath, runtimeRoot)
            File(prefixPath, "launch_${game.id}.sh").apply {
                writeText(spec.shellScript)
                setExecutable(true, false)
            }
            spec.shellScript
        } else {
            "# Nenhum executável vinculado."
        }

        val engineReady = app.componentManager.isEngineReadyForNativeExecution()
        val termuxX11Installed = packageManager.getLaunchIntentForPackage("com.termux.x11") != null

        app.performanceMonitor.startFrameSampling()

        setContent {
            NovaHubTheme {
                var telemetry by remember { mutableStateOf(app.performanceMonitor.sampleSystemNow()) }
                var controlsVisible by remember { mutableStateOf(initialControls) }
                var opacity by remember { mutableFloatStateOf(ControllerManager.loadOpacity(this)) }
                var fpsLimit by remember { mutableIntStateOf(initialFpsLimit) }
                var lastButton by remember { mutableStateOf("Aguardando entrada...") }
                var showLog by remember { mutableStateOf(!engineReady) }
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
                    // Center session viewport / status console
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .widthIn(max = 520.dp)
                            .padding(20.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xCC0D131D))
                            .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, tint = NovaColors.Cyan, modifier = Modifier.size(20.dp))
                            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        }
                        Text(
                            "$translator • ${wrapper.substringBefore(' ')} • $resolution @ ${fpsLimit} FPS",
                            color = NovaColors.Cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (engineReady) "Engine nativo detectado! Script launch.sh salvo no container."
                            else "Modo Prévia / Sessão: importe Wine/Proton + Box64/FEX na aba Engine para execução direta do .exe.",
                            color = if (engineReady) NovaColors.Emerald else NovaColors.Amber,
                            fontSize = 11.sp
                        )

                        if (showLog) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 128.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF05070B))
                                    .border(1.dp, NovaColors.Border, RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = launchScript.lines().take(9).joinToString("\n"),
                                    color = NovaColors.Emerald,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    lineHeight = 13.sp
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NovaColors.SurfaceHigh)
                                    .border(1.dp, NovaColors.Border, RoundedCornerShape(10.dp))
                                    .clickable { showLog = !showLog }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    if (showLog) "Ocultar Script" else "Ver Script",
                                    color = NovaColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (termuxX11Installed) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NovaColors.Cyan.copy(alpha = 0.16f))
                                        .border(1.dp, NovaColors.Cyan, RoundedCornerShape(10.dp))
                                        .clickable {
                                            packageManager.getLaunchIntentForPackage("com.termux.x11")?.let {
                                                startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = NovaColors.Cyan, modifier = Modifier.size(13.dp))
                                    Text("Abrir Termux:X11", color = NovaColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text(
                            "Entrada: $lastButton",
                            color = NovaColors.TextMuted,
                            fontSize = 10.sp
                        )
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
                            engineBadge = "$translator • ${wrapper.substringBefore(' ')}",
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
