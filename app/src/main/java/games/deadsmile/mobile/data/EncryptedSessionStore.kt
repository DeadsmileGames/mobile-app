package games.deadsmile.mobile.data

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class EncryptedSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(STORE_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacyCookies()
    }

    @Synchronized
    fun getString(key: String, defaultValue: String?): String? {
        val encrypted = preferences.getString(key, null) ?: return defaultValue
        return runCatching { decrypt(encrypted) }.getOrElse {
            invalidateKey()
            preferences.edit().remove(key).commit()
            defaultValue
        }
    }

    @Synchronized
    fun putString(key: String, value: String) {
        check(preferences.edit().putString(key, encrypt(value)).commit()) {
            "Unable to persist encrypted session data."
        }
    }

    @Synchronized
    fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().apply()
    }

    private fun migrateLegacyCookies() {
        if (preferences.contains(COOKIE_KEY)) return
        val legacyValues = runCatching {
            appContext.getSharedPreferences(LEGACY_STORE_NAME, Context.MODE_PRIVATE).all
        }.getOrDefault(emptyMap())
        if (legacyValues.isEmpty()) return

        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val legacy = EncryptedSharedPreferences.create(
                appContext,
                LEGACY_STORE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            val cookies = legacy.getString(COOKIE_KEY, null)
            if (!cookies.isNullOrBlank()) {
                preferences.edit().putString(COOKIE_KEY, encrypt(cookies)).commit()
            }
            legacy.edit().remove(COOKIE_KEY).commit()
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val payload = cipher.iv + ciphertext
        return PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        require(value.startsWith(PREFIX)) { "Unknown encrypted session format." }
        val payload = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
        require(payload.size > IV_LENGTH + TAG_LENGTH_BYTES) { "Encrypted session payload is truncated." }
        val iv = payload.copyOfRange(0, IV_LENGTH)
        val ciphertext = payload.copyOfRange(IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    private fun invalidateKey() {
        runCatching {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                .deleteEntry(KEY_ALIAS)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val STORE_NAME = "deadsmile-session-v2"
        const val LEGACY_STORE_NAME = "deadsmile-session"
        const val COOKIE_KEY = "cookies"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "games.deadsmile.mobile.session.v2"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX = "v2:"
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
        const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
    }
}
