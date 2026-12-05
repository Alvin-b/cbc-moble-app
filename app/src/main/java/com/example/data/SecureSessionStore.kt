package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Persistent session credentials encrypted with a non-exportable Android Keystore key. */
class SecureSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)

    suspend fun save(session: StoredTeacherSession) = withContext(Dispatchers.IO) {
        require(session.token.isNotBlank()) { "Cannot store an empty session token" }
        require(session.baseUrl.isNotBlank()) { "Cannot store a session without its school website address" }
        require(session.expiresAtMillis > System.currentTimeMillis()) { "Cannot store an expired session" }
        val payload = JSONObject()
            .put("token", session.token)
            .put("baseUrl", session.baseUrl)
            .put("expiresAtMillis", session.expiresAtMillis)
            .put("userName", session.userName)
            .put("staffId", session.staffId)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        try {
            writeEncrypted(payload, getOrCreateKey())
        } catch (firstFailure: Exception) {
            // A stale/unusable key can occur after device restore or key invalidation.
            clearBlocking(deleteKey = true)
            try {
                writeEncrypted(payload, getOrCreateKey())
            } catch (retryFailure: Exception) {
                retryFailure.addSuppressed(firstFailure)
                throw retryFailure
            }
        }
    }

    /** Returns null and erases the record if it is corrupt, undecryptable, or near expiry. */
    suspend fun load(): StoredTeacherSession? = withContext(Dispatchers.IO) {
        val ciphertext = prefs.getString(KEY_CIPHERTEXT, null) ?: return@withContext null
        val iv = prefs.getString(KEY_IV, null)
        try {
            require(!iv.isNullOrBlank()) { "Session encryption metadata is missing" }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getExistingKey() ?: throw IllegalStateException("Session encryption key is missing"),
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(iv, Base64.NO_WRAP))
            )
            cipher.updateAAD(associatedData())
            val cleartext = cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP))
            val json = JSONObject(String(cleartext, StandardCharsets.UTF_8))
            val session = StoredTeacherSession(
                token = json.optString("token"),
                baseUrl = json.optString("baseUrl"),
                expiresAtMillis = json.optLong("expiresAtMillis"),
                userName = json.optString("userName"),
                staffId = json.optString("staffId")
            )
            require(session.token.isNotBlank() && session.baseUrl.isNotBlank() && session.expiresAtMillis > 0) {
                "Stored session is incomplete"
            }
            if (session.expiresAtMillis <= System.currentTimeMillis() + EXPIRY_SAFETY_MARGIN_MILLIS) {
                clearBlocking(deleteKey = true)
                null
            } else {
                session
            }
        } catch (_: Exception) {
            clearBlocking(deleteKey = true)
            null
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        clearBlocking(deleteKey = true)
    }

    private fun writeEncrypted(payload: ByteArray, key: SecretKey) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(associatedData())
        val ciphertext = cipher.doFinal(payload)
        val saved = prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .commit()
        check(saved) { "Could not persist the encrypted session" }
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    private fun associatedData(): ByteArray =
        "${appContext.packageName}.elimutrack.teacher-session.v1".toByteArray(StandardCharsets.UTF_8)

    private fun clearBlocking(deleteKey: Boolean) {
        prefs.edit().clear().commit()
        if (deleteKey) {
            runCatching {
                KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
            }
        }
    }

    companion object {
        private const val PREFERENCES_FILE = "elimu_secure_session"
        private const val KEY_ALIAS = "elimutrack_teacher_session_aes_v1"
        private const val KEY_CIPHERTEXT = "ciphertext"
        private const val KEY_IV = "iv"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val EXPIRY_SAFETY_MARGIN_MILLIS = 60_000L
    }
}

data class StoredTeacherSession(
    val token: String,
    val baseUrl: String,
    val expiresAtMillis: Long,
    val userName: String,
    val staffId: String = ""
)
