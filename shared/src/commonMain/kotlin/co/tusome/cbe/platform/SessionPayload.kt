package co.tusome.cbe.platform

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SessionPayload(
    val sessionToken: String,
    val learnerProfileId: String = "",
    val grade: String = "",
    val language: String = "en",
    val pathway: String? = null,
    val electives: List<String> = emptyList(),
    val role: String = "LEARNER",
    val userId: String = "",
    val displayHandle: String = "",
    val email: String? = null
)

object SessionCodec {
    private val json = Json { ignoreUnknownKeys = true }
    fun encode(payload: SessionPayload): String = json.encodeToString(SessionPayload.serializer(), payload)
    fun decode(raw: String): SessionPayload? = runCatching { json.decodeFromString(SessionPayload.serializer(), raw) }.getOrNull()
}
