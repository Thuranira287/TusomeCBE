package co.tusome.cbe

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.awt.Desktop
import java.net.URI

fun main() = application {
    // Desktop has no build-time secret injection like Android's BuildConfig — read from
    // an environment variable or JVM system property instead. Set TUSOME_BACKEND_URL in
    // your launch script / packaging config; never hardcode a real URL here.
    val backendUrl = System.getenv("TUSOME_BACKEND_URL")
        ?: System.getProperty("tusome.backend.url")
        ?: ""
    val contentUrl = System.getenv("TUSOME_CONTENT_URL")
        ?: System.getProperty("tusome.content.url")
        ?: "https://REPLACE-WITH-YOUR-ORG.github.io/tusome-cbe"

    Window(onCloseRequest = ::exitApplication, title = "Tusome CBE") {
        if (backendUrl.isBlank()) {
            androidx.compose.material3.Text(
                "TUSOME_BACKEND_URL is not set. Launch with -Dtusome.backend.url=https://... " +
                "or set the TUSOME_BACKEND_URL environment variable."
            )
        } else {
            App(
                backendBaseUrl = backendUrl,
                contentBaseUrl = contentUrl,
                onOpenExternalUrl = { url ->
                    // Desktop has no Intent system — open the platform default handler directly.
                    runCatching { Desktop.getDesktop().browse(URI(url)) }
                }
            )
        }
    }
}
