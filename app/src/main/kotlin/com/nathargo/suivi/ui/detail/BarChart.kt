package com.nathargo.suivi.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathargo.suivi.domain.history.StatsAggregation

/**
 * Graphique en barres du détail : une barre par jour (par mois pour la vue
 * année, par heure pour la vue jour), ligne pointillée de moyenne, barres
 * neutres pour les périodes sans donnée. Les barres sont cliquables
 * ([onBarClick]) pour le drill-down.
 */
@Composable
fun BarChart(
    buckets: List<StatsAggregation.Bucket>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    onBarClick: ((Int) -> Unit)? = null,
    labels: Boolean = false,
) {
    val averageColor = MaterialTheme.colorScheme.error
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val clickModifier = if (onBarClick != null && buckets.isNotEmpty()) {
        Modifier.pointerInput(buckets) {
            detectTapGestures { offset ->
                val gap = 2.dp.toPx()
                val slot = (size.width - gap * (buckets.size - 1)) / buckets.size + gap
                val index = (offset.x / slot).toInt().coerceIn(0, buckets.size - 1)
                onBarClick(index)
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier = modifier.then(clickModifier)) {
        if (buckets.isEmpty()) return@Canvas
        val maxValue = buckets.maxOf { it.value }.coerceAtLeast(1e-6)
        val average = buckets.sumOf { it.value } / buckets.size
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (buckets.size - 1)) / buckets.size
        val baselineY = size.height
        val chartHeight = size.height * 0.95f

        buckets.forEachIndexed { index, bucket ->
            val barHeight = if (bucket.value <= 0.0) {
                0f
            } else {
                (bucket.value / maxValue * chartHeight).toFloat().coerceAtLeast(2f)
            }
            drawRoundRect(
                color = if (bucket.hasData) barColor else emptyColor,
                topLeft = Offset(x = index * (barWidth + gap), y = baselineY - barHeight),
                size = Size(barWidth, barHeight.coerceAtLeast(if (bucket.hasData) 2f else 1f)),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
        }

        val averageY = baselineY - (average / maxValue * chartHeight).toFloat()
        drawLine(
            color = averageColor,
            start = Offset(0f, averageY),
            end = Offset(size.width, averageY),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        )
    }

    if (labels && buckets.isNotEmpty() && buckets.size <= 31) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            buckets.forEach { bucket ->
                Text(
                    bucket.label,
                    fontSize = 8.sp,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
