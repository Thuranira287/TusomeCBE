package co.tusome.cbe.platform

/**
 * NOT YET IMPLEMENTED — honest stub, not a silent failure. A real implementation
 * needs PHPickerViewController (iOS 14+) presented from the current UIViewController
 * (available via ComposeUIViewController's hosting controller — see
 * MainViewController.kt), a delegate bridging its callback to a suspend function
 * (same CompletableDeferred pattern as the Android actual), and reading the picked
 * PHAsset's image data via PHImageManager. Desktop and Android both got real
 * implementations in this pass; iOS needs UIKit interop code that wasn't written yet.
 * Until then, the UI should treat a null return here as "attach photo isn't available
 * on this platform," not as "the learner cancelled."
 */
actual suspend fun pickImageBase64(): String? = null
