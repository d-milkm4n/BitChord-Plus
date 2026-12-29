package com.music.bitchord.data

import com.music.bitchord.data.settings.AppSettings
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fork v11.5 Smart Search, optional Gemini layer. The user's own free
 * AI Studio key, stored encrypted on the phone, turns a spoken-style
 * phrase ("algo triste de los 2000") into one plain music search
 * query; the app then searches with its normal engine and the local
 * Smart Search ordering on top. Only the typed phrase is sent. Any
 * failure — no key, bad key, no network — returns null and the plain
 * search runs exactly as before.
 */
object GeminiSearch {

    private const val MODEL = "gemini-2.5-flash"
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    /** True when the text reads like a request, not a name or title. */
    fun looksLikePhrase(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.split(Regex("\\s+")).size >= 5) return true
        val hints = listOf(
            "ponme", "pon ", "busca", "quiero", "algo ", "canciones para",
            "musica para", "música para", "como las de", "parecido a",
            "play ", "find ", "something ", "songs for", "music for",
            "like ", "para entrenar", "para estudiar", "para dormir",
        )
        return hints.any { q.contains(it) }
    }

    suspend fun toSearchQuery(phrase: String): String? {
        val key = AppSettings.geminiApiKey.value.trim()
        if (key.isEmpty()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    "Convert this music request into ONE search query " +
                                        "for YouTube Music that finds better results than " +
                                        "the request itself: name the genre/mood/era in " +
                                        "English plus 2-3 representative well-known artists " +
                                        "or songs. Example: 'canciones tristes de los 2000' -> " +
                                        "'sad 2000s ballads Evanescence Coldplay James Blunt'. " +
                                        "Reply with ONLY the query, no quotes, no explanation. " +
                                        "Request: " + phrase,
                                ),
                            ),
                        ),
                    ),
                ).put(
                    "generationConfig",
                    JSONObject().put("temperature", 0.2).put("maxOutputTokens", 256)
                        // Fork v12.1: without this, the model's thinking
                        // ate the 40-token budget and replies came back
                        // empty — Gemini silently never acted.
                        .put("thinkingConfig", JSONObject().put("thinkingBudget", 0)),
                )
                val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", key)
                }
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
                if (connection.responseCode !in 200..299) {
                    android.util.Log.w("GeminiSearch", "HTTP ${connection.responseCode}")
                    return@runCatching null
                }
                val text = connection.inputStream.bufferedReader().readText()
                val reply = JSONObject(text)
                    .optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                    ?.optJSONObject(0)?.optString("text")
                    ?.trim()?.trim('"', '\'')
                reply?.takeIf { it.isNotBlank() && it.length <= 120 }
            }.getOrNull()
        }
    }
}
