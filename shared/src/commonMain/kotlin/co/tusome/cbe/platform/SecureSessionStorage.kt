package co.tusome.cbe.platform

/**
 * Persists the session token across app restarts, so a learner isn't silently handed
 * a brand-new profile every time they reopen the app (which would also orphan all
 * their gamification/progress history tied to the old profile ID). Implementation
 * differs genuinely per platform's real secure-storage primitive: Android's
 * EncryptedSharedPreferences, iOS's Keychain, Desktop's OS-permission-restricted file
 * (weaker than a real keychain — see the desktop actual's doc comment).
 */
expect class SecureSessionStorage() {
    suspend fun save(token: String)
    suspend fun load(): String?
    suspend fun clear()
}
