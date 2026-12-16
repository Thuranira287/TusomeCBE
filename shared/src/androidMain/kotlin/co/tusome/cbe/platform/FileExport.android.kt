package co.tusome.cbe.platform

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore

actual suspend fun saveTextFile(filename: String, content: String): String? {
    val context = AppContextHolder.applicationContext ?: return null
    return try {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
        "Saved to Downloads/$filename"
    } catch (e: Exception) {
        null
    }
}
