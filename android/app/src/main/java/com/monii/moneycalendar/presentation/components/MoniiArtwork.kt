package com.monii.moneycalendar.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette

/**
 * Exact Compose port of TallyIcon from MoniiArtwork.tsx
 */
@Composable
fun TallyIcon(modifier: Modifier = Modifier.size(34.dp)) {
    val palette = currentMoniiPalette()
    Canvas(modifier = modifier) {
        val sx = size.width / 64f
        val sy = size.height / 64f
        val u = minOf(sx, sy)

        // App icon squircle gradient
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(palette.iconTopStart, palette.iconTopEnd),
                start = Offset.Zero,
                end = Offset(64f * sx, 64f * sy)
            ),
            size = size,
            cornerRadius = CornerRadius(16f * u, 16f * u)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(1f * sx, 1f * sy),
            size = Size(62f * sx, 62f * sy),
            cornerRadius = CornerRadius(15f * u, 15f * u),
            style = Stroke(width = 1.5f * u)
        )
        // Top calendar pegs
        drawRoundRect(
            color = palette.iconPeg,
            topLeft = Offset(21f * sx, 13f * sy),
            size = Size(4.5f * sx, 9f * sy),
            cornerRadius = CornerRadius(2.25f * u, 2.25f * u)
        )
        drawRoundRect(
            color = palette.iconPeg,
            topLeft = Offset(38.5f * sx, 13f * sy),
            size = Size(4.5f * sx, 9f * sy),
            cornerRadius = CornerRadius(2.25f * u, 2.25f * u)
        )
        // Calendar frame
        drawRoundRect(
            color = Color.White.copy(alpha = 0.11f),
            topLeft = Offset(14f * sx, 18f * sy),
            size = Size(36f * sx, 32f * sy),
            cornerRadius = CornerRadius(9f * u, 9f * u)
        )
        drawRoundRect(
            color = Color(0xFFFDF8FA),
            topLeft = Offset(14f * sx, 18f * sy),
            size = Size(36f * sx, 32f * sy),
            cornerRadius = CornerRadius(9f * u, 9f * u),
            style = Stroke(width = 3.2f * u)
        )
        // 3 rising tally bars
        drawRoundRect(
            color = palette.iconPeg,
            topLeft = Offset(22f * sx, 30f * sy),
            size = Size(3.8f * sx, 12f * sy),
            cornerRadius = CornerRadius(1.9f * u, 1.9f * u)
        )
        drawRoundRect(
            color = palette.iconBarAccent,
            topLeft = Offset(29.5f * sx, 27f * sy),
            size = Size(3.8f * sx, 15f * sy),
            cornerRadius = CornerRadius(1.9f * u, 1.9f * u)
        )
        drawRoundRect(
            color = palette.iconBarAccent,
            topLeft = Offset(37f * sx, 25f * sy),
            size = Size(3.8f * sx, 17f * sy),
            cornerRadius = CornerRadius(1.9f * u, 1.9f * u)
        )
        // Gold slash
        drawLine(
            color = Color(0xFFF6D16C),
            start = Offset(19.5f * sx, 39.5f * sy),
            end = Offset(44.5f * sx, 29f * sy),
            strokeWidth = 3f * u,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Exact Compose port of MoniiLogo from MoniiArtwork.tsx
 */
@Composable
fun MoniiLogo(isDarkTheme: Boolean, modifier: Modifier = Modifier) {
    val palette = currentMoniiPalette()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TallyIcon(modifier = Modifier.size(34.dp))
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Text(
                text = "Tally",
                fontSize = 20.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
                color = palette.headerTitle,
                maxLines = 1
            )
            Text(
                text = "Money Calendar",
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = palette.headerSubtitle,
                maxLines = 1
            )
        }
    }
}

/**
 * Exact Compose port of MoniiMascot (cute cream sprout-head mascot hugging mini calendar + gold coin).
 */
