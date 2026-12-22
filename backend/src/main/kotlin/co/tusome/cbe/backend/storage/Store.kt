package co.tusome.cbe.backend.storage

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlinx.serialization.builtins.MapSerializer
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class DuplicateKeyException(message: String) : RuntimeException(message)

interface Store<T> {
    fun get(id: String): T?
    fun all(): List<T>
    fun put(id: String, value: T)
    fun delete(id: String)
}

interface UserStore : Store<co.tusome.cbe.backend.logic.UserAccount> {
    fun findByEmail(email: String): co.tusome.cbe.backend.logic.UserAccount?
    fun findByPhoneNumber(phoneNumber: String): co.tusome.cbe.backend.logic.UserAccount?
    fun findByLearnerProfileId(learnerProfileId: String): co.tusome.cbe.backend.logic.UserAccount?
}

class FileStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    private val json: Json
) : Store<T> {
    private val lock = ReentrantLock()
    private val cache = ConcurrentHashMap<String, T>()
    private val mapSerializer = MapSerializer(
        serializer<String>(),
        serializer
    )

    init {
        file.parentFile?.mkdirs()
        if (file.exists()) {
            val text = file.readText()
            if (text.isNotBlank()) {
                runCatching { cache.putAll(json.decodeFromString(mapSerializer, text)) }
            }
        }
    }

    override fun get(id: String): T? = cache[id]

    override fun put(id: String, value: T) {
        lock.withLock {
            cache[id] = value
            persist()
        }
    }

    override fun delete(id: String) {
        lock.withLock {
            cache.remove(id)
            persist()
        }
    }

    override fun all(): List<T> = cache.values.toList()

    private fun persist() {
        val text = json.encodeToString(mapSerializer, cache.toMap())
        file.writeText(text)
    }
}
