package com.pasiya.sensipro.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pasiya.sensipro.model.AppLanguage

object PasiyaColors {
    val BgPrimary = Color(0xFF0A0A0F)
    val BgCard = Color(0xFF151520)
    val BgElevated = Color(0xFF1E1B29)

    val Crimson = Color(0xFFFF243D)
    val NeonOrange = Color(0xFFFF731A)
    val Gold = Color(0xFFFFC72E)
    val CyberCyan = Color(0xFF14E0F5)
    val MatrixGreen = Color(0xFF1FF085)

    val TextPrimary = Color.White
    val TextSecondary = Color(0xFFB8B8C7)
    val TextMuted = Color(0xFF7A7A8C)

    val BoostGradient = Brush.horizontalGradient(listOf(Crimson, NeonOrange))
    val CyanGreenGradient = Brush.horizontalGradient(listOf(CyberCyan, MatrixGreen))
}

fun tr(lang: AppLanguage, si: String, en: String): String =
    if (lang == AppLanguage.SINHALA) si else en

@Suppress("DEPRECATION")
fun hapticTick(context: Context, strong: Boolean = false) {
    runCatching {
        val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(
                VibrationEffect.createOneShot(
                    if (strong) 28L else 12L,
                    if (strong) 220 else 110
                )
            )
        } else {
            vib.vibrate(if (strong) 25L else 10L)
        }
    }
}

@Composable
fun EsportsCard(
    modifier: Modifier = Modifier,
    borderColor: Color = PasiyaColors.Crimson.copy(alpha = 0.42f),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(PasiyaColors.BgCard)
            .border(
                BorderStroke(
                    1.2.dp,
                    Brush.linearGradient(
                        listOf(borderColor, borderColor.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f))
                    )
                ),
                shape
            )
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
fun NeonWaveChart(
    samples: List<Float>,
    minVal: Float,
    maxVal: Float,
    lineColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pts = if (samples.size >= 2) samples else listOf(minVal, maxVal)
        val range = (maxVal - minVal).coerceAtLeast(1f)
        val w = size.width
        val h = size.height

        val strokePath = Path()
        val fillPath = Path()

        pts.forEachIndexed { idx, v ->
            val x = w * idx.toFloat() / (pts.size - 1).coerceAtLeast(1).toFloat()
            val norm = ((v - minVal) / range).coerceIn(0f, 1f)
            val y = h * (1f - norm * 0.82f - 0.08f)
            if (idx == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.34f), secondaryColor.copy(alpha = 0.06f), Color.Transparent)
            )
        )
        drawPath(
            path = strokePath,
            brush = Brush.horizontalGradient(listOf(secondaryColor, lineColor)),
            style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun CircularNeonGauge(
    progress: Float,
    title: String,
    valueText: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 22f
            val pad = strokePx / 2f + 4f
            val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
            drawArc(
                color = Color.White.copy(alpha = 0.09f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(PasiyaColors.MatrixGreen, PasiyaColors.CyberCyan, accentColor, PasiyaColors.Crimson)
                ),
                startAngle = 135f,
                sweepAngle = 270f * progress.coerceIn(0.03f, 1f),
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = PasiyaColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(valueText, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                subtitle,
                color = accentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
