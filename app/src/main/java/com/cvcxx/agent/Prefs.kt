package com.cvcxx.agent

import android.content.Context
import java.io.File
import java.security.MessageDigest

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("agent_app", Context.MODE_PRIVATE)
    private val app = context.applicationContext

    var baseUrl: String
        get() = sp.getString("base_url", "https://api.openai.com/v1") ?: "https://api.openai.com/v1"
        set(value) = sp.edit().putString("base_url", value.trim().trimEnd('/')).apply()

    var apiKey: String
        get() = sp.getString("api_key", "") ?: ""
        set(value) = sp.edit().putString("api_key", value.trim()).apply()

    var model: String
        get() = sp.getString("model", "gpt-4o-mini") ?: "gpt-4o-mini"
        set(value) = sp.edit().putString("model", value.trim()).apply()

    var email: String
        get() = sp.getString("email", "") ?: ""
        set(value) = sp.edit().putString("email", value.trim()).apply()

    var credits: Int
        get() {
            if (!sp.contains("credits")) {
                sp.edit().putInt("credits", defaultCredits).apply()
                return defaultCredits
            }
            return sp.getInt("credits", defaultCredits)
        }
        set(value) = sp.edit().putInt("credits", value).apply()

    var defaultCredits: Int
        get() = sp.getInt("default_credits", 400)
        set(value) = sp.edit().putInt("default_credits", maxOf(0, value)).apply()

    var serverUrl: String
        get() = sp.getString("server_url", "") ?: ""
        set(value) = sp.edit().putString("server_url", value.trim().trimEnd('/')).apply()

    var serverToken: String
        get() = sp.getString("server_token", "") ?: ""
        set(value) = sp.edit().putString("server_token", value.trim()).apply()

    var serverEmail: String
        get() = sp.getString("server_email", "") ?: ""
        set(value) = sp.edit().putString("server_email", value.trim()).apply()

    var serverRole: String
        get() = sp.getString("server_role", "") ?: ""
        set(value) = sp.edit().putString("server_role", value.trim()).apply()

    var serverCredits: Int
        get() = sp.getInt("server_credits", 0)
        set(value) = sp.edit().putInt("server_credits", maxOf(0, value)).apply()

    var adminPinHash: String
        get() = sp.getString("admin_pin_hash", "") ?: ""
        set(value) = sp.edit().putString("admin_pin_hash", value).apply()

    var adminPinSalt: String
        get() = sp.getString("admin_pin_salt", "") ?: ""
        set(value) = sp.edit().putString("admin_pin_salt", value).apply()

    val hasLocalAdmin: Boolean get() = adminPinHash.isNotBlank()

    fun setLocalAdmin(pin: String) {
        val salt = java.util.UUID.randomUUID().toString().replace("-", "")
        adminPinSalt = salt
        adminPinHash = sha256("$salt:$pin")
    }

    fun verifyLocalAdmin(pin: String): Boolean =
        adminPinHash.isNotBlank() && adminPinHash == sha256("$adminPinSalt:$pin")

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    var ttsSpeed: Float
        get() = sp.getFloat("tts_speed", 1.0f)
        set(value) = sp.edit().putFloat("tts_speed", value).apply()

    val workspace: File
        get() = File(app.filesDir, "workspace").also { it.mkdirs() }

    fun costFor(tokens: Int): Int = maxOf(1, (tokens + 999) / 1000)

    fun spend(tokens: Int): Int {
        val cost = costFor(tokens)
        credits = maxOf(0, credits - cost)
        return cost
    }

    val useServerAccount: Boolean get() = serverToken.isNotBlank() && serverUrl.isNotBlank()

    val availableCredits: Int get() = if (useServerAccount) serverCredits else credits

    fun applyServerAuth(auth: ServerAuth) {
        serverToken = auth.token
        serverEmail = auth.account.email
        serverRole = auth.account.role
        serverCredits = auth.account.credits
        email = auth.account.email
    }

    fun clearServerAuth() {
        serverToken = ""
        serverEmail = ""
        serverRole = ""
        serverCredits = 0
    }

    fun configured(): Boolean = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
}
