package co.tusome.cbe.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.util.Base64

actual suspend fun pickImageBase64(): String? = withContext(Dispatchers.IO) {
    val dialog = FileDialog(null as Frame?, "Choose an image", FileDialog.LOAD)
    dialog.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") } }
    dialog.isVisible = true // blocks until the user picks a file or cancels
    val file = dialog.file ?: return@withContext null
    val bytes = java.io.File(dialog.directory, file).readBytes()
    Base64.getEncoder().encodeToString(bytes)
}
