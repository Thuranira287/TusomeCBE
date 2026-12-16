package co.tusome.cbe.platform

/**
 * Read-aloud support (literacy feature from the original requirements). Each platform
 * wraps its native TTS: Android TextToSpeech, iOS AVSpeechSynthesizer, Desktop has no
 * universal built-in TTS — see the desktop actual's doc comment for the tradeoff.
 */
expect class TextToSpeech() {
    fun speak(text: String, languageCode: String)  // languageCode: "en" or "sw"
    fun stop()
    fun isAvailable(): Boolean
}
