package com.cvcxx.agent

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class ToolCall(val id: String, val name: String, val arguments: String)
data class ChatMsg(
    val role: String,
    val content: String,
    val toolCalls: List<ToolCall> = emptyList(),
    val toolCallId: String? = null,
    val name: String? = null,
)
data class EngineResult(val text: String, val tokens: Int, val cost: Int, val toolLog: List<String>)
data class EngineEvent(val kind: String, val text: String)

class ModelApi(private val context: Context, private val prefs: Prefs) {

    private fun toolsJson(): JSONArray {
        val arr = JSONArray()
        fun tool(name: String, desc: String, props: JSONObject, required: List<String>) {
            arr.put(JSONObject().apply {
                put("type", "function")
                put("function", JSONObject().apply {
                    put("name", name)
                    put("description", desc)
                    put("parameters", JSONObject().apply {
                        put("type", "object")
                        put("properties", props)
                        put("required", JSONArray(required))
                    })
                })
            })
        }
        tool("list_files", "列出当前工作区的文件。",
            JSONObject().put("path", JSONObject().put("type", "string").put("description", "相对路径，默认 .")),
            emptyList())
        tool("read_file", "读取工作区里的文本文件。",
            JSONObject().put("path", JSONObject().put("type", "string").put("description", "相对路径")),
            listOf("path"))
        tool("write_file", "写入工作区里的文本文件，会覆盖原文件。",
            JSONObject()
                .put("path", JSONObject().put("type", "string").put("description", "相对路径"))
                .put("content", JSONObject().put("type", "string").put("description", "完整内容")),
            listOf("path", "content"))
        tool("fetch_url", "抓取一个 http/https 网页，返回纯文本片段。",
            JSONObject().put("url", JSONObject().put("type", "string").put("description", "完整 URL")),
            listOf("url"))
        tool("speak_text", "把一段文字用手机系统 TTS 朗读出来，会在后台播放。",
            JSONObject().put("text", JSONObject().put("type", "string").put("description", "要朗读的文字，最多 2000 字")),
            listOf("text"))
        tool("get_time", "获取手机当前日期和时间。", JSONObject(), emptyList())
        return arr
    }

    private fun systemPrompt(): String = """
        你是运行在手机 App 里的执行型助手。你可以真实读写当前工作区文件、抓取网页、朗读文字。
        先做再答，不要编造工具结果。文件路径一律使用工作区相对路径，不允许访问工作区之外。
        回复默认中文，结论先行，简洁。工具执行完再给最终答复。
    """.trimIndent()

    suspend fun run(history: List<ChatMsg>, userText: String, onEvent: (EngineEvent) -> Unit = {}): EngineResult =
        withContext(Dispatchers.IO) {
            val messages = ArrayList<ChatMsg>()
            messages.add(ChatMsg("system", systemPrompt()))
            val trimmed = history.takeLast(12)
            messages.addAll(trimmed)
            messages.add(ChatMsg("user", userText))
            val logs = ArrayList<String>()
            var totalTokens = 0
            var finalText = ""

            for (turn in 0 until 4) {
                onEvent(EngineEvent("status", if (turn == 0) "正在请求模型…" else "正在继续…"))
                val body = JSONObject().apply {
                    put("model", prefs.model)
                    put("messages", messagesToJson(messages))
                    put("tools", toolsJson())
                    put("tool_choice", "auto")
                    put("temperature", 0.3)
                }
                val response = postJson(body)
                val choice = response.optJSONArray("choices")?.optJSONObject(0)
                    ?: throw IllegalError("模型没有返回 choices")
                val message = choice.optJSONObject("message") ?: JSONObject()
                val content = message.optString("content", "")
                val reasoning = message.optString("reasoning_content", "")
                if (reasoning.isNotBlank()) onEvent(EngineEvent("reasoning", reasoning))
                val calls = parseCalls(message.optJSONArray("tool_calls"))
                totalTokens += usageTotal(response)

                if (calls.isEmpty()) {
                    finalText = content.ifBlank { "（模型没有返回文字）" }
                    onEvent(EngineEvent("assistant", finalText))
                    break
                }

                messages.add(ChatMsg("assistant", content, calls))
                if (content.isNotBlank()) onEvent(EngineEvent("assistant", content))
                for (call in calls) {
                    onEvent(EngineEvent("tool", "调用 ${call.name}"))
                    val result = Tools.execute(context, prefs, call.name, call.arguments)
                    logs.add("${call.name}: ${result.take(180)}")
                    messages.add(ChatMsg("tool", result, toolCallId = call.id, name = call.name))
                }
            }
            if (finalText.isBlank()) finalText = "已达到单轮工具调用上限，任务可能没做完。"
            val cost = if (totalTokens > 0) prefs.spend(totalTokens) else 0
            EngineResult(finalText, totalTokens, cost, logs)
        }

    private fun messagesToJson(messages: List<ChatMsg>): JSONArray {
        val arr = JSONArray()
        for (m in messages) {
            arr.put(JSONObject().apply {
                put("role", m.role)
                when {
                    m.role == "tool" -> {
                        put("content", m.content)
                        put("tool_call_id", m.toolCallId ?: "")
                        if (m.name != null) put("name", m.name)
                    }
                    m.toolCalls.isNotEmpty() -> {
                        put("content", m.content)
                        put("tool_calls", JSONArray().apply {
                            m.toolCalls.forEach { call ->
                                put(JSONObject().apply {
                                    put("id", call.id)
                                    put("type", "function")
                                    put("function", JSONObject().apply {
                                        put("name", call.name)
                                        put("arguments", call.arguments)
                                    })
                                })
                            }
                        })
                    }
                    else -> put("content", m.content)
                }
            })
        }
        return arr
    }

    private fun parseCalls(array: JSONArray?): List<ToolCall> {
        if (array == null) return emptyList()
        val out = ArrayList<ToolCall>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val fn = item.optJSONObject("function") ?: continue
            out.add(ToolCall(
                id = item.optString("id", "call_$i"),
                name = fn.optString("name", ""),
                arguments = fn.optString("arguments", "{}"),
            ))
        }
        return out
    }

    private fun usageTotal(response: JSONObject): Int {
        val usage = response.optJSONObject("usage") ?: return 0
        val total = usage.optInt("total_tokens", 0)
        if (total > 0) return total
        return usage.optInt("prompt_tokens", 0) + usage.optInt("completion_tokens", 0)
    }

    private fun postJson(body: JSONObject): JSONObject {
        val url = URL(prefs.baseUrl.trimEnd('/') + "/chat/completions")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 120000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer ${prefs.apiKey}")
            setRequestProperty("Accept", "application/json")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            if (code !in 200..299) {
                throw IllegalError("HTTP $code：${text.take(400)}")
            }
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }
}

class IllegalError(message: String) : Exception(message)
