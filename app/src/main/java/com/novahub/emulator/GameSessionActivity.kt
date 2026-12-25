package com.novahub.emulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.core.NativeRuntimeManager
import com.novahub.emulator.ui.theme.NovaColors
import com.novahub.emulator.ui.theme.NovaHubTheme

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
  val title = intent.getStringExtra(EXTRA_TITLE) ?: "Sessão Windows"
  val executable = intent.getStringExtra(EXTRA_EXE_PATH).orEmpty()
  val readiness = NativeRuntimeManager(this).inspect()
  setContent {
   NovaHubTheme {
    Surface(Modifier.fillMaxSize(), color = NovaColors.Obsidian) {
     Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
      Icon(Icons.Default.Info, null, tint = NovaColors.Cyan, modifier = Modifier.size(44.dp))
      Spacer(Modifier.height(16.dp))
      Text(title, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(8.dp))
      Text(if (readiness.canLaunchWindowsGames) "Runtimes detectados. O backend de inicialização ainda precisa ser integrado à sessão Android." else "Faltam componentes nativos para executar este jogo diretamente no NovaHub.", color = NovaColors.TextSecondary, fontSize = 13.sp)
      Spacer(Modifier.height(12.dp))
      Text("Executável: " + executable.substringAfterLast("/"), color = NovaColors.TextSecondary, fontSize = 11.sp)
      readiness.missing.forEach { Text("• " + it, color = NovaColors.Amber, fontSize = 11.sp) }
      Spacer(Modifier.height(24.dp))
      Button(onClick = { finish() }) { Icon(Icons.Default.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Voltar") }
     }
    }
   }
  }
 }
}