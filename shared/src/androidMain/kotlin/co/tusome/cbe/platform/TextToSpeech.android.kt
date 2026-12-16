package co.tusome.cbe.platform

import android.content.Context
import android.speech.tts.TextToSpeech as AndroidTts
import java.util.Locale

/**
 * Needs an Android Context to construct the underlying engine — supplied via
 * AppContextHolder (set once from TusomeApplication.onCreate) rather than threading a
 * Context through every shared ViewModel constructor, which would leak an Android type
 * into commonMain call sites.
 */
actual class TextToSpeech actual constructor() {
    private var engine: AndroidTts? = null
    private var ready = false

    init {
        AppContextHolder.applicationContext?.let { ctx ->
            engine = AndroidTts(ctx) { status -> ready = status == AndroidTts.SUCCESS }
        }
    }

    actual fun speak(text: String, languageCode: String) {
        val locale = if (languageCode == "sw") Locale("sw", "KE") else Locale.US
        // Kiswahili TTS voice availability varies a lot by device/OEM — check
        // setLanguage's return value in the real integration and fall back to showing
        // text-only if unsupported, rather than silently speaking in the wrong language.
        engine?.let {
            it.language = locale
            it.speak(text, AndroidTts.QUEUE_FLUSH, null, null)
        }
    }

    actual fun stop() { engine?.stop() }
    actual fun isAvailable(): Boolean = ready
}

object AppContextHolder {
    var applicationContext: Context? = null
}
