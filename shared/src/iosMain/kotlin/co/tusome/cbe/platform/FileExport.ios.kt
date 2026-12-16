package co.tusome.cbe.platform

import platform.Foundation.*

actual suspend fun saveTextFile(filename: String, content: String): String? {
    return try {
        val documentsDir = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory, inDomain = NSUserDomainMask,
            appropriateForURL = null, create = true, error = null
        ) ?: return null
        val fileUrl = documentsDir.URLByAppendingPathComponent(filename) ?: return null
        val nsString = NSString.create(string = content)
        nsString.writeToURL(fileUrl, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        // iOS: written to the app's Documents dir, visible via Files app if
        // UIFileSharingEnabled is set in Info.plist — a real share-sheet action
        // (UIActivityViewController) would be nicer but needs UIKit interop not yet
        // wired here; this at least gets the file somewhere the teacher can retrieve it.
        "Saved to Files app > On My iPhone > Tusome CBE > $filename"
    } catch (e: Exception) {
        null
    }
}
