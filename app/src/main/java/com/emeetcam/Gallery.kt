package com.emeetcam

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.File

object Gallery {
    fun save(ctx: Context, src: File, name: String, video: Boolean) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (video) "video/mp4" else "image/jpeg")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (video) "Movies/EmeetCam" else "Pictures/EmeetCam"
            )
        }
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = ctx.contentResolver.insert(collection, values)
            ?: throw IllegalStateException("Não foi possível criar o arquivo na galeria")
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            src.inputStream().use { it.copyTo(out) }
        }
    }
}
