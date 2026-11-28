package com.cvcxx.agent

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Tools {
    fun execute(context: Context, prefs: Prefs, name: String, argsJson: String): String {
        return try {
            val args = if (argsJson.isBlank()) JSONObject() else JSONObject(argsJson)
            when (name) {
                "list_files" -> listFiles(prefs, args.optString("path", "."))
                "read_file" -> readFile(prefs, args.optString("path", ""))
                "write_file" -> writeFile(prefs, args.optString("path", ""), args.optString("content", ""))
                "fetch_url" -> fetchUrl(args.optString("url", ""))
                "speak_text" -> speak(context, args.optString("text", ""))
                "get_time" -> SimpleDateFormat("yyyy-MM-dd HH:mm:ss EEEE", Locale.CHINA).format(Date())
                else -> "ERROR: 未知工具 $name"
            }
        } catch (e: Exception) {
            "ERROR: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun resolve(root: File, rel: String): File {
        val clean = rel.trim().ifBlank { "." }
        val file = File(root, clean).canonicalFile
        val base = root.canonicalFile
        if (file != base && !file.path.startsWith(base.path + File.separator)) {
            throw IllegalArgumentException("路径越界：只能操作工作区内的文件")
        }
        return file
    }

    private fun listFiles(prefs: Prefs, path: String): String {
        val dir = resolve(prefs.workspace, path)
        if (!dir.exists()) return "目录不存在：$path"
        if (!dir.isDirectory) return "不是目录：$path"
        val items = dir.listFiles()?.sortedBy { it.name }?.take(200) ?: return "（空）"
        if (items.isEmpty()) return "（空）"
        return items.joinToString("\n") { f ->
            val kind = if (f.isDirectory) "目录" else "${f.length()} B"
            "${f.name}  [$kind]"
        }
    }

    private fun readFile(prefs: Prefs, path: String): String {
        if (path.isBlank()) return "ERROR: path 不能为空"
        val file = resolve(prefs.workspace, path)
        if (!file.isFile) return "文件不存在：$path"
        if (file.length() > 200_000) return "文件太大（${file.length()} B），先分段读取"
        val text = file.readText()
        return text.take(100_000)
    }

    private fun writeFile(prefs: Prefs, path: String, content: String): String {
        if (path.isBlank()) return "ERROR: path 不能为空"
        val file = resolve(prefs.workspace, path)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return "已写入 ${file.length()} B：${file.relativeTo(prefs.workspace).path}"
    }

    private fun fetchUrl(urlText: String): String {
        if (!urlText.startsWith("http://") && !urlText.startsWith("https://")) {
            return "ERROR: 只支持 http/https"
        }
        val conn = (URL(urlText).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 30000
            setRequestProperty("User-Agent", "AgentApp/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) return "ERROR: HTTP $code"
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val text = raw
                .replace(Regex("(?is)<script.*?</script>"), " ")
                .replace(Regex("(?is)<style.*?</style>"), " ")
                .replace(Regex("(?s)<[^>]+>"), " ")
                .replace(Regex("[ \\t\\r\\n]+"), " ")
                .trim()
            return "HTTP $code，${raw.length} 字符\n${text.take(12000)}"
        } finally {
            conn.disconnect()
        }
    }

    private fun speak(context: Context, text: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return "ERROR: text 不能为空"
        if (clean.length > 2000) return "ERROR: 一次最多 2000 字"
        TtsService.speak(context, clean, 1.0f)
        return "已开始朗读：${clean.take(80)}"
    }
}
