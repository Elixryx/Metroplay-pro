package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.metroplaySessionStore: DataStore<Preferences> by preferencesDataStore(
    name = "metroplay_secure_session"
)

data class StoredSessionCredentials(
    val cookie: String? = null,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val authUser: String? = null,
    val accountName: String = "Guest",
    val accountHandle: String = "Not signed in",
    val avatarUrl: String? = null
) {
    val isSignedIn: Boolean
        get() = !cookie.isNullOrBlank() &&
            (cookie.contains("SAPISID", ignoreCase = true) ||
                cookie.contains("__Secure-3PAPISID", ignoreCase = true))
}

/**
 * Stores authenticated YouTube Music session cookies, SAPISID auth values, and visitorData
 * encrypted via Android Keystore AES-256-GCM inside Preferences DataStore.
 * Never logs any credential, cookie, SAPISID, or token value.
 */
class SecureSessionStore(private val context: Context) {

    private companion object {
        const val KEYSTORE_ALIAS = "metroplay_session_aes_key_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128

        val KEY_COOKIE_ENC = stringPreferencesKey("enc_cookie")
        val KEY_VISITOR_ENC = stringPreferencesKey("enc_visitor_data")
        val KEY_DATASYNC_ENC = stringPreferencesKey("enc_data_sync_id")
        val KEY_AUTH_USER = stringPreferencesKey("auth_user")
        val KEY_ACCOUNT_NAME = stringPreferencesKey("account_name")
        val KEY_ACCOUNT_HANDLE = stringPreferencesKey("account_handle")
        val KEY_AVATAR_URL = stringPreferencesKey("avatar_url")

        val KEY_PLAYER_CFG_JSON = stringPreferencesKey("player_cfg_json")
        val KEY_PLAYER_CFG_URL = stringPreferencesKey("player_cfg_url")
        val KEY_PLAYER_CFG_ETAG = stringPreferencesKey("player_cfg_etag")
        val KEY_PLAYER_CFG_AT_MS = longPreferencesKey("player_cfg_at_ms")
    }

    val sessionFlow: Flow<StoredSessionCredentials> =
        context.metroplaySessionStore.data.map { prefs ->
            StoredSessionCredentials(
                cookie = decryptOrNull(prefs[KEY_COOKIE_ENC]),
                visitorData = decryptOrNull(prefs[KEY_VISITOR_ENC]),
                dataSyncId = decryptOrNull(prefs[KEY_DATASYNC_ENC]),
                authUser = prefs[KEY_AUTH_USER],
                accountName = prefs[KEY_ACCOUNT_NAME] ?: "Guest",
                accountHandle = prefs[KEY_ACCOUNT_HANDLE] ?: "Not signed in",
                avatarUrl = prefs[KEY_AVATAR_URL]
            )
        }

    suspend fun getCredentials(): StoredSessionCredentials = sessionFlow.first()

    suspend fun saveCredentials(credentials: StoredSessionCredentials) {
        val encCookie = credentials.cookie?.takeIf { it.isNotBlank() }?.let(::encryptOrNull)
        val encVisitor = credentials.visitorData?.takeIf { it.isNotBlank() }?.let(::encryptOrNull)
        val encDataSync = credentials.dataSyncId?.takeIf { it.isNotBlank() }?.let(::encryptOrNull)

        context.metroplaySessionStore.edit { prefs ->
            if (encCookie != null) prefs[KEY_COOKIE_ENC] = encCookie else prefs.remove(KEY_COOKIE_ENC)
            if (encVisitor != null) prefs[KEY_VISITOR_ENC] = encVisitor else prefs.remove(KEY_VISITOR_ENC)
            if (encDataSync != null) prefs[KEY_DATASYNC_ENC] = encDataSync else prefs.remove(KEY_DATASYNC_ENC)
            val authU = credentials.authUser?.takeIf { it.isNotBlank() }
            if (authU != null) prefs[KEY_AUTH_USER] = authU else prefs.remove(KEY_AUTH_USER)
            prefs[KEY_ACCOUNT_NAME] = credentials.accountName.ifBlank { "YouTube Music User" }
            prefs[KEY_ACCOUNT_HANDLE] = credentials.accountHandle.ifBlank { "@youtube.music" }
            val avatar = credentials.avatarUrl?.takeIf { it.isNotBlank() }
            if (avatar != null) prefs[KEY_AVATAR_URL] = avatar else prefs.remove(KEY_AVATAR_URL)
        }
    }

    suspend fun updateVisitorData(visitorData: String) {
        if (visitorData.isBlank()) return
        val encVisitor = encryptOrNull(visitorData) ?: return
        context.metroplaySessionStore.edit { prefs ->
            prefs[KEY_VISITOR_ENC] = encVisitor
        }
    }

    suspend fun clearAuthSession() {
        context.metroplaySessionStore.edit { prefs ->
            prefs.remove(KEY_COOKIE_ENC)
            prefs.remove(KEY_DATASYNC_ENC)
            prefs.remove(KEY_AUTH_USER)
            prefs[KEY_ACCOUNT_NAME] = "Guest"
            prefs[KEY_ACCOUNT_HANDLE] = "Not signed in"
            prefs.remove(KEY_AVATAR_URL)
        }
    }

    suspend fun loadPlayerConfigCache(): Triple<String, Long, Pair<String, String>> {
        val prefs = context.metroplaySessionStore.data.first()
        return Triple(
            prefs[KEY_PLAYER_CFG_JSON] ?: "",
            prefs[KEY_PLAYER_CFG_AT_MS] ?: 0L,
            (prefs[KEY_PLAYER_CFG_URL] ?: "") to (prefs[KEY_PLAYER_CFG_ETAG] ?: "")
        )
    }

    suspend fun savePlayerConfigCache(
        json: String,
        cachedAtMs: Long,
        sourceUrl: String,
        etag: String
    ) {
        context.metroplaySessionStore.edit { prefs ->
            prefs[KEY_PLAYER_CFG_JSON] = json
            prefs[KEY_PLAYER_CFG_AT_MS] = cachedAtMs
            prefs[KEY_PLAYER_CFG_URL] = sourceUrl
            prefs[KEY_PLAYER_CFG_ETAG] = etag
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encryptOrNull(plaintext: String): String? {
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ciphertext.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.recoverCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            runCatching { keyStore.deleteEntry(KEYSTORE_ALIAS) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ciphertext.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun decryptOrNull(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }
}
