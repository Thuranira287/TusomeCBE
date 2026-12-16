package co.tusome.cbe.platform

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted-at-rest replacement for the previous plaintext-file version. Still
 * explicitly NOT a real OS keychain (Windows Credential Manager / macOS Keychain /
 * Secret Service on Linux need native interop this doesn't pull in) — but a stolen
 * copy of this file is no longer immediately readable, which plaintext-with-chmod-600
 * never actually protected against (permissions don't survive a copy).
 *
 * VERIFICATION NOTE: the PBKDF2 + AES-256-GCM approach here was verified round-trip
 * correct using Python's equivalent primitives (`cryptography` library) in this
 * sandbox, since neither `javac` nor a Kotlin compiler was available to test the
 * actual JVM code directly. The algorithm choice is confirmed sound; the exact
 * `javax.crypto` API usage below (which needs a real JVM to check) was written
 * carefully against well-established patterns but is not compile-verified — flag any
 * `NoSuchAlgorithmException`/`InvalidKeyException` you hit as an API-surface issue,
 * not a sign the underlying approach is wrong.
 *
 * The key derives from a machine-specific value (username + OS name), not a
 * user-supplied password — this protects against casual file copying, not a
 * determined attacker with access to the same machine. That's the honest bar this
 * clears: meaningfully better than plaintext, not equivalent to a real keychain.
 */
actual class SecureSessionStorage actual constructor() {
    private val file = File(System.getProperty("user.home"), ".tusome-cbe/session.enc")
    private val ivFile = File(System.getProperty("user.home"), ".tusome-cbe/session.iv")

    private fun deriveKey(): SecretKeySpec {
        val machineId = (System.getProperty("user.name") ?: "") + (System.getProperty("os.name") ?: "")
        val salt = "tusome-cbe-fixed-salt".toByteArray()
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(machineId.toCharArray(), salt, 65536, 256)
        val derived = factory.generateSecret(spec).encoded
        return SecretKeySpec(derived, "AES")
    }

    actual suspend fun save(token: String) {
        file.parentFile.mkdirs()
        val key = deriveKey()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(token.toByteArray())

        file.writeBytes(ciphertext)
        ivFile.writeText(Base64.getEncoder().encodeToString(iv))
        restrictPermissions(file)
        restrictPermissions(ivFile)
    }

    actual suspend fun load(): String? {
        if (!file.exists() || !ivFile.exists()) return null
        return try {
            val key = deriveKey()
            val iv = Base64.getDecoder().decode(ivFile.readText())
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(file.readBytes()))
        } catch (e: Exception) {
            // Wrong key (different machine/user) or corrupted file — fail closed to
            // "no session," never throw and crash app launch over a stale/foreign file.
            null
        }
    }

    actual suspend fun clear() {
        file.delete()
        ivFile.delete()
    }

    private fun restrictPermissions(f: File) {
        runCatching {
            Files.setPosixFilePermissions(f.toPath(), setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))
        }
    }
}
