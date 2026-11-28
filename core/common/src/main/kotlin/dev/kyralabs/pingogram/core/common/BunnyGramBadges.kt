package dev.kyralabs.pingogram.core.common

import android.util.Log
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** bunnyGram badges and verified accounts, loaded from the bunnyGram badge server. */
object BunnyGramBadges {
    private const val TAG = "bunnygram"
    private const val BASE = "https://144-31-34-156.sslip.io:8090/v1"

    private val emojis = ConcurrentHashMap<Long, Long>()
    private val texts = ConcurrentHashMap<Long, String>()
    private val blue = ConcurrentHashMap.newKeySet<Long>()

    fun emoji(userId: Long): Long = emojis[userId] ?: 0L

    fun text(userId: Long): String? = texts[userId]

    fun isBlue(userId: Long): Boolean = blue.contains(userId)

    fun refresh() {
        Thread {
            try {
                val doc = get("$BASE/badges")
                val badges = doc.optJSONArray("badges") ?: JSONArray()
                for (i in 0 until badges.length()) {
                    val row = badges.optJSONObject(i) ?: continue
                    val id = row.optLong("userId")
                    if (id == 0L) continue
                    val emoji = row.optString("emojiId", null)
                    if (!emoji.isNullOrBlank() && emoji != "null") {
                        emoji.toLongOrNull()?.let { emojis[id] = it }
                    }
                    val caption = row.optString("signature", null)
                    if (!caption.isNullOrBlank() && caption != "null") {
                        texts[id] = caption
                    }
                }
                val blueIds = doc.optJSONArray("blueUserIds") ?: JSONArray()
                blue.clear()
                for (i in 0 until blueIds.length()) {
                    blue.add(blueIds.optLong(i))
                }
                Log.d(TAG, "badges=${emojis.size} blue=${blue.size}")
            } catch (t: Throwable) {
                Log.e(TAG, "badge fetch failed", t)
            }
        }.apply { isDaemon = true }.start()
    }

    private fun get(url: String): org.json.JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("Accept", "application/json")
        connection.inputStream.use { stream ->
            val text = stream.bufferedReader(Charsets.UTF_8).readText()
            return org.json.JSONObject(text)
        }
    }
}
