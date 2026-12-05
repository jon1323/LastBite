package com.example.lastbite.ui.login

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Local demo only; replace with server authentication before production.
internal object DemoAuthStore {
    data class Profile(val name: String, val email: String, val role: String)
    private fun prefs(context: Context) = context.getSharedPreferences("eh_demo_auth", Context.MODE_PRIVATE)
    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun hash(password: String, salt: ByteArray, algorithm: String): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, if (algorithm.endsWith("SHA1")) 1300000 else 600000, 256)
        return try { SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    private fun account(context: Context, email: String): JSONObject? =
        prefs(context).getString("account:$email", null)?.let { JSONObject(it) }
    @Synchronized fun register(context: Context, name: String, email: String, password: String, role: String): Boolean {
        if (account(context, email) != null) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val algorithm = if (android.os.Build.VERSION.SDK_INT >= 26) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val data = JSONObject().put("algorithm", algorithm).put("name", name).put("role", role)
            .put("salt", encode(salt)).put("hash", encode(hash(password, salt, algorithm)))
        return prefs(context).edit().putString("account:$email", data.toString()).commit()
    }
    private var active: Profile? = null
    fun login(context: Context, email: String, password: String): String? {
        val data = account(context, email) ?: return null
        val salt = Base64.decode(data.getString("salt"), Base64.NO_WRAP)
        if (!MessageDigest.isEqual(hash(password, salt, data.getString("algorithm")), Base64.decode(data.getString("hash"), Base64.NO_WRAP))) return null
        val role = data.getString("role")
        active = Profile(data.getString("name"), email, role)
        return role
    }
    fun current(): Profile? = active
    fun logout() { active = null }
}
