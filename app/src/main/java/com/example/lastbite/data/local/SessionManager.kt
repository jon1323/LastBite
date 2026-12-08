package com.example.lastbite.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.lastbite.data.model.LoginResponse
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionManager(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

    companion object {

        private const val PREF_NAME = "lastbite_session"

        private const val KEY_ALIAS = "lastbite_session_key"

        private const val KEY_ACCESS_TOKEN = "access_token"

        private const val KEY_TOKEN_IV = "token_iv"

        private const val KEY_EXPIRES_AT = "expires_at"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private val sessionLock = Any()
    }

    // 로그인 세션 저장
    fun saveSession(response: LoginResponse) =
        synchronized(sessionLock) {

            require(response.accessToken.isNotBlank())

            require(
                response.tokenType.equals(
                    "Bearer",
                    ignoreCase = true
                )
            )

            require(response.expiresIn > 0)

            val cipher = Cipher.getInstance(TRANSFORMATION)

            cipher.init(
                Cipher.ENCRYPT_MODE,
                getOrCreateSecretKey()
            )

            val encryptedToken = cipher.doFinal(
                response.accessToken.toByteArray(Charsets.UTF_8)
            )

            val encodedToken = Base64.encodeToString(
                encryptedToken,
                Base64.NO_WRAP
            )

            val encodedIv = Base64.encodeToString(
                cipher.iv,
                Base64.NO_WRAP
            )

            val expiresAt =
                System.currentTimeMillis() +
                        response.expiresIn * 1000L

            val saved = preferences.edit()
                .putString(KEY_ACCESS_TOKEN, encodedToken)
                .putString(KEY_TOKEN_IV, encodedIv)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .commit()

            check(saved) {
                "로그인 세션을 저장하지 못했습니다."
            }
        }

    // 유효한 JWT 토큰 조회
    fun getAccessToken(): String? =
        synchronized(sessionLock) {

            val expiresAt =
                preferences.getLong(KEY_EXPIRES_AT, 0L)

            // 만료된 토큰 제거
            if (System.currentTimeMillis() >= expiresAt) {

                clearSession()

                return@synchronized null
            }

            val encryptedToken =
                preferences.getString(KEY_ACCESS_TOKEN, null)
                    ?: return@synchronized null

            val encodedIv =
                preferences.getString(KEY_TOKEN_IV, null)
                    ?: return@synchronized null

            try {

                val cipher =
                    Cipher.getInstance(TRANSFORMATION)

                val iv = Base64.decode(
                    encodedIv,
                    Base64.NO_WRAP
                )

                val parameterSpec =
                    GCMParameterSpec(128, iv)

                cipher.init(
                    Cipher.DECRYPT_MODE,
                    getOrCreateSecretKey(),
                    parameterSpec
                )

                val decryptedToken = cipher.doFinal(
                    Base64.decode(
                        encryptedToken,
                        Base64.NO_WRAP
                    )
                )

                String(
                    decryptedToken,
                    Charsets.UTF_8
                )

            } catch (e: Exception) {

                // 암호화 키 변경 또는 복호화 실패
                clearSession()

                null
            }
        }

    // 로컬 로그인 세션 존재 여부
    fun isLoggedIn(): Boolean {

        return !getAccessToken().isNullOrBlank()
    }

    // 토큰 만료시간 조회
    fun getExpiresAt(): Long {

        return preferences.getLong(
            KEY_EXPIRES_AT,
            0L
        )
    }

    // 로그아웃 및 세션 삭제
    fun clearSession() =
        synchronized(sessionLock) {

            preferences.edit()
                .clear()
                .apply()
        }

    // Android Keystore 암호화 키 조회 또는 생성
    private fun getOrCreateSecretKey(): SecretKey {

        val keyStore =
            KeyStore.getInstance(ANDROID_KEYSTORE)

        keyStore.load(null)

        val existingKey =
            keyStore.getKey(
                KEY_ALIAS,
                null
            ) as? SecretKey

        if (existingKey != null) {

            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        val keySpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(
                KeyProperties.BLOCK_MODE_GCM
            )
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(keySpec)

        return keyGenerator.generateKey()
    }
}