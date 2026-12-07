package com.nathargo.suivi.ui.activity

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathargo.suivi.domain.history.TimedValue
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Graphique en courbe (points reliés, pas de barres) pour les profils de
 * vitesse et de terrain d'une session. Abscisse = heure du premier au dernier
 * échantillon, ordonnée = valeur (échelle 0 → max élargi). Animation de tracé
 * de gauche à droite, comme les courbes de l'écran Données corporelles.
 */
@Composable
fun LineChartCard(
    title: String,
    series: List<TimedValue>,
    unitLabel: String,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    emptyText: String = "Aucune donnée horodatée pour cette session.",
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            valueText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            if (series.isEmpty()) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val lineColor = MaterialTheme.colorScheme.primary
                val gridColor = MaterialTheme.colorScheme.outlineVariant
                val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                val zone = ZoneId.systemDefault()
                val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

                val drawProgress = remember { Animatable(1f) }
                LaunchedEffect(series) {
                    drawProgress.snapTo(0f)
                    drawProgress.animateTo(
                        1f,
                        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                    )
                }

                val maxValue = series.maxOf { it.value }.coerceAtLeast(0.001)
                val axisMax = maxValue * 1.1
                val tMin = series.minOf { it.startMillis }
                val tMax = series.maxOf { it.startMillis }.coerceAtLeast(tMin + 1)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .width(38.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(
                            "%.1f".format(Locale.FRANCE, axisMax),
                            fontSize = 8.sp,
                            color = labelColor,
                            textAlign = TextAlign.End,
                        )
                        Text(
                            "0",
                            fontSize = 8.sp,
                            color = labelColor,
                            textAlign = TextAlign.End,
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        val baselineY = size.height * 0.95f
                        drawLine(
                            gridColor,
                            Offset(0f, baselineY),
                            Offset(size.width, baselineY),
                            1.dp.toPx(),
                        )
                        val points = series.map { point ->
                            val x = (point.startMillis - tMin).toFloat() / (tMax - tMin).toFloat() *
                                size.width
                            val y = baselineY - (point.value / axisMax * baselineY).toFloat()
                                .coerceIn(0f, baselineY)
                            Offset(x, y)
                        }
                        clipRect(right = size.width * drawProgress.value) {
                            if (points.size >= 2) {
                                val path = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (i in 1 until points.size) {
                                        lineTo(points[i].x, points[i].y)
                                    }
                                }
                                drawPath(path, color = lineColor, style = Stroke(width = 3f, cap = StrokeCap.Round))
                            }
                            points.forEach { point ->
                                drawCircle(color = lineColor, radius = 4f, center = point)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        timeFormatter.format(Instant.ofEpochMilli(tMin).atZone(zone)),
                        fontSize = 8.sp,
                        color = labelColor,
                    )
                    Text(
                        timeFormatter.format(Instant.ofEpochMilli(tMax).atZone(zone)),
                        fontSize = 8.sp,
                        color = labelColor,
                    )
                }
                Text(
                    unitLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor,
                )
            }
        }
    }
}
