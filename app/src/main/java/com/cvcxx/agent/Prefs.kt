package com.cvcxx.agent

import android.content.Context
import java.io.File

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
                sp.edit().putInt("credits", 400).apply()
                return 400
            }
            return sp.getInt("credits", 400)
        }
        set(value) = sp.edit().putInt("credits", value).apply()

    var ttsSpeed: Float
        get() = sp.getFloat("tts_speed", 1.0f)
        set(value) = sp.edit().putFloat("tts_speed", value).apply()

    val workspace: File
        get() = File(app.filesDir, "workspace").also { it.mkdirs() }

    fun spend(tokens: Int): Int {
        val cost = maxOf(1, (tokens + 999) / 1000)
        credits = maxOf(0, credits - cost)
        return cost
    }

    fun configured(): Boolean = apiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
}
