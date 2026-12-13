package com.limpiafotos.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.limpiafotos.app.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val dateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))

/**
 * Revisión tipo Tinder:
 *  - arrastrar a la IZQUIERDA = borrar (marcar)
 *  - arrastrar a la DERECHA  = conservar
 * El progreso se guarda en cada foto. Al terminar se abre el listado con los checks.
 */
@Composable
fun SwipeScreen(
    vm: PhotoViewModel,
    groupId: String,
    onBack: () -> Unit,
    onOpenGrid: () -> Unit,
) {
    BackHandler { onBack() }

    // Fotos del grupo aún sin decidir, en orden. Se actualiza sola con cada decisión.
    val queue by remember(groupId) {
        derivedStateOf { vm.photosOf(groupId).filter { vm.marks[it.id] == null } }
    }
    val total = vm.photosOf(groupId).size
    val reviewed = total - queue.size
    val canGoBack = vm.canStepBack(groupId)

    val scope = rememberCoroutineScope()
    var cardWidth by remember { mutableFloatStateOf(1f) }
    var busy by remember { mutableStateOf(false) }
    var decidedHere by remember { mutableStateOf(false) }
    // Foto que vuelve con "Anterior": (id, desde qué lado entra).
    var returning by remember { mutableStateOf<Pair<Long, Float>?>(null) }
    var askReset by remember { mutableStateOf(false) }

    val top = queue.firstOrNull()
    // Posición horizontal de la carta de arriba; se crea de nuevo para cada foto.
    val offsetX = remember(top?.id) {
        val back = returning
        Animatable(if (back != null && back.first == top?.id) back.second else 0f)
    }
    LaunchedEffect(top?.id) {
        if (offsetX.value != 0f) {
            offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
        }
        returning = null
    }
    // Al terminar la última foto, abrir el listado con los checks.
    LaunchedEffect(queue.isEmpty(), decidedHere) {
        if (queue.isEmpty() && decidedHere) {
            delay(300)
            onOpenGrid()
        }
    }

    suspend fun swipe(delete: Boolean) {
        val photo = queue.firstOrNull() ?: return
        if (busy) return
        busy = true
        try {
            offsetX.animateTo(
                if (delete) -cardWidth * 1.6f else cardWidth * 1.6f,
                tween(durationMillis = 220),
            )
            vm.decide(photo, delete)
            decidedHere = true
        } finally {
            busy = false
        }
    }

    fun previous() {
        if (busy) return
        val (id, wasDelete) = vm.stepBack(groupId) ?: return
        // La foto vuelve desde el lado al que se había deslizado.
        returning = id to (if (wasDelete) -cardWidth * 1.6f else cardWidth * 1.6f)
    }

    val shownProgress by animateFloatAsState(
        if (total == 0) 0f else reviewed / total.toFloat(),
        label = "progreso",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {

        // Cabecera
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Atrás") }
            Spacer(Modifier.weight(1f))
            Text(vm.titleOf(groupId), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text("$reviewed/$total", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { shownProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )

        Spacer(Modifier.height(12.dp))

        // Zona de cartas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (top == null) {
                FinishedPanel(
                    vm = vm,
                    groupId = groupId,
                    total = total,
                    canGoBack = canGoBack,
                    onOpenGrid = onOpenGrid,
                    onReset = { askReset = true },
                    onPrevious = { previous() },
                )
            } else {
                // Foto siguiente, visible detrás de la actual
                queue.getOrNull(1)?.let { next ->
                    AsyncImage(
                        model = next.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .graphicsLayer {
                                scaleX = 0.92f
                                scaleY = 0.92f
                            }
                            .clip(RoundedCornerShape(24.dp)),
                    )
                }

                // Carta actual, arrastrable
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .onSizeChanged { cardWidth = it.width.toFloat() }
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                        .graphicsLayer { rotationZ = offsetX.value / cardWidth * 12f }
                        .pointerInput(offsetX) {
                            detectDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        val threshold = cardWidth * 0.2f
                                        when {
                                            offsetX.value > threshold -> swipe(false)
                                            offsetX.value < -threshold -> swipe(true)
                                            else -> offsetX.animateTo(0f, spring())
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetX.animateTo(0f, spring()) }
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    scope.launch { offsetX.snapTo(offsetX.value + drag.x) }
                                },
                            )
                        },
                ) {
                    AsyncImage(
                        model = top.uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp)),
                    )

                    // Fecha de la foto
                    Text(
                        Instant.ofEpochMilli(top.dateMillis).atZone(ZoneId.systemDefault()).format(dateFormat),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )

                    // Etiquetas que aparecen según la dirección del arrastre
                    SwipeLabel(
                        text = "BORRAR",
                        color = DeleteRed,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(20.dp)
                            .graphicsLayer {
                                alpha = (-offsetX.value / (cardWidth * 0.2f)).coerceIn(0f, 1f)
                            },
                    )
                    SwipeLabel(
                        text = "CONSERVAR",
                        color = KeepGreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(20.dp)
                            .graphicsLayer {
                                alpha = (offsetX.value / (cardWidth * 0.2f)).coerceIn(0f, 1f)
                            },
                    )
                }
            }
        }

        // Botones: borrar · foto anterior · listado · conservar
        if (top != null) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleAction(color = DeleteRed, icon = Icons.Filled.Close, description = "Borrar") {
                    scope.launch { swipe(true) }
                }
                SmallAction(
                    icon = painterResource(R.drawable.ic_undo),
                    label = "Anterior",
                    enabled = canGoBack && !busy,
                    onClick = { previous() },
                )
                SmallAction(
                    icon = painterResource(R.drawable.ic_grid),
                    label = "Listado",
                    onClick = onOpenGrid,
                )
                CircleAction(color = KeepGreen, icon = Icons.Filled.Check, description = "Conservar") {
                    scope.launch { swipe(false) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("¿Revisar de nuevo?") },
            text = {
                Text(
                    "Se quitarán las decisiones de ${vm.titleOf(groupId)} para empezar otra vez. " +
                        "Tus fotos no se borran."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    vm.resetGroup(groupId)
                }) { Text("Empezar de nuevo") }
            },
            dismissButton = {
                TextButton(onClick = { askReset = false }) { Text("Cancelar") }
            },
        )
    }
}

/** Se muestra cuando no quedan fotos pendientes en el grupo. */
@Composable
private fun FinishedPanel(
    vm: PhotoViewModel,
    groupId: String,
    total: Int,
    canGoBack: Boolean,
    onOpenGrid: () -> Unit,
    onReset: () -> Unit,
    onPrevious: () -> Unit,
) {
    val toDelete = vm.progressOf(vm.photosOf(groupId)).toDelete
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = KeepGreen,
            modifier = Modifier.size(64.dp),
        )
        Text(
            if (total == 0) "No hay fotos aquí" else "Revisión completada",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (vm.isMonth(groupId)) {
            val count = vm.reviewCounts[groupId] ?: 0
            Text(
                "Revisado $count ${if (count == 1) "vez" else "veces"}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (total > 0) {
            Text("$toDelete fotos marcadas para borrar", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            Button(onClick = onOpenGrid) { Text("Ver listado") }
            OutlinedButton(onClick = onReset) { Text("Revisar de nuevo") }
        }
        if (canGoBack) {
            TextButton(onClick = onPrevious) { Text("Foto anterior") }
        }
    }
}

@Composable
private fun SwipeLabel(text: String, color: Color, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun CircleAction(
    color: Color,
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(72.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = color,
            contentColor = Color.White,
        ),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun SmallAction(
    icon: Painter,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}
