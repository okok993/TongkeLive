package com.okbk.duallive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts platform session cookies with an AES-256/GCM key held by Android Keystore.
 * SharedPreferences only contains ciphertext, IV and non-sensitive display metadata.
 */
class AccountStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("duallive_accounts", Context.MODE_PRIVATE)

    @Synchronized
    fun loadAll(): Map<AccountPlatform, StoredAccount> {
        val result = LinkedHashMap<AccountPlatform, StoredAccount>()
        for (platform in AccountPlatform.entries) {
            load(platform)?.let { result[platform] = it }
        }
        return result
    }

    @Synchronized
    fun load(platform: AccountPlatform): StoredAccount? {
        val key = platform.key
        val cipherText = prefs.getString(PREFIX_CIPHER + key, null) ?: return null
        val iv = prefs.getString(PREFIX_IV + key, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            val cookies = String(cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP)), Charsets.UTF_8)
            if (!AccountCookies.isLoggedIn(platform, cookies)) return null
            StoredAccount(
                platform = platform,
                cookies = cookies,
                displayName = prefs.getString(PREFIX_NAME + key, null)?.takeIf { it.isNotBlank() }
                    ?: AccountCookies.displayName(platform, cookies),
                savedAt = prefs.getLong(PREFIX_SAVED + key, 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun save(platform: AccountPlatform, cookies: String, displayName: String): Boolean {
        if (!AccountCookies.isLoggedIn(platform, cookies)) return false
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val cipherText = Base64.encodeToString(cipher.doFinal(cookies.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            prefs.edit()
                .putString(PREFIX_CIPHER + platform.key, cipherText)
                .putString(PREFIX_IV + platform.key, iv)
                .putString(PREFIX_NAME + platform.key, displayName)
                .putLong(PREFIX_SAVED + platform.key, System.currentTimeMillis())
                .commit()
            true
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun clear(platform: AccountPlatform) {
        val key = platform.key
        prefs.edit()
            .remove(PREFIX_CIPHER + key)
            .remove(PREFIX_IV + key)
            .remove(PREFIX_NAME + key)
            .remove(PREFIX_SAVED + key)
            .commit()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "duallive_account_cookie_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX_CIPHER = "cookie_cipher_"
        const val PREFIX_IV = "cookie_iv_"
        const val PREFIX_NAME = "display_name_"
        const val PREFIX_SAVED = "saved_at_"
    }
}
