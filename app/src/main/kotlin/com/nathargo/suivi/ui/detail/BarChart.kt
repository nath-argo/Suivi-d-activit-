package com.nathargo.suivi.ui.detail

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * Graphique en barres du détail (style Google Fit / Google Health, volontairement
 * simple et robuste) : barres pleines dessinées directement à leur hauteur, sans
 * animation (une animation bloquée laissait le graphe vide — bug V0.2.4/V0.2.5).
 *
 * Échelle étiquetée avec graduations : axe vertical 0 → max (5 graduations
 * étiquetées, grille pointillée aux niveaux), axe horizontal gradué ([timeAxis]
 * = heures 0h → 24h sur la vue journalière, [labels] = une étiquette par barre).
 * Barres cliquables ([onBarClick]) pour le drill-down.
 */
@Composable
fun BarChart(
    buckets: List<StatsAggregation.Bucket>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    onBarClick: ((Int) -> Unit)? = null,
    labels: Boolean = false,
    timeAxis: Boolean = false,
) {
    val averageColor = MaterialTheme.colorScheme.error
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.outline

    val rawMax = buckets.maxOfOrNull { it.value } ?: 0.0
    val scaleMax = niceCeil(rawMax)

    val clickModifier = if (onBarClick != null && buckets.isNotEmpty()) {
        Modifier.pointerInput(buckets) {
            detectTapGestures { offset ->
                val slotWidth = size.width / buckets.size
                val index = (offset.x / slotWidth).toInt().coerceIn(0, buckets.size - 1)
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
            listOf(1.0, 0.75, 0.5, 0.25, 0.0).forEach { fraction ->
                Text(
                    axisText(scaleMax * fraction),
                    fontSize = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
        Canvas(modifier = Modifier.weight(1f).then(clickModifier)) {
            if (buckets.isEmpty()) return@Canvas
            val count = buckets.size
            val gap = 2.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            val baselineY = size.height
            val chartHeight = size.height * 0.95f

            // Grille pointillée aux niveaux de l'échelle (max, 3/4, 1/2, 1/4).
            listOf(1.0f, 0.75f, 0.5f, 0.25f).forEach { fraction ->
                val y = baselineY - chartHeight * fraction
                drawLine(
                    gridColor,
                    Offset(0f, y),
                    Offset(size.width, y),
                    1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
            }
            // Graduations de l'axe vertical (petits traits à gauche du canevas).
            listOf(1.0f, 0.75f, 0.5f, 0.25f, 0.0f).forEach { fraction ->
                val y = baselineY - chartHeight * fraction
                drawLine(tickColor, Offset(0f, y), Offset(6.dp.toPx(), y), 1.dp.toPx())
            }
            // Graduations de l'axe horaire (petits traits vers le bas, 0h → 24h).
            if (timeAxis) {
                listOf(0f, 0.25f, 0.5f, 0.75f, 1.0f).forEach { fraction ->
                    val x = size.width * fraction
                    drawLine(tickColor, Offset(x, baselineY), Offset(x, baselineY - 6.dp.toPx()), 1.dp.toPx())
                }
            }

            buckets.forEachIndexed { index, bucket ->
                if (bucket.value <= 0.0) return@forEachIndexed
                val barHeight = (bucket.value / scaleMax * chartHeight).toFloat().coerceAtLeast(2f)
                drawRoundRect(
                    color = if (bucket.hasData) barColor else emptyColor,
                    topLeft = Offset(x = index * (barWidth + gap), y = baselineY - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }

            val average = buckets.sumOf { it.value } / count
            if (average > 0.0) {
                val averageY = baselineY - (average / scaleMax * chartHeight).toFloat()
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
    value >= 1_000 -> {
        val scaled = value / 1_000
        if (scaled < 10) "%.1fk".format(java.util.Locale.FRANCE, scaled).replace(".0k", "k").replace(",0k", "k")
        else "%.0fk".format(java.util.Locale.FRANCE, scaled)
    }
    value >= 1 -> "%.0f".format(java.util.Locale.FRANCE, value)
    else -> "%.1f".format(java.util.Locale.FRANCE, value)
}
