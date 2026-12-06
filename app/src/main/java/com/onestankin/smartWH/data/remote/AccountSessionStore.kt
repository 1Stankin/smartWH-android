package com.onestankin.smartWH.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class EmployeeSession(
    val server: String,
    val name: String,
    val token: String,
    val login: String,
    val role: String,
    // До появления метаданных сеанса срок знал только сервер. Такой токен проверяет HTTP 401.
    val expiresAt: Long?,
) {
    fun expiredAt(now: Long): Boolean = expiresAt != null && expiresAt <= now
}

/** Only the ciphertext is written to app storage. The key stays in Android Keystore. */
internal class AccountSessionStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "employee-session"))
    private val alias = "smartwh.employee.session"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun read(): EmployeeSession? {
        if (!file.baseFile.exists()) return null
        return try {
            val bytes = file.readFully()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
            val json = JSONObject(String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8))
            EmployeeSession(
                json.getString("server"), json.getString("name"), json.getString("token"),
                json.optString("login"), json.optString("role"),
                if (json.has("expiresAt")) json.getLong("expiresAt") else null,
            )
        } catch (_: Exception) {
            clear()
            null
        }
    }

    fun write(session: EmployeeSession) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == IV_BYTES)
        val json = JSONObject().put("server", session.server).put("name", session.name).put("token", session.token)
        json.put("login", session.login).put("role", session.role).put("expiresAt", session.expiresAt)
        val bytes = cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun clear() = file.delete()

    private companion object {
        const val IV_BYTES = 12
    }
}
