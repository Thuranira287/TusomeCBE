package co.tusome.cbe.platform

import java.io.File

actual suspend fun saveTextFile(filename: String, content: String): String? {
    return try {
        val dir = File(System.getProperty("user.home"), "Downloads").takeIf { it.exists() }
            ?: File(System.getProperty("user.home"))
        val file = File(dir, filename)
        file.writeText(content)
        "Saved to ${file.absolutePath}"
    } catch (e: Exception) {
        null
    }
}
