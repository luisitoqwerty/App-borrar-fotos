package com.limpiafotos.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Una foto de la galería. */
data class Photo(
    val id: Long,
    val uri: Uri,
    /** Fecha de la foto en milisegundos (DATE_TAKEN, o DATE_ADDED si no existe). */
    val dateMillis: Long,
) {
    val month: YearMonth by lazy {
        YearMonth.from(Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault()))
    }
}

object PhotoRepository {

    /** Lee todas las imágenes del dispositivo, de la más nueva a la más antigua. */
    fun loadPhotos(context: Context): List<Photo> {
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
        )

        val photos = ArrayList<Photo>()
        context.contentResolver.query(collection, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val taken = if (cursor.isNull(takenCol)) 0L else cursor.getLong(takenCol)
                val added = cursor.getLong(addedCol) * 1000L
                photos += Photo(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    dateMillis = if (taken > 0) taken else added,
                )
            }
        }
        return photos.sortedByDescending { it.dateMillis }
    }
}
