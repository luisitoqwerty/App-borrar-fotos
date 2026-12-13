package com.limpiafotos.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.limpiafotos.app.ui.AppTheme
import com.limpiafotos.app.ui.MonthsScreen
import com.limpiafotos.app.ui.PhotoViewModel
import com.limpiafotos.app.ui.RECENT_ID
import com.limpiafotos.app.ui.ReviewGridScreen
import com.limpiafotos.app.ui.SwipeScreen

/** Pantallas de la app: lista de meses → revisión con swipe → listado con checks. */
enum class Screen { MONTHS, SWIPE, GRID }

private val photoPermission: String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasPhotoPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, photoPermission) == PackageManager.PERMISSION_GRANTED

class MainActivity : ComponentActivity() {

    private val vm: PhotoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app dibuja detrás de la barra de estado y la de navegación (barras transparentes).
        enableEdgeToEdge()
        setContent {
            AppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppRoot(vm)
                }
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        // Al volver a la app, recoger fotos nuevas o borradas desde la Galería.
        if (hasPhotoPermission(this)) vm.refresh()
    }

    override fun onStop() {
        super.onStop()
        // Guardar el progreso al salir de la app.
        vm.saveNow()
    }
}

@Composable
private fun AppRoot(vm: PhotoViewModel) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasPhotoPermission(context)) }
    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }

    LaunchedEffect(granted) {
        if (granted) vm.refresh()
    }

    var screen by rememberSaveable { mutableStateOf(Screen.MONTHS) }
    var groupId by rememberSaveable { mutableStateOf(RECENT_ID) }

    if (!granted) {
        PermissionScreen(onRequest = { requestPermission.launch(photoPermission) })
        return
    }

    when (screen) {
        Screen.MONTHS -> MonthsScreen(
            vm = vm,
            onOpen = { id ->
                groupId = id
                screen = Screen.SWIPE
            },
        )
        Screen.SWIPE -> SwipeScreen(
            vm = vm,
            groupId = groupId,
            onBack = { screen = Screen.MONTHS },
            onOpenGrid = { screen = Screen.GRID },
        )
        Screen.GRID -> ReviewGridScreen(
            vm = vm,
            groupId = groupId,
            onBack = { screen = Screen.MONTHS },
            onContinue = { screen = Screen.SWIPE },
        )
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Limpia Fotos", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "Necesito acceso a tus fotos para mostrarlas y poder borrar las que no quieras.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest) { Text("Dar permiso") }
    }
}
