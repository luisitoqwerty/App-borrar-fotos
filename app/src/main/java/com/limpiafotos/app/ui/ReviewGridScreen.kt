package com.limpiafotos.app.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.limpiafotos.app.data.Photo

/**
 * Listado de las fotos ya revisadas del grupo. Las marcadas para borrar llevan el check
 * en la esquina superior; tocar una foto pone o quita el check. Desde aquí se puede
 * volver a la revisión o borrar las marcadas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewGridScreen(
    vm: PhotoViewModel,
    groupId: String,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val all = vm.photosOf(groupId)
    val reviewed = all.filter { vm.marks[it.id] != null }
    val toDelete = reviewed.filter { vm.marks[it.id] == true }
    val pending = all.size - reviewed.size
    var onlyMarked by rememberSaveable { mutableStateOf(false) }
    val shown = if (onlyMarked) toDelete else reviewed

    // Si aún quedan fotos, "Atrás" vuelve a la revisión; si no, a la lista de meses.
    val goBack = { if (pending > 0) onContinue() else onBack() }
    BackHandler { goBack() }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val deleted = vm.onDeleteResult(result.resultCode == Activity.RESULT_OK)
        if (deleted > 0) {
            Toast.makeText(context, "$deleted fotos borradas", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = goBack) { Text("Atrás") }
            Spacer(Modifier.weight(1f))
            Text(vm.titleOf(groupId), style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "${toDelete.size} de ${reviewed.size} marcadas para borrar",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            "Toca una foto para poner o quitar el check.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !onlyMarked,
                onClick = { onlyMarked = false },
                label = { Text("Revisadas (${reviewed.size})") },
            )
            FilterChip(
                selected = onlyMarked,
                onClick = { onlyMarked = true },
                label = { Text("Para borrar (${toDelete.size})") },
            )
        }
        Spacer(Modifier.height(8.dp))

        if (shown.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (reviewed.isEmpty()) "Aún no has revisado fotos aquí."
                    else "No hay fotos marcadas para borrar.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(shown, key = { it.id }) { photo ->
                    GridPhoto(
                        photo = photo,
                        checked = vm.marks[photo.id] == true,
                        onClick = { vm.toggle(photo) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (pending > 0) {
            OutlinedButton(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Continuar revisión · $pending pendientes")
            }
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = {
                val request = vm.createDeleteRequest(context.contentResolver, toDelete)
                deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            },
            enabled = toDelete.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DeleteRed,
                contentColor = Color.White,
            ),
        ) {
            Text("Borrar ${toDelete.size} fotos")
        }
    }
}

@Composable
private fun GridPhoto(photo: Photo, checked: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (checked) 0.9f else 1f, label = "escala")
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = photo.uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .then(if (checked) Modifier.border(3.dp, DeleteRed, shape) else Modifier),
        )
        CheckMark(
            checked = checked,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
    }
}

/** Círculo de la esquina: con check (rojo) = se borrará; vacío = se conserva. */
@Composable
private fun CheckMark(checked: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (checked) DeleteRed else Color.Black.copy(alpha = 0.3f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Marcada para borrar",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
