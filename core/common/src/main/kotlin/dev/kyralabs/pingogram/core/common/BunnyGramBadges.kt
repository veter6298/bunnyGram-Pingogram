package dev.kyralabs.pingogram.core.common

import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Logger

/** bunnyGram badges and verified accounts, loaded from the bunnyGram badge server. */
object BunnyGramBadges {
    private const val BASE = "https://144-31-34-156.sslip.io:8090/v1"
    private val log = Logger.getLogger("bunnygram")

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
                for (row in objectsOf("badges", doc)) {
                    val id = number(row, "userId") ?: continue
                    val emoji = string(row, "emojiId")
                    if (!emoji.isNullOrBlank() && emoji != "null") {
                        emoji.toLongOrNull()?.let { emojis[id] = it }
                    }
                    val caption = string(row, "signature")
                    if (!caption.isNullOrBlank() && caption != "null") {
                        texts[id] = caption
                    }
                }
                blue.clear()
                for (value in valuesOf("blueUserIds", doc)) {
                    value.toLongOrNull()?.let { blue.add(it) }
                }
                log.info("badges=${emojis.size} blue=${blue.size}")
            } catch (t: Throwable) {
                log.warning("badge fetch failed: ${t.message}")
            }
        }.apply { isDaemon = true }.start()
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.setRequestProperty("Accept", "application/json")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun arrayBody(name: String, src: String): String? {
        val key = "\"$name\""
        val keyAt = src.indexOf(key)
        if (keyAt < 0) return null
        val from = src.indexOf('[', keyAt + key.length)
        if (from < 0) return null
        val to = src.indexOf(']', from)
        if (to < 0) return null
        return src.substring(from + 1, to)
    }

    private fun objectsOf(name: String, src: String): List<String> {
        val body = arrayBody(name, src) ?: return emptyList()
        return body.split("},{").map { it.trim().trim('{', '}') }
    }

    private fun valuesOf(name: String, src: String): List<String> {
        val body = arrayBody(name, src) ?: return emptyList()
        return body.split(',').map { it.trim().trim('"') }
    }

    private fun string(obj: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"")
        return regex.find(obj)?.groupValues?.get(1)
    }

    private fun number(obj: String, key: String): Long? {
        val regex = Regex("\"$key\"\\s*:\\s*(-?\\d+)")
        return regex.find(obj)?.groupValues?.get(1)?.toLongOrNull()
    }
}
