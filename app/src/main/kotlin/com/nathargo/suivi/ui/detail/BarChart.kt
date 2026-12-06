package com.nathargo.suivi.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.nathargo.suivi.domain.history.StatsAggregation

/**
 * Graphique en barres du détail (V0.2) : une barre par jour (par mois pour la vue
 * année), ligne pointillée de moyenne, barres neutres pour les jours sans donnée.
 */
@Composable
fun BarChart(
    buckets: List<StatsAggregation.Bucket>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
) {
    val averageColor = MaterialTheme.colorScheme.error
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier) {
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
}
