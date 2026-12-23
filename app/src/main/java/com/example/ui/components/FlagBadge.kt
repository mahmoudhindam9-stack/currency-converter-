package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp custom Canvas circular flag badge for USD, SSP, and EGP so icons look identical across all Android devices.
 */
@Composable
fun CurrencyFlagBadge(
    currency: CurrencyType,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val ringColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(width = 1.dp, color = ringColor, shape = CircleShape)
    ) {
        val w = this.size.width
        val h = this.size.height

        when (currency) {
            CurrencyType.USD -> {
                // Classic simplified US flag stripes + navy canton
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
                val starColor = Color(0xFFFFFFFF)
                for (row in 0..2) {
                    for (col in 0..2) {
                        drawCircle(
                            color = starColor,
                            radius = dotR,
                            center = Offset(
                                x = w * (0.12f + col * 0.13f),
                                y = h * (0.13f + row * 0.15f)
                            )
                        )
                    }
                }
            }

            CurrencyType.SSP -> {
                // South Sudan flag: Black / White / Red / White / Green + Blue hoist triangle + Gold star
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
                    path = createStarPath(
                        cx = w * 0.21f,
                        cy = h * 0.50f,
                        outerR = w * 0.13f,
                        innerR = w * 0.055f
                    ),
                    color = Color(0xFFFCDD09)
                )
            }

            CurrencyType.EGP -> {
                // Egypt flag: Red / White / Black horizontal tricolor + golden emblem in center
                drawRect(color = Color(0xFFCE1126), topLeft = Offset(0f, 0f), size = Size(w, h / 3f))
                drawRect(color = Color(0xFFFFFFFF), topLeft = Offset(0f, h / 3f), size = Size(w, h / 3f + 1f))
                drawRect(color = Color(0xFF1A1A1A), topLeft = Offset(0f, h * 2f / 3f), size = Size(w, h / 3f + 1f))

                // Stylized Eagle of Saladin silhouette
                val gold = Color(0xFFC09300)
                val eagle = Path().apply {
                    moveTo(w * 0.50f, h * 0.39f)
                    lineTo(w * 0.59f, h * 0.45f)
                    lineTo(w * 0.56f, h * 0.59f)
                    lineTo(w * 0.50f, h * 0.62f)
                    lineTo(w * 0.44f, h * 0.59f)
                    lineTo(w * 0.41f, h * 0.45f)
                    close()
                }
                drawPath(path = eagle, color = gold)
            }
        }
    }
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
