package com.nathargo.suivi.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathargo.suivi.domain.history.StatsAggregation
import com.nathargo.suivi.log.SuiviLog
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Graphique en barres du détail (style Google Fit / Google Health).
 *
 * Correctif décisif (bug « aucune barre ne s'affiche », V0.2.2 → V0.2.6) : dans
 * une Row, un Canvas Compose mesuré avec Modifier.weight seul garde une hauteur
 * de 0 pixel (un Canvas n'hérite pas de la hauteur du parent) — le canevas était
 * donc invisible sur tous les appareils. Le canevas porte désormais
 * Modifier.fillMaxHeight et la hauteur est fixée ici (CHART_HEIGHT).
 *
 * Échelle étiquetée avec graduations : axe vertical 0 → max (5 graduations,
 * grille pointillée), graduations sur l'axe horizontal (timeAxis = 0h → 24h
 * sur la vue journalière, labels = une étiquette par barre). Barres cliquables
 * (onBarClick) pour le drill-down. Animation d'entrée : les barres poussent du
 * bas vers le haut à chaque changement de données (métrique, période, swipe),
 * sans ligne de moyenne.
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
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val tickColor = MaterialTheme.colorScheme.outline
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        fontSize = 8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val rawMax = buckets.maxOfOrNull { it.value } ?: 0.0
    val scaleMax = niceCeil(rawMax)

    if (buckets.isNotEmpty()) {
        SideEffect {
            // Niveau debug : exécuté à chaque recomposition, un log info
            // remplirait le logcat en production.
            SuiviLog.d(
                "BarChart",
                "affichage : ${buckets.size} barres, max=${axisText(rawMax)}, " +
                    "échelle=${axisText(scaleMax)}, barres>0=${buckets.count { it.value > 0.0 }}",
            )
        }
    }

    // Progression 0 → 1 relancée à chaque changement de contenu (égalité
    // structurelle : un simple recomposition ne relance pas l'animation).
    val progress = remember { Animatable(1f) }
    LaunchedEffect(buckets) {
        if (buckets.isNotEmpty()) {
            progress.snapTo(0f)
            progress.animateTo(
                1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        } else {
            progress.snapTo(1f)
        }
    }

    val clickModifier = if (onBarClick != null && buckets.isNotEmpty()) {
        Modifier.pointerInput(buckets) {
            detectTapGestures { offset ->
                val plotWidth = size.width - 38.dp.toPx()
                val slotWidth = plotWidth / buckets.size
                val index = ((offset.x - 38.dp.toPx()) / slotWidth).toInt().coerceIn(0, buckets.size - 1)
                onBarClick(index)
            }
        }
    } else {
        Modifier
    }

    BoxWithConstraints(modifier = modifier) {
        // Graduations horaires détaillées : toutes les 2 h si l'écran est
        // assez large, sinon toutes les 3 h (vue journalière 0 h → 24 h).
        val tickStepHours = if (maxWidth >= 340.dp) 2 else 3
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT),
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(clickModifier),
            ) {
                if (buckets.isEmpty()) return@Canvas
                // Marge gauche réservée aux étiquettes d'échelle, dessinées
                // dans le canevas EXACTEMENT au niveau de chaque graduation
                // (l'alignement Column/SpaceBetween décalait labels et grille).
                val labelInset = 38.dp.toPx()
                val plotWidth = size.width - labelInset
                val count = buckets.size
                val gap = 2.dp.toPx()
                val barWidth = ((plotWidth - gap * (count - 1)) / count).coerceAtLeast(1f)
                val baselineY = size.height
                val chartHeight = size.height * 0.95f

                listOf(1.0f, 0.75f, 0.5f, 0.25f).forEach { fraction ->
                    val y = baselineY - chartHeight * fraction
                    drawLine(
                        gridColor,
                        Offset(labelInset, y),
                        Offset(size.width, y),
                        1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    )
                }
                listOf(1.0f, 0.75f, 0.5f, 0.25f, 0.0f).forEach { fraction ->
                    val y = baselineY - chartHeight * fraction
                    drawLine(tickColor, Offset(labelInset, y), Offset(labelInset + 6.dp.toPx(), y), 1.dp.toPx())
                    // Étiquette d'échelle alignée au pixel près sur la graduation.
                    val text = textMeasurer.measure(axisText(scaleMax * fraction), labelStyle)
                    drawText(
                        text,
                        topLeft = Offset(
                            labelInset - 4.dp.toPx() - text.size.width,
                            (y - text.size.height / 2f).coerceIn(0f, size.height - text.size.height),
                        ),
                    )
                }
                if (timeAxis) {
                    (0..24 step tickStepHours).forEach { hour ->
                        val x = labelInset + plotWidth * (hour / 24f)
                        drawLine(
                            tickColor,
                            Offset(x, baselineY),
                            Offset(x, baselineY - 6.dp.toPx()),
                            1.dp.toPx(),
                        )
                    }
                }

                buckets.forEachIndexed { index, bucket ->
                    if (bucket.value <= 0.0) return@forEachIndexed
                    val barHeight =
                        ((bucket.value / scaleMax * chartHeight).toFloat() * progress.value)
                            .coerceAtLeast(0f)
                    if (barHeight < 1f) return@forEachIndexed
                    drawRoundRect(
                        color = if (bucket.hasData) barColor else emptyColor,
                        topLeft = Offset(x = labelInset + index * (barWidth + gap), y = baselineY - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
        }

        if (timeAxis && buckets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 38.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                (0..24 step tickStepHours).forEach { hour ->
                    Text(
                        "${hour}h",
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
    }
}

/**
 * Squelette de chargement du graphique : barres fictives qui ondulent
 * doucement (phase décalée par barre) pendant la lecture des données.
 * Les vraies barres montent à la fin du chargement (BarChart).
 */
@Composable
fun LoadingChart(
    modifier: Modifier = Modifier,
    barCount: Int = 12,
) {
    val waveColor = MaterialTheme.colorScheme.surfaceVariant
    val transition = rememberInfiniteTransition(label = "loadingChart")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * kotlin.math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(CHART_HEIGHT),
        ) {
            Column(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                repeat(5) {
                    Box(
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .width(20.dp)
                            .height(6.dp)
                            .background(waveColor, MaterialTheme.shapes.small),
                    )
                }
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val gap = 2.dp.toPx()
                val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
                val baselineY = size.height
                val chartHeight = size.height * 0.95f
                repeat(4) { fraction ->
                    val y = baselineY - chartHeight * (0.25f * (fraction + 1))
                    drawLine(
                        waveColor,
                        Offset(0f, y),
                        Offset(size.width, y),
                        1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                    )
                }
                for (i in 0 until barCount) {
                    val oscillation = 0.5f + 0.5f * kotlin.math.sin(phase + i * 0.7f)
                    val barHeight = chartHeight * (0.12f + 0.30f * oscillation)
                    drawRoundRect(
                        color = waveColor,
                        topLeft = Offset(x = i * (barWidth + gap), y = baselineY - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                }
            }
        }
    }
}

/** Hauteur du canevas de barres (hors étiquettes d'axe). */
private val CHART_HEIGHT = 180.dp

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
        if (scaled < 10) "%.1fk".format(java.util.Locale.FRANCE, scaled).replace(".0k", "k").replace(
            ",0k",
            "k",
        )
        else "%.0fk".format(java.util.Locale.FRANCE, scaled)
    }
    value >= 1 -> "%.0f".format(java.util.Locale.FRANCE, value)
    else -> "%.1f".format(java.util.Locale.FRANCE, value)
}
