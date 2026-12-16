package co.tusome.cbe

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import co.tusome.cbe.android.BuildConfig
import co.tusome.cbe.platform.ImagePickerHolder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Must register before the activity reaches STARTED — that's why this happens
        // here, before setContent, rather than inside a Composable. See
        // platform/ImagePicker.android.kt's ImagePickerHolder doc comment.
        ImagePickerHolder.launcher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            ImagePickerHolder.onImagePicked(uri)
        }

        setContent {
            App(
                backendBaseUrl = BuildConfig.TUTOR_BACKEND_BASE_URL,
                contentBaseUrl = BuildConfig.CONTENT_BASE_URL,
                onOpenExternalUrl = { url -> startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
            )
        }
    }
}