@Composable
fun MoniiMascot(modifier: Modifier = Modifier) {
    val palette = currentMoniiPalette()
    Canvas(modifier = modifier) {
        val sx = size.width / 156f
        val sy = size.height / 150f
        val u = minOf(sx, sy)

        // Sparkle star
        val star = Path().apply {
            moveTo(18f * sx, 35f * sy)
            lineTo(20.5f * sx, 42.5f * sy)
            lineTo(28f * sx, 45f * sy)
            lineTo(20.5f * sx, 47.5f * sy)
            lineTo(18f * sx, 55f * sy)
            lineTo(15.5f * sx, 47.5f * sy)
            lineTo(8f * sx, 45f * sy)
            lineTo(15.5f * sx, 42.5f * sy)
            close()
        }
        drawPath(star, color = Color(0xFFF4D37C))
        drawCircle(color = Color(0xFFE8F3E8).copy(alpha = 0.7f), radius = 2.2f * u, center = Offset(29f * sx, 27f * sy))

        // Sprout leaves
        val leftLeaf = Path().apply {
            moveTo(78f * sx, 36f * sy)
            cubicTo(78f * sx, 23f * sy, 61f * sx, 11f * sy, 49f * sx, 16f * sy)
            cubicTo(48f * sx, 28f * sy, 63f * sx, 36f * sy, 78f * sx, 36f * sy)
            close()
        }
        drawPath(leftLeaf, color = Color(0xFF7EB57F))

        val rightLeaf = Path().apply {
            moveTo(78f * sx, 36f * sy)
            cubicTo(78f * sx, 20f * sy, 96f * sx, 7f * sy, 110f * sx, 13f * sy)
            cubicTo(109f * sx, 27f * sy, 94f * sx, 36f * sy, 78f * sx, 36f * sy)
            close()
        }
        drawPath(rightLeaf, color = Color(0xFF5F9A66))
        drawLine(
            color = Color(0xFF4D7F54),
            start = Offset(78f * sx, 39f * sy),
            end = Offset(79f * sx, 25f * sy),
            strokeWidth = 3f * u,
            cap = StrokeCap.Round
        )

        // Head
        drawOval(
            color = Color(0xFFFCF6EA),
            topLeft = Offset(40f * sx, 34f * sy),
            size = Size(74f * sx, 66f * sy)
        )
        drawOval(
            color = Color(0xFFF6EBD8).copy(alpha = 0.45f),
            topLeft = Offset(43f * sx, 42f * sy),
            size = Size(68f * sx, 56f * sy)
        )

        // Little hands
        rotate(-14f, pivot = Offset(38f * sx, 75f * sy)) {
            drawOval(color = Color(0xFFFCF6EA), topLeft = Offset(29f * sx, 63f * sy), size = Size(18f * sx, 24f * sy))
        }
        rotate(14f, pivot = Offset(116f * sx, 72f * sy)) {
            drawOval(color = Color(0xFFFCF6EA), topLeft = Offset(106.5f * sx, 59f * sy), size = Size(19f * sx, 26f * sy))
        }

        // Left eye
        drawOval(color = Color(0xFF2A3A32), topLeft = Offset(60.6f * sx, 60.8f * sy), size = Size(6.8f * sx, 8.4f * sy))
        drawCircle(color = Color.White, radius = 1.2f * u, center = Offset(63f * sx, 63.3f * sy))

        // Right wink arc
        val wink = Path().apply {
            moveTo(84f * sx, 65f * sy)
            quadraticTo(89f * sx, 60f * sy, 94f * sx, 65f * sy)
        }
        drawPath(wink, color = Color(0xFF2A3A32), style = Stroke(width = 3f * u, cap = StrokeCap.Round))

        // Smile
        val smile = Path().apply {
            moveTo(71f * sx, 70f * sy)
            quadraticTo(77f * sx, 76f * sy, 83f * sx, 70f * sy)
        }
        drawPath(smile, color = Color(0xFF2A3A32), style = Stroke(width = 2.8f * u, cap = StrokeCap.Round))

        // Rosy cheeks
        drawOval(color = Color(0xFFF2B8B0).copy(alpha = 0.7f), topLeft = Offset(51.5f * sx, 68.4f * sy), size = Size(9f * sx, 5.2f * sy))
        drawOval(color = Color(0xFFF2B8B0).copy(alpha = 0.7f), topLeft = Offset(93.5f * sx, 68.4f * sy), size = Size(9f * sx, 5.2f * sy))

        // Mini calendar body
        val calBodyColor = if (palette.isPink) Color(0xFFFCF9FA) else Color(0xFFF9FBF8)
        val calHeaderColor = if (palette.isPink) Color(0xFF7B4B5A) else Color(0xFF527B60)
        val calRingColor = if (palette.isPink) Color(0xFFE8D5DC) else Color(0xFFD5E3D4)
        drawRoundRect(color = calBodyColor, topLeft = Offset(27f * sx, 83f * sy), size = Size(96f * sx, 58f * sy), cornerRadius = CornerRadius(14f * u, 14f * u))
        drawRoundRect(color = calHeaderColor, topLeft = Offset(27f * sx, 83f * sy), size = Size(96f * sx, 19f * sy), cornerRadius = CornerRadius(9f * u, 9f * u))
        drawRect(color = calHeaderColor, topLeft = Offset(27f * sx, 94f * sy), size = Size(96f * sx, 8f * sy))

        // Binding rings
        listOf(44f, 72f, 99f).forEach { rx ->
            drawRoundRect(color = calRingColor, topLeft = Offset(rx * sx, 77f * sy), size = Size(8f * sx, 14f * sy), cornerRadius = CornerRadius(4f * u, 4f * u))
        }

        // Date squares
        listOf(38f, 57f, 76f, 95f).forEachIndexed { idx, rx ->
            drawRoundRect(
                color = if (idx == 3) Color(0xFFDCE8DF) else Color(0xFFE1EAE1),
                topLeft = Offset(rx * sx, 109f * sy),
                size = Size(13f * sx, 10f * sy),
                cornerRadius = CornerRadius(3f * u, 3f * u)
            )
            drawRoundRect(
                color = if (idx == 2) Color(0xFFFFE6E2) else Color(0xFFE1EAE1),
                topLeft = Offset(rx * sx, 124f * sy),
                size = Size(13f * sx, 10f * sy),
                cornerRadius = CornerRadius(3f * u, 3f * u)
            )
        }
        // Little heart on highlight square
        val heart = Path().apply {
            moveTo(82.5f * sx, 132.2f * sy)
            cubicTo(82.5f * sx, 132.2f * sy, 78.6f * sx, 129.6f * sy, 78.6f * sx, 127.6f * sy)
            cubicTo(78.6f * sx, 126.4f * sy, 79.6f * sx, 125.6f * sy, 80.7f * sx, 125.6f * sy)
            cubicTo(81.5f * sx, 125.6f * sy, 82.1f * sx, 126f * sy, 82.5f * sx, 126.7f * sy)
            cubicTo(82.9f * sx, 126f * sy, 83.5f * sx, 125.6f * sy, 84.3f * sx, 125.6f * sy)
            cubicTo(85.4f * sx, 125.6f * sy, 86.4f * sx, 126.4f * sy, 86.4f * sx, 127.6f * sy)
            cubicTo(86.4f * sx, 129.6f * sy, 82.5f * sx, 132.2f * sy, 82.5f * sx, 132.2f * sy)
            close()
        }
        drawPath(heart, color = Color(0xFFE97E73))

        // Gold coin
        drawCircle(color = Color(0xFFEBB44A), radius = 21f * u, center = Offset(122f * sx, 121f * sy))
        drawCircle(color = Color(0xFFF8D674), radius = 16.5f * u, center = Offset(122f * sx, 121f * sy))
        drawCircle(color = Color(0xFFD99B2D), radius = 16.5f * u, center = Offset(122f * sx, 121f * sy), style = Stroke(width = 2f * u))

        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#B97B16")
            textSize = 22f * u
            isFakeBoldText = true
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
        drawContext.canvas.nativeCanvas.drawText("$", 122f * sx, 128.5f * sy, paint)
    }
}

