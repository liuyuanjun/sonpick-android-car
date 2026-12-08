package com.liuyuanjun.sonpick.data

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.RequiresApi
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed AES-256-GCM credential cipher using AndroidKeyStore.
 *
 * Security Properties:
 * - Primary path (Android API 23+ devices): Uses hardware/TEE-backed `AndroidKeyStore`
 *   AES-256-GCM secret key (`sonpick_webdav_credential_key_v1`) with a unique random 96-bit IV
 *   per encryption call.
 * - Fallback path (Android 5.0/5.1 API 21-22, JVM/Robolectric tests, or broken legacy head-unit Keystore):
 *   Uses a random 256-bit AES key stored strictly in `context.noBackupFilesDir` (excluded from backups).
 * - Transparent legacy migration: Decrypts `"enc_v1:"` ciphertexts and passes through legacy
 *   unencrypted passwords so upgrades are seamless while immediately re-encrypting on save/init.
 */
class CredentialCipher(
  private val context: Context,
  private val sdkInt: Int = Build.VERSION.SDK_INT
) {

  companion object {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "sonpick_webdav_credential_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val FALLBACK_KEY_FILE = ".sonpick_cred_k1"
    const val ENCRYPTED_PREFIX = "enc_v1:"
  }

  private val secureRandom = SecureRandom()

  fun isEncryptedValue(value: String): Boolean {
    return value.startsWith(ENCRYPTED_PREFIX)
  }

  fun encrypt(plaintext: String): String {
    if (plaintext.isEmpty()) return ""
    if (isEncryptedValue(plaintext)) return plaintext

    val key = getOrCreateSecretKey()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    val iv: ByteArray
    val cipherBytes: ByteArray

    if (isAndroidKeyStoreKey(key)) {
      cipher.init(Cipher.ENCRYPT_MODE, key)
      iv = cipher.iv
      cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    } else {
      iv = ByteArray(GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
      cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
      cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    }

    val combined = ByteArray(iv.size + cipherBytes.size)
    System.arraycopy(iv, 0, combined, 0, iv.size)
    System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
    return ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
  }

  fun decrypt(storedValue: String): String {
    if (storedValue.isEmpty()) return ""
    // Legacy plaintext password (pre-encryption upgrade path)
    if (!isEncryptedValue(storedValue)) return storedValue

    return try {
      val payload = storedValue.removePrefix(ENCRYPTED_PREFIX)
      val combined = Base64.decode(payload, Base64.NO_WRAP)
      if (combined.size <= GCM_IV_LENGTH_BYTES) return ""

      val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
      val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)
      val key = getOrCreateSecretKey()
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
      String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    } catch (_: Throwable) {
      ""
    }
  }

  private fun isAndroidKeyStoreKey(key: SecretKey): Boolean {
    return key !is SecretKeySpec
  }

  @RequiresApi(Build.VERSION_CODES.M)
  private fun getOrCreateKeyStoreAesKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) {
      return existing
    }
    val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  @Synchronized
  private fun getOrCreateSecretKey(): SecretKey {
    // 1. Primary: AndroidKeyStore AES-256-GCM key (API 23+ only; isolated to avoid ART VerifyError on API 21-22)
    if (sdkInt >= Build.VERSION_CODES.M && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      try {
        return getOrCreateKeyStoreAesKey()
      } catch (_: Throwable) {
        // Fallback when AndroidKeyStore is unavailable (e.g. Robolectric JVM tests or broken ROM Keystore)
      }
    }

    // 2. Fallback: random 256-bit AES key persisted in noBackupFilesDir (API 21+)
    val dir = try {
      context.noBackupFilesDir ?: context.filesDir
    } catch (_: Throwable) {
      context.filesDir
    }
    val keyFile = File(dir, FALLBACK_KEY_FILE)
    if (keyFile.exists() && keyFile.length() == 32L) {
      return SecretKeySpec(keyFile.readBytes(), "AES")
    }
    val rawKey = ByteArray(32).also { secureRandom.nextBytes(it) }
    try {
      if (!dir.exists()) dir.mkdirs()
      keyFile.writeBytes(rawKey)
      keyFile.setReadable(false, false)
      keyFile.setReadable(true, true)
      keyFile.setWritable(false, false)
      keyFile.setWritable(true, true)
    } catch (_: Throwable) {}
    return SecretKeySpec(rawKey, "AES")
  }
}
