package com.v2ray.ang.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * افکت شیشه‌ای: پرکننده‌ی نیمه‌شفاف سفید (از بالا روشن‌تر) + لبه‌ی براق نازک.
 * [selected] = حالت انتخاب‌شده با رنگ بنفش پاستلی.
 */
@Composable
fun Modifier.glass(shape: Shape, selected: Boolean = false): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val tint = if (selected) colors.primary else Color.White
    val topA = when {
        selected -> if (dark) 0.40f else 0.35f
        dark -> 0.16f
        else -> 0.65f
    }
    val botA = when {
        selected -> if (dark) 0.18f else 0.16f
        dark -> 0.05f
        else -> 0.35f
    }
    val fill = Brush.verticalGradient(listOf(tint.copy(alpha = topA), tint.copy(alpha = botA)))
    val edge = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.50f else 0.95f),
            (if (selected) colors.primary else Color.White).copy(alpha = if (dark) 0.10f else 0.35f)
        )
    )
    return this
        .clip(shape)
        .background(fill, shape)
        .border(1.dp, edge, shape)
}

/**
 * پس‌زمینه‌ی پاستلی نرم (بنفش، صورتی، آبی) که پشت کارت‌های شیشه‌ای دیده می‌شه.
 * قسمت بالا همرنگ نوار بالای اپ می‌مونه تا ناهماهنگ نشه.
 */
@Composable
fun PastelBackground(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val bottom = if (dark) Color(0xFF1A1030) else Color(0xFFEFE7FF)
    val pink = if (dark) Color(0xFFE879F9).copy(alpha = 0.30f) else Color(0xFFF9A8D4).copy(alpha = 0.60f)
    val blue = if (dark) Color(0xFF60A5FA).copy(alpha = 0.24f) else Color(0xFF93C5FD).copy(alpha = 0.55f)
    val lilac = if (dark) Color(0xFFA78BFA).copy(alpha = 0.32f) else Color(0xFFC4B5FD).copy(alpha = 0.60f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.surface, bottom)))
            .drawBehind {
                val w = size.width
                val h = size.height
                fun blob(color: Color, cx: Float, cy: Float, r: Float) {
                    val c = Offset(cx, cy)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(color, Color.Transparent), center = c, radius = r),
                        radius = r,
                        center = c
                    )
                }
                blob(pink, w * 0.05f, h * 0.30f, w * 0.75f)
                blob(blue, w * 1.0f, h * 0.55f, w * 0.80f)
                blob(lilac, w * 0.30f, h * 0.95f, w * 0.90f)
            }
    ) {
        content()
    }
}
