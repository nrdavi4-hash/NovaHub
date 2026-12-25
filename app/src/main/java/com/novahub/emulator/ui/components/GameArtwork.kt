package com.novahub.emulator.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novahub.emulator.core.RemoteImageCache
import com.novahub.emulator.model.GameEntry

/**
 * Displays the game's Steam cover image when online/cached, with an immediate
 * stylized geometric gradient fallback so cards always look sharp offline too.
 */
@Composable
fun GameArtwork(
    game: GameEntry,
    modifier: Modifier = Modifier,
    showInitials: Boolean = true
) {
    val context = LocalContext.current
    var bitmap by remember(game.coverUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(game.coverUrl) {
        val url = game.coverUrl
        if (!url.isNullOrBlank()) {
            bitmap = RemoteImageCache.load(context, url)
        }
    }

    val c1 = Color(game.accentHex)
    val c2 = Color(game.secondaryHex)

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(c1.copy(alpha = 0.48f), Color(0xFF0E1420), c2.copy(alpha = 0.65f))
            )
        )
    ) {
        // Stylized abstract gaming canvas behind cover
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = c1.copy(alpha = 0.25f),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.2f, size.height * 0.25f)
            )
            drawCircle(
                color = c2.copy(alpha = 0.28f),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.85f, size.height * 0.8f)
            )
            val step = size.width / 8f
            for (i in 1..7) {
                drawLine(
                    color = Color.White.copy(alpha = 0.04f),
                    start = Offset(i * step, 0f),
                    end = Offset(i * step - size.height * 0.3f, size.height),
                    strokeWidth = 1.5f
                )
            }
        }

        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = game.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (showInitials) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val initials = game.title.split(' ')
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                Text(
                    text = initials,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = game.platform.label,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom vignette gradient for readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1.0f to Color(0xCC090C11)
                        )
                    )
                )
        )
    }
}
