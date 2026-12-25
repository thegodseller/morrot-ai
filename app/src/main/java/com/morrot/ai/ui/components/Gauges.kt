package com.morrot.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.morrot.ai.obd.DataQuality
import com.morrot.ai.ui.theme.MorRotColors

@Composable
fun DemoModeBanner(
    scenarioLabel: String,
    isThai: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MorRotColors.AmberCaution.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .border(1.dp, MorRotColors.AmberCaution.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (isThai) "โหมดจำลอง (DEMO): $scenarioLabel" else "SIMULATED DEMO: $scenarioLabel",
            color = MorRotColors.AmberCaution,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (isThai) "ไม่ใช่ข้อมูลรถจริง" else "NOT REAL ECU",
            color = MorRotColors.AmberCaution,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
fun CircularArcGauge(
    title: String,
    value: Double?,
    unit: String,
    minValue: Double,
    maxValue: Double,
    quality: DataQuality,
    accentColor: Color = MorRotColors.CyanAccent,
    modifier: Modifier = Modifier
) {
    val progress = if (value != null && quality == DataQuality.VALID && maxValue > minValue) {
        ((value - minValue) / (maxValue - minValue)).toFloat().coerceIn(0f, 1f)
    } else 0f

    val activeColor = when {
        quality != DataQuality.VALID -> MorRotColors.TextSecondary
        progress > 0.88f -> MorRotColors.RedCritical
        progress > 0.72f -> MorRotColors.AmberCaution
        else -> accentColor
    }

    Column(
        modifier = modifier
            .background(MorRotColors.NavySurface, RoundedCornerShape(16.dp))
            .border(1.dp, MorRotColors.Divider, RoundedCornerShape(16.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(110.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(102.dp)) {
                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                val arcSize = Size(size.width, size.height)
                drawArc(
                    color = MorRotColors.NavyElevated,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset.Zero,
                    size = arcSize,
                    style = stroke
                )
                if (quality == DataQuality.VALID) {
                    drawArc(
                        color = activeColor,
                        startAngle = 135f,
                        sweepAngle = 270f * progress,
                        useCenter = false,
                        topLeft = Offset.Zero,
                        size = arcSize,
                        style = stroke
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when {
                        quality == DataQuality.UNSUPPORTED -> "N/S"
                        quality == DataQuality.UNAVAILABLE -> "--"
                        quality != DataQuality.VALID || value == null -> "ERR"
                        value >= 100 -> "%.0f".format(value)
                        else -> "%.1f".format(value)
                    },
                    color = MorRotColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = unit,
                    color = MorRotColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = MorRotColors.TextPrimary,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MiniSparklineChart(
    points: List<Double>,
    lineColor: Color = MorRotColors.CyanAccent,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(MorRotColors.NavyBackground.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        if (points.size < 2) return@Canvas
        val min = points.min()
        val max = points.max()
        val span = (max - min).takeIf { it > 1e-6 } ?: 1.0

        val path = Path()
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - (((v - min) / span).toFloat() * size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun StatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
