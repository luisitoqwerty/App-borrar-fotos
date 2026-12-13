package com.limpiafotos.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.limpiafotos.app.data.Photo
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Curva de cada tarjeta al desapilarse: sale rápido y frena suave. */
private val UnstackEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * Un año como un mazo de tarjetas. Cerrado, los meses quedan apilados debajo de la tarjeta
 * del año (se asoman por abajo). Al desplegarlo, cada mes se desliza hacia su sitio, uno
 * detrás de otro, como si se repartieran las cartas; al agruparlo vuelven a apilarse.
 */
@Composable
fun YearStack(
    year: YearGroup,
    vm: PhotoViewModel,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = year.months.size
    val progress = animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 420 + 30 * min(count, 12), easing = LinearEasing),
        label = "desapilar",
    )
    val density = LocalDensity.current
    val peek = with(density) { 10.dp.roundToPx() }
    val gap = with(density) { 12.dp.roundToPx() }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            YearHeader(
                year = year,
                vm = vm,
                expanded = expanded,
                onToggle = onToggle,
                onReview = { onOpen(year.id) },
            )
            year.months.forEach { month ->
                key(month.id) {
                    MonthCard(
                        vm = vm,
                        month = month,
                        // Cerrado, tocar lo que asoma del mazo lo despliega.
                        onClick = { if (expanded) onOpen(month.id) else onToggle() },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val childConstraints = Constraints(
            minWidth = constraints.maxWidth,
            maxWidth = constraints.maxWidth,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        val header = placeables.first()
        val cards = placeables.drop(1)

        // Se lee aquí (fase de layout) para animar sin recomponer.
        val p = progress.value
        val stagger = if (cards.size > 1) 0.5f / (cards.size - 1) else 0f
        val spread = stagger * max(cards.size - 1, 0)

        val ys = FloatArray(cards.size)
        val ts = FloatArray(cards.size)
        var listY = header.height + gap
        var bottom = header.height
        cards.forEachIndexed { i, card ->
            val depth = min(i, 1) + 1
            val stackedY = max(0, header.height - card.height) + peek * depth
            // Cada tarjeta empieza un poco después que la anterior.
            val t = UnstackEasing.transform((p * (1f + spread) - stagger * i).coerceIn(0f, 1f))
            ts[i] = t
            ys[i] = lerp(stackedY.toFloat(), listY.toFloat(), t)
            listY += card.height + gap
            bottom = max(bottom, (ys[i] + card.height).roundToInt())
        }

        layout(constraints.maxWidth, bottom) {
            cards.forEachIndexed { i, card ->
                val depth = min(i, 1) + 1
                val t = ts[i]
                val stackScale = 1f - 0.05f * depth
                val stackAlpha = when (i) {
                    0 -> 0.75f
                    1 -> 0.5f
                    else -> 0f
                }
                card.placeWithLayer(0, ys[i].roundToInt(), zIndex = -(i + 1).toFloat()) {
                    val s = lerp(stackScale, 1f, t)
                    scaleX = s
                    scaleY = s
                    alpha = lerp(stackAlpha, 1f, t)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
            }
            header.place(0, 0, zIndex = 1f)
        }
    }
}

@Composable
private fun YearHeader(
    year: YearGroup,
    vm: PhotoViewModel,
    expanded: Boolean,
    onToggle: () -> Unit,
    onReview: () -> Unit,
) {
    val allPhotos = remember(year) { year.months.flatMap { it.photos } }
    val progress = vm.progressOf(allPhotos)
    val doneMonths = year.months.count { month -> month.photos.all { vm.marks[it.id] != null } }
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, label = "flecha")
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardColor),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverFan(year.months.take(3).map { it.photos.first() }, borderColor = cardColor)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${year.year}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${year.months.size} meses · ${year.photoCount} fotos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "$doneMonths de ${year.months.size} meses completados",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Agrupar" else "Desplegar",
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .rotate(arrow),
                )
            }
            Spacer(Modifier.height(12.dp))
            ProgressRow(progress, Modifier.padding(end = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onToggle) {
                    Text(if (expanded) "Agrupar meses" else "Desplegar meses")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onReview) { Text("Revisar año") }
            }
        }
    }
}

/** Hasta 3 portadas de meses en abanico. */
@Composable
private fun CoverFan(covers: List<Photo>, borderColor: androidx.compose.ui.graphics.Color) {
    val angles = listOf(0f, -12f, 12f)
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        // Se dibujan de atrás hacia delante: la primera portada queda encima.
        for (i in covers.indices.reversed()) {
            AsyncImage(
                model = covers[i].uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .rotate(angles[i])
                    .clip(shape)
                    .border(2.dp, borderColor, shape),
            )
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
