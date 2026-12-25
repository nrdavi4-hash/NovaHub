package com.novahub.emulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.core.ControllerManager
import com.novahub.emulator.model.ConnectedController
import com.novahub.emulator.model.VirtualControlItem
import com.novahub.emulator.ui.components.*
import com.novahub.emulator.ui.theme.NovaColors

@Composable
fun ControlsScreen() {
    val context = LocalContext.current
    var controllers by remember { mutableStateOf(ControllerManager.listConnectedControllers()) }
    var layout by remember { mutableStateOf(ControllerManager.loadLayout(context)) }
    var opacity by remember { mutableFloatStateOf(ControllerManager.loadOpacity(context)) }
    var editMode by remember { mutableStateOf(true) }
    var lastPressed by remember { mutableStateOf("Arraste os botões para personalizar") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Obsidian),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Controles & Gamepad", color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(
                "Editor de layout virtual na tela e diagnóstico de controles Bluetooth/USB",
                color = NovaColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        // Virtual Layout Interactive Editor
        item {
            NovaCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Editor de Controle Virtual", color = NovaColors.Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(lastPressed, color = NovaColors.TextMuted, fontSize = 11.sp)
                        }
                        StatusBadge(
                            if (editMode) "MODO EDIÇÃO" else "TESTE",
                            if (editMode) NovaColors.Amber else NovaColors.Emerald
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF070A0F))
                            .border(1.dp, NovaColors.BorderStrong, RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            text = "ÁREA DE JOGO 16:9",
                            color = NovaColors.TextMuted.copy(alpha = 0.25f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        VirtualControlsOverlay(
                            items = layout,
                            opacity = opacity,
                            editMode = editMode,
                            onMoveItem = { id, nx, ny ->
                                layout = layout.map {
                                    if (it.id == id) it.copy(xFraction = nx, yFraction = ny) else it
                                }
                            },
                            onButtonTrigger = { label ->
                                lastPressed = "Botão pressionado: $label"
                            }
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacidade", color = NovaColors.TextSecondary, fontSize = 12.sp)
                            Text("${(opacity * 100).toInt()}%", color = NovaColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = opacity,
                            onValueChange = {
                                opacity = it
                                ControllerManager.saveOpacity(context, it)
                            },
                            valueRange = 0.25f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = NovaColors.Cyan,
                                activeTrackColor = NovaColors.Cyan
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CtrlButton(
                            label = if (editMode) "Testar" else "Editar",
                            color = NovaColors.Amber,
                            modifier = Modifier.weight(1f)
                        ) { editMode = !editMode }
                        CtrlButton(
                            label = "Resetar",
                            color = NovaColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        ) {
                            layout = ControllerManager.defaultLayout()
                            ControllerManager.saveLayout(context, layout)
                            lastPressed = "Layout padrão restaurado"
                        }
                        CtrlButton(
                            label = "Salvar",
                            color = NovaColors.Emerald,
                            modifier = Modifier.weight(1f)
                        ) {
                            ControllerManager.saveLayout(context, layout)
                            lastPressed = "Layout salvo para todas as sessões!"
                        }
                    }
                }
            }
        }

        // Physical Gamepad Diagnostics
        item {
            SectionHeader(
                title = "Controles Conectados (USB / BT)",
                subtitle = "Compatível com Xbox, DualSense, GameSir e genéricos",
                actionText = "Atualizar",
                onAction = { controllers = ControllerManager.listConnectedControllers() }
            )
            Spacer(Modifier.height(8.dp))

            if (controllers.isEmpty()) {
                NovaCard(contentPadding = PaddingValues(16.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Gamepad, contentDescription = null, tint = NovaColors.TextMuted, modifier = Modifier.size(34.dp))
                        Text("Nenhum controle físico detectado", color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "Conecte um controle GameSir, Xbox ou PlayStation via Bluetooth/USB-C e toque em Atualizar.",
                            color = NovaColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        CtrlButton("Testar Vibração do Celular", NovaColors.Cyan) {
                            ControllerManager.triggerRumbleTest(context)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    controllers.forEach { ctrl ->
                        ControllerCard(ctrl) {
                            ControllerManager.triggerRumbleTest(context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControllerCard(ctrl: ConnectedController, onTestRumble: () -> Unit) {
    NovaCard(contentPadding = PaddingValues(13.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(ctrl.name, color = NovaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "VID: ${ctrl.vendorId.toString(16).uppercase()} • PID: ${ctrl.productId.toString(16).uppercase()} • ${if (ctrl.isGamepad) "Gamepad" else "Joystick"}",
                    color = NovaColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            CtrlButton("Rumble", NovaColors.Emerald, onClick = onTestRumble)
        }
    }
}

@Composable
private fun CtrlButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
