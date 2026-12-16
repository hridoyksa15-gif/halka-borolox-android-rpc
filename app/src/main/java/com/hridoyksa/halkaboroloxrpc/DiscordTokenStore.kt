package com.hridoyksa.halkaboroloxrpc

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object DiscordTokenStore {

    private const val PREFS = "discord_secure_tokens"
    private const val KEY_ALIAS = "halka_discord_token_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getKey())

        val encrypted = cipher.doFinal(
            value.toByteArray(Charsets.UTF_8)
        )

        val combined = ByteBuffer.allocate(
            cipher.iv.size + encrypted.size
        ).put(cipher.iv).put(encrypted).array()

        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val combined = Base64.decode(value, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(combined)

        val iv = ByteArray(12)
        buffer.get(iv)

        val encrypted = ByteArray(buffer.remaining())
        buffer.get(encrypted)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getKey(),
            GCMParameterSpec(128, iv)
        )

        return String(
            cipher.doFinal(encrypted),
            Charsets.UTF_8
        )
    }

    @Synchronized
    fun save(
        context: Context,
        accessToken: String,
        refreshToken: String,
        expiresIn: Int,
        tokenType: Int
    ): Boolean {
        if (accessToken.isBlank() || refreshToken.isBlank()) {
            return false
        }

        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

            val expiry = System.currentTimeMillis() +
                expiresIn.coerceAtLeast(0) * 1000L

            prefs.edit()
                .putString("access", encrypt(accessToken))
                .putString("refresh", encrypt(refreshToken))
                .putLong("expiry", expiry)
                .putInt("token_type", tokenType)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun load(context: Context): Map<String, Any>? {
        return try {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

            val access = prefs.getString("access", null) ?: return null
            val refresh = prefs.getString("refresh", null) ?: return null

            mapOf(
                "access" to decrypt(access),
                "refresh" to decrypt(refresh),
                "expiry" to prefs.getLong("expiry", 0L),
                "token_type" to prefs.getInt("token_type", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}
