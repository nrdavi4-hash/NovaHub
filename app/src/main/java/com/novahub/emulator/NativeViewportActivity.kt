package com.novahub.emulator

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.novahub.emulator.core.NativeEngine
import com.novahub.emulator.core.NativeGameSurfaceView
import com.novahub.emulator.ui.theme.NovaHubTheme

/**
 * Diagnostic screen proving that NovaHub owns an Android Surface/ANativeWindow.
 * It does not start Wine, Box64, FEX or a Windows executable.
 */
class NativeViewportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            NovaHubTheme {
                var rendererStatus by remember { mutableStateOf("Criando superfície nativa...") }
                val engineStatus = remember { NativeEngine.status() }

                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF05080E))) {
                    AndroidView(
                        factory = { context ->
                            NativeGameSurfaceView(context) { rendererStatus = it }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                            .widthIn(max = 560.dp),
                        color = Color(0xE6111824),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "NOVAHUB • NATIVE VIEWPORT",
                                color = Color(0xFF42E8F5),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(rendererStatus, color = Color.White, fontSize = 13.sp)
                            Text(
                                "Core: ${engineStatus.name} • PE inspector: ${if (engineStatus.peInspector) "OK" else "indisponível"}",
                                color = Color(0xFFB8C4D5),
                                fontSize = 11.sp
                            )
                            Text(
                                "Teste de janela Android. Wine/Box64/FEX ainda não estão integrados para executar jogos.",
                                color = Color(0xFFFFC46B),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
