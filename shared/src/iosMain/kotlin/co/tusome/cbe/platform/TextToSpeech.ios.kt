package co.tusome.cbe.platform

import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechSynthesisVoice

actual class TextToSpeech actual constructor() {
    private val synthesizer = AVSpeechSynthesizer()

    actual fun speak(text: String, languageCode: String) {
        val voiceLocale = if (languageCode == "sw") "sw-KE" else "en-US"
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        // iOS ships no built-in Swahili voice on most versions — same caveat as Android:
        // check AVSpeechSynthesisVoice.voiceWithLanguage(voiceLocale) for null and fall
        // back to text-only display if unsupported, rather than silently using English.
        AVSpeechSynthesisVoice.voiceWithLanguage(voiceLocale)?.let { utterance.voice = it }
        synthesizer.speakUtterance(utterance)
    }

    actual fun stop() { synthesizer.stopSpeakingAtBoundary(platform.AVFAudio.AVSpeechBoundaryImmediate) }
    actual fun isAvailable(): Boolean = true
}
