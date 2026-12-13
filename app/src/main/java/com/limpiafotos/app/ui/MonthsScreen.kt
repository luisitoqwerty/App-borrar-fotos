package com.limpiafotos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** Pantalla principal: Recientes arriba y las fotos agrupadas por año o por mes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthsScreen(vm: PhotoViewModel, onOpen: (String) -> Unit) {
    val bars = WindowInsets.systemBars.asPaddingValues()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // La lista pasa por detrás de las barras transparentes del sistema.
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = bars.calculateTopPadding() + 16.dp,
                bottom = bars.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "titulo") {
                Text(
                    "Limpia Fotos",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            item(key = "recientes-titulo") { SectionTitle("Recientes") }
            item(key = "recientes") { RecentCard(vm, onClick = { onOpen(RECENT_ID) }) }

            item(key = "grupos-titulo") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(
                        if (vm.groupByYear) "Por año" else "Por mes",
                        Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = vm.groupByYear,
                        onClick = { vm.toggleGroupByYear() },
                        label = { Text("Agrupar por año") },
                        leadingIcon = if (vm.groupByYear) {
                            { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) }
                        } else {
                            null
                        },
                    )
                }
            }

            if (vm.loaded && vm.months.isEmpty()) {
                item(key = "vacio") { Text("No se han encontrado fotos.") }
            }

            if (vm.groupByYear) {
                items(vm.years, key = { "anio-${it.year}" }) { year ->
                    YearStack(
                        year = year,
                        vm = vm,
                        expanded = year.year in vm.expandedYears,
                        onToggle = { vm.toggleYear(year.year) },
                        onOpen = onOpen,
                        modifier = Modifier.animateItem(placementSpec = null),
                    )
                }
            } else {
                items(vm.months, key = { "mes-${it.id}" }) { month ->
                    MonthCard(
                        vm = vm,
                        month = month,
                        onClick = { onOpen(month.id) },
                        modifier = Modifier.animateItem(placementSpec = null),
                    )
                }
            }
        }

        // Velo bajo la barra de estado para que la hora y los iconos se lean al hacer scroll.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f))
        )
    }
}

@Composable
private fun RecentCard(vm: PhotoViewModel, onClick: () -> Unit) {
    val recent = vm.recent
    val progress = vm.progressOf(recent)
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recent.take(10), key = { it.id }) { photo ->
                    AsyncImage(
                        model = photo.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Últimas ${recent.size} fotos · ${progress.decided} revisadas",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            ProgressRow(progress)
        }
    }
}

/** Tarjeta de un mes: portada, progreso en porcentaje, estado completado y contador de revisiones. */
@Composable
fun MonthCard(
    vm: PhotoViewModel,
    month: MonthGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = vm.progressOf(month.photos)
    val reviews = vm.reviewCounts[month.id] ?: 0

    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = month.photos.first().uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(month.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    if (progress.completed) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Completado",
                            tint = KeepGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    buildString {
                        append("${progress.total} fotos")
                        if (progress.completed) append(" · Completado")
                        if (progress.toDelete > 0) append(" · ${progress.toDelete} por borrar")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                ProgressRow(progress)
            }
            Spacer(Modifier.width(8.dp))
            ReviewBadge(reviews)
        }
    }
}

/** Barra de progreso con el porcentaje revisado. */
@Composable
fun ProgressRow(progress: Progress, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier
                .weight(1f)
                .height(6.dp),
            color = if (progress.completed) KeepGreen else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "${progress.percent}%",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Número de veces que se ha completado la revisión del mes. */
@Composable
private fun ReviewBadge(count: Int) {
    val color = if (count > 0) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .border(1.5.dp, color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$count",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            if (count == 1) "revisión" else "revisiones",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp),
    )
}
