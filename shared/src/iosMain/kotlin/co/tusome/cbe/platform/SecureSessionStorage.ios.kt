package co.tusome.cbe.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFTypeRefVar
import platform.Foundation.NSData
import platform.Foundation.NSMutableDictionary
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * REAL Keychain access — replaces the previous NSUserDefaults placeholder, which was
 * explicitly documented as insecure. This is written against the pattern established
 * KMP Keychain wrappers use (NSMutableDictionary built up with kSecClass* keys, cast
 * to CFDictionaryRef for the Security framework's C API), NOT copy-pasted from a
 * source I can verify compiles here.
 *
 * HONESTY NOTE, worth reading before trusting this file: Kotlin/Native's Objective-C
 * and CoreFoundation interop is one of the easiest places to be subtly wrong without a
 * compiler to check against — toll-free bridging casts, CFTypeRef memory ownership,
 * and API surface all vary by Kotlin/Native version in ways that are hard to verify by
 * inspection alone. This sandbox cannot compile Kotlin/Native at all. Treat this as a
 * well-reasoned attempt at the standard pattern, not a verified-working implementation
 * — the FIRST thing to test after an Xcode build succeeds is that save/load/clear
 * actually round-trip a token correctly (see TESTING_CHECKLIST.md's iOS section).
 * (One real type error was already caught and fixed during writing — the initial
 * draft used a nonsensical `CVariable` allocation in load(); correct pattern is
 * `alloc<CFTypeRefVar>()`, which is what's here now. That kind of mistake is exactly
 * why this note exists — if it happened once already while writing this, more are
 * plausible.)
 */
@OptIn(ExperimentalForeignApi::class)
actual class SecureSessionStorage actual constructor() {
    private val service = "co.tusome.cbe.session"
    private val account = "session_token"

    private fun baseQuery(): NSMutableDictionary {
        val query = NSMutableDictionary()
        query.setObject(kSecClassGenericPassword, forKey = kSecClass)
        query.setObject(service, forKey = kSecAttrService)
        query.setObject(account, forKey = kSecAttrAccount)
        return query
    }

    actual suspend fun save(token: String) {
        val data = (token as NSString).dataUsingEncoding(NSUTF8StringEncoding) ?: return
        // Delete any existing item first — SecItemAdd fails with errSecDuplicateItem
        // if one already exists, and a plain "add" isn't the right semantics for
        // "save the current session" anyway (there's only ever one at a time).
        @Suppress("UNCHECKED_CAST")
        SecItemDelete(baseQuery() as CFDictionaryRef)

        val addQuery = baseQuery()
        addQuery.setObject(data, forKey = kSecValueData)
        @Suppress("UNCHECKED_CAST")
        SecItemAdd(addQuery as CFDictionaryRef, null)
    }

    actual suspend fun load(): String? = memScoped {
        val query = baseQuery()
        query.setObject(kSecMatchLimitOne, forKey = kSecMatchLimit)
        query.setObject(true, forKey = kSecReturnData)

        val result = alloc<CFTypeRefVar>()
        @Suppress("UNCHECKED_CAST")
        val status = SecItemCopyMatching(query as CFDictionaryRef, result.ptr)
        if (status != errSecSuccess) return@memScoped null

        val data = result.value as? NSData ?: return@memScoped null
        NSString.create(data, NSUTF8StringEncoding) as String?
    }

    actual suspend fun clear() {
        @Suppress("UNCHECKED_CAST")
        SecItemDelete(baseQuery() as CFDictionaryRef)
    }
}
