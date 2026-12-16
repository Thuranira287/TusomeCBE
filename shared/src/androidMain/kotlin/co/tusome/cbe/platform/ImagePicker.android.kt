package co.tusome.cbe.platform

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import kotlinx.coroutines.CompletableDeferred
import java.util.Base64

/**
 * Bridges Android's callback-based Activity Result API to a suspend function. The
 * launcher itself MUST be registered in MainActivity.onCreate (before setContent) via
 * ComponentActivity.registerForActivityResult — that's a hard Android platform
 * requirement (registration has to happen before the activity reaches STARTED), not
 * something this holder can do on its own. See MainActivity.kt for the registration.
 */
object ImagePickerHolder {
    var launcher: ActivityResultLauncher<String>? = null
    internal var pendingResult: CompletableDeferred<Uri?>? = null

    fun onImagePicked(uri: Uri?) {
        pendingResult?.complete(uri)
        pendingResult = null
    }
}

actual suspend fun pickImageBase64(): String? {
    val launcher = ImagePickerHolder.launcher ?: return null // MainActivity didn't register it — see class doc
    val deferred = CompletableDeferred<Uri?>()
    ImagePickerHolder.pendingResult = deferred
    launcher.launch("image/*")
    val uri = deferred.await() ?: return null

    val context = AppContextHolder.applicationContext ?: return null
    return context.contentResolver.openInputStream(uri)?.use { stream ->
        Base64.getEncoder().encodeToString(stream.readBytes())
    }
}
