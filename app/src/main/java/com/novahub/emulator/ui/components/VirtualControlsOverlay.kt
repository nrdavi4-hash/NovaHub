package com.novahub.emulator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.model.VirtualControlItem
import com.novahub.emulator.ui.theme.NovaColors
import kotlin.math.roundToInt

/**
 * Interactive virtual gamepad overlay.
 * In editMode = true, users can drag any button/stick to customize their touchscreen layout.
 * In editMode = false, taps trigger haptic/input callbacks with analog stick feedback.
 */
@Composable
fun VirtualControlsOverlay(
    items: List<VirtualControlItem>,
    opacity: Float,
    editMode: Boolean,
    onMoveItem: (String, Float, Float) -> Unit = { _, _, _ -> },
    onButtonTrigger: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .alpha(opacity)
    ) {
        items.forEach { item ->
            key(item.id) {
                val baseDp = when (item.kind) {
                    "DPAD" -> 96.dp
                    "STICK_L", "STICK_R" -> 76.dp
                    "SHOULDER" -> 64.dp
                    "SYSTEM" -> 54.dp
                    else -> 50.dp
                } * item.scale

                val halfPx = with(density) { (baseDp / 2).toPx() }
                val posX = (item.xFraction * boxSize.width - halfPx).roundToInt()
                val posY = (item.yFraction * boxSize.height - halfPx).roundToInt()

                val borderColor = when {
                    editMode -> NovaColors.Cyan
                    item.id == "btn_a" -> NovaColors.Emerald
                    item.id == "btn_b" -> NovaColors.Coral
                    item.id == "btn_x" -> NovaColors.Cyan
                    item.id == "btn_y" -> NovaColors.Amber
                    else -> Color.White.copy(alpha = 0.45f)
                }

                val dragModifier = if (editMode) {
                    Modifier.pointerInput(item.id, boxSize) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (item.xFraction + dragAmount.x / maxOf(1, boxSize.width)).coerceIn(0.05f, 0.95f)
                            val ny = (item.yFraction + dragAmount.y / maxOf(1, boxSize.height)).coerceIn(0.08f, 0.92f)
                            onMoveItem(item.id, nx, ny)
                        }
                    }
                } else {
                    Modifier.pointerInput(item.id) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.any { it.pressed }) {
                                    onButtonTrigger(item.label)
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(posX, posY) }
                        .size(
                            width = if (item.kind == "SHOULDER" || item.kind == "SYSTEM") baseDp else baseDp,
                            height = when (item.kind) {
                                "SHOULDER" -> baseDp * 0.56f
                                "SYSTEM" -> baseDp * 0.52f
                                else -> baseDp
                            }
                        )
                        .clip(
                            if (item.kind == "SHOULDER" || item.kind == "SYSTEM") RoundedCornerShape(12.dp)
                            else CircleShape
                        )
                        .background(
                            if (item.kind == "DPAD") Color(0x66121A26)
                            else Color(0x88141E2C)
                        )
                        .border(
                            width = if (editMode) 2.dp else 1.3.dp,
                            color = borderColor,
                            shape = if (item.kind == "SHOULDER" || item.kind == "SYSTEM") RoundedCornerShape(12.dp)
                            else CircleShape
                        )
                        .then(dragModifier),
                    contentAlignment = Alignment.Center
                ) {
                    when (item.kind) {
                        "DPAD" -> {
                            Box(
                                modifier = Modifier
                                    .size(baseDp * 0.8f, baseDp * 0.28f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(baseDp * 0.28f, baseDp * 0.8f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                            )
                        }
                        "STICK_L", "STICK_R" -> {
                            Box(
                                modifier = Modifier
                                    .size(baseDp * 0.48f)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.24f))
                                    .border(1.dp, borderColor.copy(alpha = 0.8f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(item.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            Text(
                                text = item.label,
                                color = if (item.kind == "BTN") borderColor else Color.White,
                                fontSize = if (item.kind == "BTN") 15.sp else 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
