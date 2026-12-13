package com.limpiafotos.app.ui

import android.app.Application
import android.app.PendingIntent
import android.content.ContentResolver
import android.provider.MediaStore
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limpiafotos.app.data.Photo
import com.limpiafotos.app.data.PhotoRepository
import com.limpiafotos.app.data.ProgressStore
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Id del grupo "Recientes" (no es un mes). */
const val RECENT_ID = "recientes"

/** Cuántas fotos entran en "Recientes". */
const val RECENT_COUNT = 100

private const val YEAR_PREFIX = "anio-"

fun yearGroupId(year: Int) = "$YEAR_PREFIX$year"

class MonthGroup(
    val id: String,          // "2026-12"
    val month: YearMonth,
    val title: String,       // "Diciembre 2026"
    val photos: List<Photo>,
)

class YearGroup(val year: Int, val months: List<MonthGroup>) {
    val id: String get() = yearGroupId(year)
    val photoCount: Int = months.sumOf { it.photos.size }
}

/** Progreso de un grupo de fotos. */
class Progress(val total: Int, val decided: Int, val toDelete: Int) {
    val fraction: Float get() = if (total == 0) 0f else decided / total.toFloat()
    val percent: Int get() = if (total == 0) 0 else decided * 100 / total
    val completed: Boolean get() = total > 0 && decided == total
}

class PhotoViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ProgressStore(application)

    var photos by mutableStateOf<List<Photo>>(emptyList())
        private set

    /** true cuando ya se leyó la galería al menos una vez. */
    var loaded by mutableStateOf(false)
        private set

    /** Decisiones por foto: true = borrar, false = conservar. Sin entrada = pendiente. */
    val marks = mutableStateMapOf<Long, Boolean>()

    /** Veces que se ha completado la revisión de cada mes ("2026-12" → 2). */
    val reviewCounts = mutableStateMapOf<String, Int>()

    /** Meses cuya revisión ya se contó; evita contar dos veces la misma revisión. */
    private val completedMonths = mutableSetOf<String>()

    var groupByYear by mutableStateOf(true)
        private set

    /** Años desplegados en la pantalla principal. */
    val expandedYears = mutableStateListOf<Int>()

    private var pendingDeleteIds: Set<Long> = emptySet()
    private var saveJob: Job? = null

    init {
        marks.putAll(store.loadMarks())
        reviewCounts.putAll(store.loadReviewCounts())
        completedMonths += store.loadCompleted()
        groupByYear = store.loadGroupByYear()
    }

    val recent: List<Photo> get() = photos.take(RECENT_COUNT)

    val months: List<MonthGroup> by derivedStateOf {
        photos.groupBy { it.month }
            .map { (month, list) -> MonthGroup(month.toString(), month, monthTitle(month), list) }
            .sortedByDescending { it.month }
    }

    val years: List<YearGroup> by derivedStateOf {
        months.groupBy { it.month.year }
            .map { (year, list) -> YearGroup(year, list) }
            .sortedByDescending { it.year }
    }

    private val monthById: Map<String, MonthGroup> by derivedStateOf {
        months.associateBy { it.id }
    }

    fun refresh() {
        viewModelScope.launch {
            photos = withContext(Dispatchers.IO) { PhotoRepository.loadPhotos(getApplication()) }
            loaded = true
            // Un mes que recibió fotos nuevas deja de estar completado (su contador se conserva).
            val changed = completedMonths.removeAll { id ->
                monthById[id]?.photos?.any { marks[it.id] == null } ?: false
            }
            if (changed) scheduleSave()
        }
    }

    // ---- Grupos -------------------------------------------------------------------------

    fun photosOf(groupId: String): List<Photo> = when {
        groupId == RECENT_ID -> recent
        groupId.startsWith(YEAR_PREFIX) -> {
            val year = groupId.removePrefix(YEAR_PREFIX).toIntOrNull()
            photos.filter { it.month.year == year }
        }
        else -> monthById[groupId]?.photos ?: emptyList()
    }

    fun titleOf(groupId: String): String = when {
        groupId == RECENT_ID -> "Recientes"
        groupId.startsWith(YEAR_PREFIX) -> "Año ${groupId.removePrefix(YEAR_PREFIX)}"
        else -> runCatching { monthTitle(YearMonth.parse(groupId)) }.getOrDefault(groupId)
    }

    fun isMonth(groupId: String): Boolean =
        groupId != RECENT_ID && !groupId.startsWith(YEAR_PREFIX)

    fun progressOf(list: List<Photo>): Progress {
        var decided = 0
        var toDelete = 0
        for (photo in list) {
            when (marks[photo.id]) {
                true -> { decided++; toDelete++ }
                false -> decided++
                null -> Unit
            }
        }
        return Progress(list.size, decided, toDelete)
    }

    // ---- Decisiones ---------------------------------------------------------------------

    fun decide(photo: Photo, delete: Boolean) {
        val wasPending = marks[photo.id] == null
        marks[photo.id] = delete
        if (wasPending) {
            // ¿Con esta foto se completó la revisión del mes? Entonces cuenta una revisión más.
            val monthId = photo.month.toString()
            val list = monthById[monthId]?.photos
            if (monthId !in completedMonths && list != null && list.all { marks[it.id] != null }) {
                completedMonths += monthId
                reviewCounts[monthId] = (reviewCounts[monthId] ?: 0) + 1
            }
        }
        scheduleSave()
    }

    /** Cambia una foto ya revisada entre "borrar" y "conservar" (el check del listado). */
    fun toggle(photo: Photo) {
        val current = marks[photo.id] ?: return
        marks[photo.id] = !current
        scheduleSave()
    }

    private fun firstPendingIndex(list: List<Photo>): Int =
        list.indexOfFirst { marks[it.id] == null }.let { if (it < 0) list.size else it }

    fun canStepBack(groupId: String): Boolean = firstPendingIndex(photosOf(groupId)) > 0

    /**
     * Vuelve a la foto anterior del grupo: quita la decisión de la última foto revisada.
     * Funciona también después de cerrar y abrir la app. Devuelve (id, estabaParaBorrar).
     */
    fun stepBack(groupId: String): Pair<Long, Boolean>? {
        val list = photosOf(groupId)
        val previous = list.getOrNull(firstPendingIndex(list) - 1) ?: return null
        val wasDelete = marks.remove(previous.id) ?: return null
        val monthId = previous.month.toString()
        if (completedMonths.remove(monthId)) {
            // Se reabre una revisión que ya se había contado: se descuenta hasta completarla otra vez.
            val count = (reviewCounts[monthId] ?: 1) - 1
            if (count > 0) reviewCounts[monthId] = count else reviewCounts.remove(monthId)
        }
        scheduleSave()
        return previous.id to wasDelete
    }

    /** Quita las decisiones del grupo para revisarlo otra vez (no borra fotos). */
    fun resetGroup(groupId: String) {
        val list = photosOf(groupId)
        list.forEach { marks.remove(it.id) }
        list.mapTo(HashSet()) { it.month.toString() }.forEach { completedMonths.remove(it) }
        scheduleSave()
    }

    // ---- Pantalla principal -------------------------------------------------------------

    fun toggleGroupByYear() {
        groupByYear = !groupByYear
        scheduleSave()
    }

    fun toggleYear(year: Int) {
        if (!expandedYears.remove(year)) expandedYears += year
    }

    // ---- Borrado ------------------------------------------------------------------------

    /** Crea la petición de borrado de MediaStore; Android mostrará su propia confirmación. */
    fun createDeleteRequest(resolver: ContentResolver, list: List<Photo>): PendingIntent {
        pendingDeleteIds = list.map { it.id }.toSet()
        return MediaStore.createDeleteRequest(resolver, list.map { it.uri })
    }

    /** Devuelve cuántas fotos se borraron. */
    fun onDeleteResult(success: Boolean): Int {
        val ids = pendingDeleteIds
        pendingDeleteIds = emptySet()
        if (!success) return 0
        ids.forEach { marks.remove(it) }
        photos = photos.filterNot { it.id in ids }
        scheduleSave()
        refresh()
        return ids.size
    }

    // ---- Guardado -----------------------------------------------------------------------

    fun saveNow() {
        saveJob?.cancel()
        persist()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            persist()
        }
    }

    private fun persist() {
        store.save(marks.toMap(), reviewCounts.toMap(), completedMonths.toSet(), groupByYear)
    }
}

private fun monthTitle(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("es")))
        .replaceFirstChar { it.uppercaseChar() }
