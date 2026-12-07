package com.example.data.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CloudConfig(
  val projectUrl: String,
  val anonKey: String,
  val email: String,
)

interface SecureTokenStore {
  fun saveSession(config: CloudConfig, refreshToken: String)
  fun loadConfig(): CloudConfig?
  fun loadRefreshToken(): String?
  fun updateRefreshToken(refreshToken: String)
  fun updateDatabaseCredentials(projectUrl: String, anonKey: String)
  fun clearSession()
}

class KeystoreTokenStore(context: Context) : SecureTokenStore {
  private val prefs = context.getSharedPreferences("dh_cloud_secure", Context.MODE_PRIVATE)

  override fun saveSession(config: CloudConfig, refreshToken: String) {
    prefs.edit()
      .putString(KEY_URL, config.projectUrl)
      .putString(KEY_ANON, config.anonKey)
      .putString(KEY_EMAIL, config.email)
      .putString(KEY_REFRESH_ENC, encrypt(refreshToken))
      .apply()
  }

  override fun loadConfig(): CloudConfig? {
    val url = prefs.getString(KEY_URL, null) ?: return null
    val anon = prefs.getString(KEY_ANON, null) ?: return null
    val email = prefs.getString(KEY_EMAIL, null) ?: ""
    return CloudConfig(projectUrl = url, anonKey = anon, email = email)
  }

  override fun loadRefreshToken(): String? {
    val enc = prefs.getString(KEY_REFRESH_ENC, null) ?: return null
    return runCatching { decrypt(enc) }.getOrNull()
  }

  override fun updateRefreshToken(refreshToken: String) {
    prefs.edit().putString(KEY_REFRESH_ENC, encrypt(refreshToken)).apply()
  }

  override fun updateDatabaseCredentials(projectUrl: String, anonKey: String) {
    val current = loadConfig()
    val email = current?.email ?: ""
    val refreshToken = loadRefreshToken() ?: ""
    saveSession(CloudConfig(projectUrl = projectUrl, anonKey = anonKey, email = email), refreshToken)
  }

  override fun clearSession() {
    prefs.edit().clear().apply()
  }

  private fun getOrCreateKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    gen.init(spec)
    return gen.generateKey()
  }

  private fun encrypt(plainText: String): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
    val combined = ByteArray(1 + iv.size + ciphertext.size)
    combined[0] = iv.size.toByte()
    System.arraycopy(iv, 0, combined, 1, iv.size)
    System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
    return Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  private fun decrypt(encoded: String): String {
    val combined = Base64.decode(encoded, Base64.NO_WRAP)
    val ivLen = combined[0].toInt() and 0xFF
    val iv = combined.copyOfRange(1, 1 + ivLen)
    val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
    return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
  }

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "dh_refresh_token_aes_key"
    private const val KEY_URL = "project_url"
    private const val KEY_ANON = "anon_key"
    private const val KEY_EMAIL = "shop_email"
    private const val KEY_REFRESH_ENC = "refresh_token_enc"
  }
}
