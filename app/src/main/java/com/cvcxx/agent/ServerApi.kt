package com.cvcxx.agent

import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

data class ServerHealth(
    val initialized: Boolean,
    val defaultCredits: Int,
    val users: Int,
    val version: String,
)

data class ServerAccount(val email: String, val credits: Int, val role: String)

data class ServerAuth(val token: String, val account: ServerAccount)

class ServerApi(private val prefs: Prefs) {

    fun health(base: String = prefs.serverUrl): ServerHealth {
        val obj = get("/api/health", base)
        return ServerHealth(
            initialized = obj.optBoolean("initialized", false),
            defaultCredits = obj.optInt("defaultCredits", 400),
            users = obj.optInt("users", 0),
            version = obj.optString("version", "?"),
        )
    }

    fun setup(base: String, adminPassword: String, defaultCredits: Int): ServerAuth =
        authFrom(post("/api/setup", base, JSONObject()
            .put("adminPassword", adminPassword)
            .put("defaultCredits", defaultCredits)))

    fun register(base: String, email: String, password: String): ServerAuth =
        authFrom(post("/api/register", base, JSONObject().put("email", email).put("password", password)))

    fun login(base: String, email: String, password: String): ServerAuth =
        authFrom(post("/api/login", base, JSONObject().put("email", email).put("password", password)))

    fun me(): ServerAccount = accountFrom(get("/api/me").getJSONObject("user"))

    fun spend(tokens: Int): Pair<Int, Int> {
        val obj = post("/api/usage", prefs.serverUrl, JSONObject().put("tokens", tokens))
        return obj.optInt("credits", 0) to obj.optInt("cost", 1)
    }

    fun adminSetDefaultCredits(credits: Int) {
        post("/api/admin/config", prefs.serverUrl, JSONObject().put("defaultCredits", credits))
    }

    fun adminSetUserCredits(email: String, credits: Int): ServerAccount {
        val obj = post("/api/admin/credits", prefs.serverUrl, JSONObject().put("email", email).put("credits", credits))
        return accountFrom(obj.getJSONObject("user"))
    }

    fun adminUsers(): List<ServerAccount> {
        val obj = get("/api/admin/users")
        val arr = obj.optJSONArray("users") ?: return emptyList()
        val out = ArrayList<ServerAccount>()
        for (i in 0 until arr.length()) out.add(accountFrom(arr.getJSONObject(i)))
        return out
    }

    private fun authFrom(obj: JSONObject): ServerAuth {
        val token = obj.optString("token", "")
        if (token.isBlank()) throw ServerError("服务器没有返回 token")
        return ServerAuth(token, accountFrom(obj.getJSONObject("user")))
    }

    private fun accountFrom(obj: JSONObject): ServerAccount = ServerAccount(
        email = obj.optString("email", ""),
        credits = obj.optInt("credits", 0),
        role = obj.optString("role", "user"),
    )

    private fun get(path: String, base: String = prefs.serverUrl): JSONObject =
        request("GET", path, base, null)

    private fun post(path: String, base: String, body: JSONObject): JSONObject =
        request("POST", path, base, body)

    private fun request(method: String, path: String, base: String, body: JSONObject?): JSONObject {
        val root = base.trim().trimEnd('/')
        if (root.isBlank()) throw ServerError("先填服务器地址")
        val conn = (URL(root + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 20000
            setRequestProperty("Accept", "application/json")
            if (prefs.serverToken.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${prefs.serverToken}")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            val obj = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (code !in 200..299) {
                throw ServerError(obj.optString("error", "HTTP $code"))
            }
            return obj
        } finally {
            conn.disconnect()
        }
    }
}

class ServerError(message: String) : Exception(message)
