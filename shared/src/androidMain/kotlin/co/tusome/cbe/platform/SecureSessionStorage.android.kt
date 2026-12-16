package co.tusome.cbe.platform

import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

actual class SecureSessionStorage actual constructor() {
    private val prefs by lazy {
        val context = requireNotNull(AppContextHolder.applicationContext) {
            "AppContextHolder.applicationContext not set — call it from TusomeApplication.onCreate before session storage is used"
        }
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "tusome_session", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    actual suspend fun save(token: String) { prefs.edit().putString("session_token", token).apply() }
    actual suspend fun load(): String? = prefs.getString("session_token", null)
    actual suspend fun clear() { prefs.edit().remove("session_token").apply() }
}
