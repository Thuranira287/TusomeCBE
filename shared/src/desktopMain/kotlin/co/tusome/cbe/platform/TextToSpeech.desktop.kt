package co.tusome.cbe.platform

/**
 * No universal, license-clean, cross-OS TTS ships with the JVM. FreeTTS/MaryTTS exist
 * but are effectively unmaintained and English-only. Real desktop read-aloud needs a
 * deliberate choice (bundle a TTS engine, or shell out to each OS's native TTS via
 * platform-specific process calls — different code per OS, defeating the point of a
 * shared implementation). Desktop is explicitly the lowest-priority platform per your
 * instructions, so this ships as a documented no-op rather than a half-working hack —
 * the UI should hide/disable the read-aloud button when isAvailable() is false.
 */
actual class TextToSpeech actual constructor() {
    actual fun speak(text: String, languageCode: String) { /* no-op — see class doc */ }
    actual fun stop() { }
    actual fun isAvailable(): Boolean = false
}
