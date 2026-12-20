package com.bethub.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Telegram {
    suspend fun send(token: String, chat: String, text: String): String = withContext(Dispatchers.IO) {
        if (token.isBlank() || chat.isBlank()) return@withContext "Add your bot token and chat ID in Settings first."
        try {
            val c = URL("https://api.telegram.org/bot$token/sendMessage").openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            val body = JSONObject().put("chat_id", chat).put("text", text).toString()
            c.outputStream.use { it.write(body.toByteArray()) }
            if (c.responseCode == 200) "Sent"
            else "Telegram said: " + (c.errorStream?.bufferedReader()?.readText() ?: c.responseCode.toString())
        } catch (e: Exception) {
            e.message ?: "Network error"
        }
    }

    /** Chat ID of the last message sent to the bot (press Start on the bot first). */
    suspend fun findChat(token: String): String? = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext null
        try {
            val c = URL("https://api.telegram.org/bot$token/getUpdates").openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 15000
            val txt = c.inputStream.bufferedReader().readText()
            val arr = JSONObject(txt).optJSONArray("result") ?: return@withContext null
            for (i in arr.length() - 1 downTo 0) {
                val chat = arr.getJSONObject(i).optJSONObject("message")?.optJSONObject("chat")
                if (chat != null) return@withContext chat.get("id").toString()
            }
            null
        } catch (e: Exception) {
            null
        }
    }
}
