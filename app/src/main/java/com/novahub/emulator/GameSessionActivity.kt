package com.novahub.emulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.novahub.emulator.core.NativeRuntimeManager
import com.novahub.emulator.ui.components.GameRenderSurface
import com.novahub.emulator.ui.theme.NovaColors
import com.novahub.emulator.ui.theme.NovaHubTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    private var launching by mutableStateOf(false)
    private var launchStatus by mutableStateOf("Pronto para iniciar. O NovaHub verificará os componentes automaticamente.")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Sessão Windows"
        val executable = intent.getStringExtra(EXTRA_EXE_PATH).orEmpty()

        setContent {
            NovaHubTheme {
                Surface(Modifier.fillMaxSize(), color = NovaColors.Obsidian) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.PlayArrow, null, tint = NovaColors.Cyan, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(16.dp))
                        Text(title, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        GameRenderSurface(Modifier.fillMaxWidth().height(230.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Superfície gráfica OpenGL ES ativa", color = NovaColors.Cyan, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            executable.substringAfterLast("/"),
                            color = NovaColors.TextSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            launchStatus,
                            color = if (launchStatus.startsWith("Falha")) NovaColors.Amber else NovaColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            enabled = !launching && executable.isNotBlank(),
                            onClick = { launch(executable) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (launching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NovaColors.Cyan
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("INICIANDO...")
                            } else {
                                Icon(Icons.Default.PlayArrow, null)
                                Spacer(Modifier.width(8.dp))
                                Text("JOGAR AGORA")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.ArrowBack, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Voltar")
                        }
                    }
                }
            }
        }
    }

    private fun launch(executable: String) {
        if (launching) return
        launching = true
        launchStatus = "Preparando o runtime e iniciando o processo..."
        lifecycleScope.launch {
            try {
                val process = withContext(Dispatchers.IO) {
                    NativeRuntimeManager(this@GameSessionActivity).startWindowsGame(executable)
                }
                val exitCode = withContext(Dispatchers.IO) { process.waitFor() }
                launchStatus = if (exitCode == 0) {
                    "O processo do jogo foi encerrado."
                } else {
                    "Falha ao iniciar: runtime ou ponte gráfica ainda não está pronto. Consulte files/logs/windows-game-*.log."
                }
            } catch (error: Exception) {
                launchStatus = "Falha ao iniciar: ${error.message ?: "erro desconhecido"}"
            } finally {
                launching = false
            }
        }
    }
}