val MEAL_PHOTO_PRESETS = listOf(
    "kimbap" to "Kimbap",
    "noodle" to "Mì cay",
    "pho" to "Phở bò",
    "comtam" to "Cơm tấm",
    "bento" to "Bento"
)

/**
 * Renders either a real user photo URI or one of the 5 preset appetizing illustrations
 * matching MoniiArtwork.tsx exactly.
 */
@Composable
fun MealPhotoArtwork(
    photoUri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxDecodePx: Int = 360
) {
    if (photoUri != null && !photoUri.startsWith("preset:")) {
        val context = LocalContext.current
        val request = ImageRequest.Builder(context)
            .data(photoUri)
            .size(maxDecodePx)
            .crossfade(true)
            .build()
        Image(
            painter = rememberAsyncImagePainter(model = request),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    val preset = photoUri?.removePrefix("preset:") ?: "bento"
    Canvas(modifier = modifier.background(Color(0xFFCFD3CF))) {
        val sx = size.width / 100f
        val sy = size.height / 100f
        val u = minOf(sx, sy)

        when (preset) {
            "kimbap" -> {
                drawRect(Color(0xFFB8C3B8))
                drawCircle(Color(0xFFF4F6F3), radius = 42f * u, center = Offset(50f * sx, 52f * sy))
                drawCircle(Color(0xFFD8DFD8), radius = 42f * u, center = Offset(50f * sx, 52f * sy), style = Stroke(3f * u))
                listOf(35f to 39f, 63f to 39f, 35f to 65f, 63f to 65f, 49f to 52f).forEach { (cx, cy) ->
                    drawCircle(Color(0xFF232B26), 13.5f * u, Offset(cx * sx, cy * sy))
                    drawCircle(Color(0xFFFAF7EE), 10.5f * u, Offset(cx * sx, cy * sy))
                    drawCircle(Color(0xFFE39D46), 3f * u, Offset((cx - 3f) * sx, (cy - 2f) * sy))
                    drawCircle(Color(0xFF4D9B5E), 2.8f * u, Offset((cx + 3f) * sx, (cy - 2f) * sy))
                    drawCircle(Color(0xFFDE634A), 3.2f * u, Offset(cx * sx, (cy + 3f) * sy))
                }
            }
            "noodle" -> {
                drawRect(Color(0xFF636B70))
                drawCircle(Color(0xFF2D3338), 33f * u, Offset(42f * sx, 50f * sy))
                drawCircle(Color(0xFFC9642D), 29f * u, Offset(42f * sx, 50f * sy))
                val noodle1 = Path().apply {
                    moveTo(22f * sx, 48f * sy)
                    quadraticTo(38f * sx, 30f * sy, 58f * sx, 46f * sy)
                    quadraticTo(40f * sx, 62f * sy, 24f * sx, 55f * sy)
                }
                drawPath(noodle1, Color(0xFFF4D58D), style = Stroke(4.5f * u, cap = StrokeCap.Round))
                val noodle2 = Path().apply {
                    moveTo(26f * sx, 42f * sy)
                    quadraticTo(42f * sx, 54f * sy, 60f * sx, 39f * sy)
                }
                drawPath(noodle2, Color(0xFFF6DE9D), style = Stroke(3.5f * u, cap = StrokeCap.Round))
                drawCircle(Color(0xFFFAF7EE), 6f * u, Offset(36f * sx, 40f * sy))
                drawCircle(Color(0xFFE7A132), 3.2f * u, Offset(36f * sx, 40f * sy))
                drawCircle(Color(0xFF5A9A52), 3.5f * u, Offset(52f * sx, 54f * sy))
                drawCircle(Color(0xFF427A3C), 2.8f * u, Offset(48f * sx, 58f * sy))
                drawCircle(Color(0xFF3D4648), 16f * u, Offset(82f * sx, 64f * sy))
                drawCircle(Color(0xFFC59D2C), 13f * u, Offset(82f * sx, 64f * sy))
                drawRoundRect(Color(0xFFFFF3C4).copy(alpha = 0.7f), Offset(76f * sx, 57f * sy), Size(6f * sx, 6f * sy), CornerRadius(1.5f * u, 1.5f * u))
                drawRoundRect(Color(0xFFFFF3C4).copy(alpha = 0.6f), Offset(83f * sx, 63f * sy), Size(5f * sx, 5f * sy), CornerRadius(1.2f * u, 1.2f * u))
            }
            "pho" -> {
                drawRect(Color(0xFFB6ADA3))
                drawCircle(Color(0xFFF2F0EB), 40f * u, Offset(50f * sx, 52f * sy))
                drawCircle(Color(0xFFCCC5BC), 40f * u, Offset(50f * sx, 52f * sy), style = Stroke(3f * u))
                drawCircle(Color(0xFFD4AC72), 34f * u, Offset(50f * sx, 52f * sy))
                val n1 = Path().apply { moveTo(26f * sx, 48f * sy); quadraticTo(48f * sx, 34f * sy, 72f * sx, 52f * sy) }
                val n2 = Path().apply { moveTo(28f * sx, 58f * sy); quadraticTo(50f * sx, 42f * sy, 70f * sx, 60f * sy) }
                drawPath(n1, Color(0xFFFCF8EE), style = Stroke(5f * u, cap = StrokeCap.Round))
                drawPath(n2, Color(0xFFF8F2E2), style = Stroke(4.5f * u, cap = StrokeCap.Round))
                rotate(-20f, Offset(38f * sx, 42f * sy)) {
                    drawOval(Color(0xFF9E6248), Offset(28f * sx, 36f * sy), Size(20f * sx, 12f * sy))
                }
                rotate(24f, Offset(62f * sx, 45f * sy)) {
                    drawOval(Color(0xFF8B5138), Offset(53f * sx, 39.5f * sy), Size(18f * sx, 11f * sy))
                }
                drawCircle(Color(0xFF468A47), 3f * u, Offset(48f * sx, 50f * sy))
                drawCircle(Color(0xFF5CA358), 2.6f * u, Offset(53f * sx, 56f * sy))
                drawCircle(Color(0xFF468A47), 2.6f * u, Offset(42f * sx, 60f * sy))
                drawCircle(Color(0xFFDC4C3E), 5f * u, Offset(63f * sx, 63f * sy))
            }
            "comtam" -> {
                drawRect(Color(0xFFC9D0C6))
                drawCircle(Color.White, 42f * u, Offset(50f * sx, 52f * sy))
                drawCircle(Color(0xFFDFE5DC), 42f * u, Offset(50f * sx, 52f * sy), style = Stroke(2.5f * u))
                drawCircle(Color(0xFFFAF8F0), 19f * u, Offset(38f * sx, 56f * sy))
                rotate(-15f, Offset(63f * sx, 43f * sy)) {
                    drawOval(Color(0xFF9C5732), Offset(45f * sx, 31f * sy), Size(36f * sx, 24f * sy))
                    drawOval(Color(0xFFBC7241), Offset(49f * sx, 35f * sy), Size(26f * sx, 12f * sy))
                }
                drawCircle(Color.White, 12f * u, Offset(43f * sx, 36f * sy))
                drawCircle(Color(0xFFEDE6D6), 12f * u, Offset(43f * sx, 36f * sy), style = Stroke(1f * u))
                drawCircle(Color(0xFFF19B26), 5.5f * u, Offset(44f * sx, 35f * sy))
                drawCircle(Color(0xFF77B567), 9f * u, Offset(68f * sx, 67f * sy))
                drawCircle(Color(0xFFC7E6BE), 6f * u, Offset(68f * sx, 67f * sy))
                val carrot = Path().apply { moveTo(51f * sx, 69f * sy); quadraticTo(57f * sx, 76f * sy, 62f * sx, 66f * sy) }
                drawPath(carrot, Color(0xFFEE7F3B), style = Stroke(3.5f * u, cap = StrokeCap.Round))
                drawCircle(Color(0xFF4E9648), 3f * u, Offset(35f * sx, 54f * sy))
            }
            else -> { // bento
                drawRect(Color(0xFFCFD3CF))
                drawRoundRect(Color(0xFFF7F8F5), Offset(14f * sx, 16f * sy), Size(72f * sx, 68f * sy), CornerRadius(14f * u, 14f * u))
                drawRoundRect(Color(0xFFD5DBD5), Offset(14f * sx, 16f * sy), Size(72f * sx, 68f * sy), CornerRadius(14f * u, 14f * u), style = Stroke(3f * u))
                val triOuter = Path().apply { moveTo(26f * sx, 70f * sy); lineTo(46f * sx, 30f * sy); lineTo(66f * sx, 70f * sy); close() }
                val triInner = Path().apply { moveTo(35f * sx, 66f * sy); lineTo(46f * sx, 44f * sy); lineTo(57f * sx, 66f * sy); close() }
                drawPath(triOuter, Color(0xFF28312B))
                drawPath(triInner, Color(0xFFFAF7F0))
                drawCircle(Color(0xFFDF714B), 4.5f * u, Offset(46f * sx, 59f * sy))
                drawRoundRect(Color(0xFF2C3530), Offset(59f * sx, 29f * sy), Size(18f * sx, 36f * sy), CornerRadius(6f * u, 6f * u))
                drawCircle(Color(0xFFFAF7F0), 5f * u, Offset(68f * sx, 39f * sy))
                drawCircle(Color(0xFF73A864), 5f * u, Offset(68f * sx, 55f * sy))
            }
        }
    }
}
