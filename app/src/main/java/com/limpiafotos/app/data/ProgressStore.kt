package com.limpiafotos.app.data

import android.content.Context

/**
 * Guarda el progreso de la limpieza en el teléfono para continuar al volver a abrir la app:
 * qué fotos se marcaron para borrar o conservar, cuántas veces se revisó cada mes
 * y qué meses están completados.
 */
class ProgressStore(context: Context) {

    private val prefs = context.getSharedPreferences("progreso", Context.MODE_PRIVATE)

    /** id de foto → true (borrar) / false (conservar). */
    fun loadMarks(): Map<Long, Boolean> {
        val result = HashMap<Long, Boolean>()
        parseIds(prefs.getString(KEY_DELETE, null)).forEach { result[it] = true }
        parseIds(prefs.getString(KEY_KEEP, null)).forEach { result[it] = false }
        return result
    }

    /** "2026-12" → número de revisiones completadas. */
    fun loadReviewCounts(): Map<String, Int> =
        prefs.getString(KEY_REVIEWS, null).orEmpty()
            .split(',')
            .mapNotNull { entry ->
                val parts = entry.split('=')
                val count = parts.getOrNull(1)?.toIntOrNull()
                if (parts.size == 2 && count != null) parts[0] to count else null
            }
            .toMap()

    fun loadCompleted(): Set<String> =
        prefs.getString(KEY_COMPLETED, null).orEmpty()
            .split(',')
            .filter { it.isNotBlank() }
            .toSet()

    fun loadGroupByYear(): Boolean = prefs.getBoolean(KEY_GROUP_BY_YEAR, true)

    fun save(
        marks: Map<Long, Boolean>,
        reviewCounts: Map<String, Int>,
        completed: Set<String>,
        groupByYear: Boolean,
    ) {
        prefs.edit()
            .putString(KEY_DELETE, marks.filterValues { it }.keys.joinToString(","))
            .putString(KEY_KEEP, marks.filterValues { !it }.keys.joinToString(","))
            .putString(KEY_REVIEWS, reviewCounts.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString(KEY_COMPLETED, completed.joinToString(","))
            .putBoolean(KEY_GROUP_BY_YEAR, groupByYear)
            .apply()
    }

    private fun parseIds(value: String?): List<Long> =
        value.orEmpty().split(',').mapNotNull { it.toLongOrNull() }

    private companion object {
        const val KEY_DELETE = "borrar"
        const val KEY_KEEP = "conservar"
        const val KEY_REVIEWS = "revisiones"
        const val KEY_COMPLETED = "completados"
        const val KEY_GROUP_BY_YEAR = "agrupar_por_anio"
    }
}
