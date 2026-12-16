package co.tusome.cbe.platform

/**
 * Lets a learner attach a photo (e.g. a picture of handwritten homework) to a tutor
 * question — the "image" half of the original spec's "text, images, and audio"
 * multimodal requirement (audio input is not built at all yet; read-aloud, the OUTPUT
 * side, is — see TextToSpeech.kt).
 *
 * Returns a base64-encoded JPEG/PNG, or null if the learner cancelled. Implementation
 * difficulty differs genuinely by platform, so support differs honestly rather than
 * uniformly stubbing: Desktop's file-dialog approach is straightforward and fully
 * implemented; Android needs an Activity Result launcher wired from MainActivity and
 * is implemented; iOS needs UIImagePickerController/PHPickerViewController interop
 * that wasn't built in this pass — see the iOS actual's doc comment for exactly what's
 * needed to finish it.
 */
expect suspend fun pickImageBase64(): String?
