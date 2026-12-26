package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CurrencyCatalog
import com.example.ui.theme.IbmPlexSansFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CurrencyBadge(
    code: String,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val upper = code.uppercase()
    val ringColor = MaterialTheme.colorScheme.outlineVariant

    when (upper) {
        "USD", "SSP", "EGP", "EUR", "GBP", "SAR", "AED" -> {
            Canvas(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(width = 1.dp, color = ringColor, shape = CircleShape)
            ) {
                val w = this.size.width
                val h = this.size.height
                when (upper) {
                    "USD" -> drawUsFlag(w, h)
                    "SSP" -> drawSouthSudanFlag(w, h)
                    "EGP" -> drawEgyptFlag(w, h)
                    "EUR" -> drawEuFlag(w, h)
                    "GBP" -> drawUkFlag(w, h)
                    "SAR" -> drawSaudiBadge(w, h)
                    "AED" -> drawUaeFlag(w, h)
                }
            }
        }

        else -> {
            val info = CurrencyCatalog.get(upper)
            val fontSize = when {
                info.symbol.length <= 1 -> (size.value * 0.46f).sp
                info.symbol.length == 2 -> (size.value * 0.36f).sp
                else -> (size.value * 0.27f).sp
            }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(info.badgeBgColor)
                    .border(width = 1.dp, color = ringColor, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = info.symbol,
                    fontFamily = IbmPlexSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawUsFlag(w: Float, h: Float) {
    val stripeCount = 7
    val stripeH = h / stripeCount
    for (i in 0 until stripeCount) {
        drawRect(
            color = if (i % 2 == 0) Color(0xFFB22234) else Color(0xFFFFFFFF),
            topLeft = Offset(0f, i * stripeH),
            size = Size(w, stripeH + 1f)
        )
    }
    drawRect(
        color = Color(0xFF1F3C88),
        topLeft = Offset(0f, 0f),
        size = Size(w * 0.50f, stripeH * 4f)
    )
    val dotR = w * 0.036f
    for (row in 0..2) {
        for (col in 0..2) {
            drawCircle(
                color = Color.White,
                radius = dotR,
                center = Offset(w * (0.12f + col * 0.13f), h * (0.13f + row * 0.15f))
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSouthSudanFlag(w: Float, h: Float) {
    drawRect(color = Color(0xFF1A1A1A), topLeft = Offset(0f, 0f), size = Size(w, h * 0.30f))
    drawRect(color = Color(0xFFFFFFFF), topLeft = Offset(0f, h * 0.30f), size = Size(w, h * 0.05f))
    drawRect(color = Color(0xFFDA121A), topLeft = Offset(0f, h * 0.35f), size = Size(w, h * 0.30f))
    drawRect(color = Color(0xFFFFFFFF), topLeft = Offset(0f, h * 0.65f), size = Size(w, h * 0.05f))
    drawRect(color = Color(0xFF078930), topLeft = Offset(0f, h * 0.70f), size = Size(w, h * 0.30f))
    val triangle = Path().apply {
        moveTo(0f, 0f)
        lineTo(w * 0.52f, h * 0.50f)
        lineTo(0f, h)
        close()
    }
    drawPath(path = triangle, color = Color(0xFF0F47AF))
    drawPath(
        path = createStarPath(w * 0.21f, h * 0.50f, w * 0.13f, w * 0.055f),
        color = Color(0xFFFCDD09)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEgyptFlag(w: Float, h: Float) {
    drawRect(color = Color(0xFFCE1126), topLeft = Offset(0f, 0f), size = Size(w, h / 3f))
    drawRect(color = Color(0xFFFFFFFF), topLeft = Offset(0f, h / 3f), size = Size(w, h / 3f + 1f))
    drawRect(color = Color(0xFF1A1A1A), topLeft = Offset(0f, h * 2f / 3f), size = Size(w, h / 3f + 1f))
    val eagle = Path().apply {
        moveTo(w * 0.50f, h * 0.39f)
        lineTo(w * 0.59f, h * 0.45f)
        lineTo(w * 0.56f, h * 0.59f)
        lineTo(w * 0.50f, h * 0.62f)
        lineTo(w * 0.44f, h * 0.59f)
        lineTo(w * 0.41f, h * 0.45f)
        close()
    }
    drawPath(path = eagle, color = Color(0xFFC09300))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEuFlag(w: Float, h: Float) {
    drawRect(color = Color(0xFF003399), topLeft = Offset(0f, 0f), size = Size(w, h))
    val r = w * 0.28f
    for (i in 0 until 12) {
        val angle = i * (2.0 * PI / 12.0)
        drawCircle(
            color = Color(0xFFFFCC00),
            radius = w * 0.042f,
            center = Offset(w * 0.5f + (r * cos(angle)).toFloat(), h * 0.5f + (r * sin(angle)).toFloat())
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawUkFlag(w: Float, h: Float) {
    drawRect(color = Color(0xFF012169), topLeft = Offset(0f, 0f), size = Size(w, h))
    drawLine(Color.White, Offset(0f, 0f), Offset(w, h), strokeWidth = w * 0.16f)
    drawLine(Color.White, Offset(w, 0f), Offset(0f, h), strokeWidth = w * 0.16f)
    drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), strokeWidth = w * 0.08f)
    drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), strokeWidth = w * 0.08f)
    drawRect(Color.White, Offset(0f, h * 0.36f), Size(w, h * 0.28f))
    drawRect(Color.White, Offset(w * 0.36f, 0f), Size(w * 0.28f, h))
    drawRect(Color(0xFFC8102E), Offset(0f, h * 0.42f), Size(w, h * 0.16f))
    drawRect(Color(0xFFC8102E), Offset(w * 0.42f, 0f), Size(w * 0.16f, h))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSaudiBadge(w: Float, h: Float) {
    drawRect(color = Color(0xFF006C35), topLeft = Offset(0f, 0f), size = Size(w, h))
    drawRect(color = Color.White, topLeft = Offset(w * 0.22f, h * 0.38f), size = Size(w * 0.56f, h * 0.09f))
    drawRect(color = Color.White, topLeft = Offset(w * 0.26f, h * 0.57f), size = Size(w * 0.48f, h * 0.06f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawUaeFlag(w: Float, h: Float) {
    drawRect(Color(0xFF00732F), Offset(w * 0.26f, 0f), Size(w * 0.74f, h / 3f))
    drawRect(Color.White, Offset(w * 0.26f, h / 3f), Size(w * 0.74f, h / 3f + 1f))
    drawRect(Color(0xFF1A1A1A), Offset(w * 0.26f, h * 2f / 3f), Size(w * 0.74f, h / 3f + 1f))
    drawRect(Color(0xFFFF0000), Offset(0f, 0f), Size(w * 0.28f, h))
}

private fun createStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
    val path = Path()
    val points = 5
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = (i * PI / points) - PI / 2.0
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
