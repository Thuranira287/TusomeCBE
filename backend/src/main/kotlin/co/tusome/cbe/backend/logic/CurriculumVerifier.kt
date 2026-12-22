package co.tusome.cbe.backend.logic

import co.tusome.cbe.domain.model.CurriculumUnit
import kotlinx.serialization.json.*
import java.security.MessageDigest

object CurriculumVerifier {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun canonicalJson(jsonText: String): String {
        val element = runCatching { json.parseToJsonElement(jsonText) }.getOrNull() ?: return jsonText
        if (element !is JsonObject) return jsonText

        val mutableMap = element.toMutableMap()
        mutableMap.remove("content_hash")
        mutableMap.remove("review_status")

        if (mutableMap.containsKey("provenance")) {
            val prov = mutableMap["provenance"]
            if (prov is JsonObject) {
                val provMap = prov.toMutableMap()
                provMap.remove("extracted_at")
                mutableMap["provenance"] = JsonObject(provMap)
            }
        }

        return toPythonCanonicalJsonString(JsonObject(mutableMap))
    }

    private fun toPythonCanonicalJsonString(element: JsonElement): String {
        return when (element) {
            is JsonObject -> {
                val sortedEntries = element.entries.sortedBy { it.key }
                sortedEntries.joinToString(separator = ", ", prefix = "{", postfix = "}") { (k, v) ->
                    "${escapeString(k)}: ${toPythonCanonicalJsonString(v)}"
                }
            }
            is JsonArray -> {
                element.joinToString(separator = ", ", prefix = "[", postfix = "]") { toPythonCanonicalJsonString(it) }
            }
            is JsonPrimitive -> {
                if (element.isString) {
                    escapeString(element.content)
                } else {
                    val content = element.content
                    if (content.lowercase() in setOf("true", "false", "null")) {
                        content.lowercase()
                    } else {
                        content
                    }
                }
            }
        }
    }

    private fun escapeString(s: String): String {
        val sb = StringBuilder("\"")
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c.code < 32 || c.code > 127) {
                        sb.append(String.format("\\u%04x", c.code))
                    } else {
                        sb.append(c)
                    }
                }
            }
        }
        sb.append("\"")
        return sb.toString()
    }

    fun sha256Hex(input: String): String {
        val bytes = input.encodeToByteArray()
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    fun verifyUnit(rawJsonText: String, unit: CurriculumUnit): Boolean {
        if (!unit.isPublishedEligible()) return false
        val canonical = canonicalJson(rawJsonText)
        val computedHash = sha256Hex(canonical)
        return computedHash.equals(unit.contentHash, ignoreCase = true)
    }
}
