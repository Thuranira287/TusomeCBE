package co.tusome.cbe

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSBundle
import platform.UIKit.UIApplication
import platform.Foundation.NSURL
import platform.UIKit.UIViewController

/**
 * Swift calls MainViewController() to get a UIViewController embedding the entire
 * shared Compose UI — see iosApp/README.md for the Xcode-side wiring (a real .xcodeproj
 * can't be meaningfully hand-authored as text files; use Xcode or the KMP wizard to
 * generate the project shell, then point it at this framework).
 */
fun MainViewController(backendBaseUrl: String, contentBaseUrl: String): UIViewController =
    ComposeUIViewController {
        App(
            backendBaseUrl = backendBaseUrl,
            contentBaseUrl = contentBaseUrl,
            onOpenExternalUrl = { url ->
                NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it) }
            }
        )
    }

/** Read from Info.plist (set via Xcode build settings / xcconfig) — see iosApp/README.md. */
fun backendBaseUrlFromInfoPlist(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("TUSOME_BACKEND_URL") as? String ?: ""

fun contentBaseUrlFromInfoPlist(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("TUSOME_CONTENT_URL") as? String
        ?: "https://REPLACE-WITH-YOUR-ORG.github.io/tusome-cbe"
