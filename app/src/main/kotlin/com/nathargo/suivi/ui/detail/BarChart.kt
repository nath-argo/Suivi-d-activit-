package com.nathargo.suivi.ui.detail

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathargo.suivi.domain.history.StatsAggregation
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Graphique en barres du détail (style Google Fit / Material 3 expressif) :
 * échelle verticale lissée (0 / milieu / max avec grille), dégradé sur les
 * barres, chargement animé des barres à chaque changement de données
 * ([animationKey]), ligne pointillée de moyenne, barres cliquables
 * ([onBarClick]) pour le drill-down.
 */
@Composable
fun BarChart(
    buckets: List<StatsAggregation.Bucket>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    onBarClick: ((Int) -> Unit)? = null,
    labels: Boolean = false,
    animationKey: Any? = null,
    timeAxis: Boolean = false,
) {
    val averageColor = MaterialTheme.colorScheme.error
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val rawMax = buckets.maxOfOrNull { it.value } ?: 0.0
    val scaleMax = niceCeil(rawMax)

    // Chargement animé : redémarre à chaque changement de clé (période, ancre…).
    val animKey = animationKey ?: buckets
    var progress by remember(animKey) { mutableFloatStateOf(0f) }
    LaunchedEffect(animKey) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        ) { value, _ -> progress = value }
    }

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

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End,
        ) {
            Text(axisText(scaleMax), fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            Text(axisText(scaleMax / 2), fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
            Text("0", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
        }
        Canvas(modifier = Modifier.weight(1f).then(clickModifier)) {
            if (buckets.isEmpty()) return@Canvas
            val count = buckets.size
            val gap = 2.dp.toPx()
            val barWidth = (size.width - gap * (count - 1)) / count
            val baselineY = size.height
            val chartHeight = size.height * 0.95f

            val midY = baselineY - (scaleMax / 2 / scaleMax * chartHeight).toFloat()
            val maxY = baselineY - chartHeight
            drawLine(gridColor, Offset(0f, maxY), Offset(size.width, maxY), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            drawLine(gridColor, Offset(0f, midY), Offset(size.width, midY), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

            val barBrush = Brush.verticalGradient(
                colors = listOf(barColor.copy(alpha = 0.55f), barColor),
                startY = baselineY - chartHeight,
                endY = baselineY,
            )
            val stagger = 0.5f
            buckets.forEachIndexed { index, bucket ->
                val start = index.toFloat() / count
                val appear = ((progress - start * stagger) / (1f - stagger)).coerceIn(0f, 1f)
                val eased = FastOutSlowInEasing.transform(appear)
                val fullHeight = if (bucket.value <= 0.0) {
                    0f
                } else {
                    (bucket.value / scaleMax * chartHeight).toFloat().coerceAtLeast(2f)
                }
                val barHeight = fullHeight * eased
                if (barHeight <= 0f) return@forEachIndexed
                if (bucket.hasData) {
                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(x = index * (barWidth + gap), y = baselineY - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                } else {
                    drawRoundRect(
                        color = emptyColor,
                        topLeft = Offset(x = index * (barWidth + gap), y = baselineY - barHeight),
                        size = Size(barWidth, barHeight.coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }

            val average = buckets.sumOf { it.value } / count
            if (average > 0.0) {
                val averageY = baselineY - (average / scaleMax * chartHeight).toFloat() * progress
                drawLine(
                    color = averageColor,
                    start = Offset(0f, averageY),
                    end = Offset(size.width, averageY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }
        }
    }

    // Axe horaire (vue journalière, créneaux demi-heure) : graduations 0h → 24h
    // alignées sous le canevas (colonne d'échelle 34 dp + espacement 4 dp).
    if (timeAxis && buckets.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 38.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("0h", "6h", "12h", "18h", "24h").forEach { hourLabel ->
                Text(
                    hourLabel,
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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

/** Arrondi de l'échelle au multiple « rond » supérieur (1, 2, 5 × 10^n). */
internal fun niceCeil(value: Double): Double {
    if (value <= 0.0) return 1.0
    val magnitude = 10.0.pow(floor(log10(value)))
    val fraction = value / magnitude
    val nice = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * magnitude
}

/** Texte d'axe compact : 1 200 → « 1,2k », 3 000 000 → « 3M ». */
internal fun axisText(value: Double): String = when {
    value >= 1_000_000 -> "%.0fM".format(java.util.Locale.FRANCE, value / 1_000_000)
    value >= 1_000 -> "%.0fk".format(java.util.Locale.FRANCE, value / 1_000)
    value >= 1 -> "%.0f".format(java.util.Locale.FRANCE, value)
    else -> "%.1f".format(java.util.Locale.FRANCE, value)
}
