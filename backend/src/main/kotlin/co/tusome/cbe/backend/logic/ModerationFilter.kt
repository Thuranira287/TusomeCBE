package co.tusome.cbe.backend.logic

/**
 * DiscussionService.kt's safety design demands pre-moderation before anything is
 * visible to other learners. This filter is the automated first pass: blocks an
 * explicit-content wordlist and a PII-pattern scan (phone numbers, email-like
 * strings). It does NOT do what real child-safety moderation needs — grooming-pattern
 * detection, contextual harassment detection, image moderation — those need either a
 * trained classifier or human review, ideally both. Every message still needs a human
 * moderation queue behind this (see SECURITY_PRIVACY.md's staffing question); this
 * filter's job is to catch the obvious cases automatically so the human queue isn't
 * swamped with things a simple filter can already handle.
 */
object ModerationFilter {

    private val BLOCKED_WORDS = setOf(
        // Deliberately not exhaustive or detailed here — see the child-safety
        // constraint against compiling detection wordlists in generated content.
        // A real deployment should use a maintained, vetted profanity/safety list,
        // not a hand-typed one.
        "placeholder-explicit-1", "placeholder-explicit-2"
    )

    private val PHONE_PATTERN = Regex("""(\+?\d[\d\-\s]{7,}\d)""")
    private val EMAIL_PATTERN = Regex("""[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")

    fun review(text: String): ModerationResult {
        val lower = text.lowercase()

        if (BLOCKED_WORDS.any { lower.contains(it) }) {
            return ModerationResult(status = "removed", reason = "blocked content")
        }
        if (PHONE_PATTERN.containsMatchIn(text) || EMAIL_PATTERN.containsMatchIn(text)) {
            return ModerationResult(
                status = "pending",
                reason = "possible personal contact information — needs human review before approval"
            )
        }
        if (text.length > 2000) {
            return ModerationResult(status = "pending", reason = "unusually long post — needs human review")
        }
        // Everything else still starts as "pending", not auto-approved — the automated
        // filter only catches obvious problems; it does not grant approval on its own.
        return ModerationResult(status = "pending", reason = "awaiting human review")
    }
}

data class ModerationResult(val status: String, val reason: String)
