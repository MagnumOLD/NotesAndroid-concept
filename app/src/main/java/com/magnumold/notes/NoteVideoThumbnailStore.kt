package com.magnumold.notes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** Small in-memory cache for remote video preview images. Downloads never run on the UI thread. */
internal object NoteVideoThumbnailStore {
    private val lock = Any()
    private val bitmaps = mutableMapOf<String, Bitmap>()
    private val requested = mutableSetOf<String>()

    fun get(url: String): Bitmap? = synchronized(lock) { bitmaps[url] }

    fun request(url: String, onComplete: () -> Unit) {
        val shouldStart = synchronized(lock) {
            if (url !in requested) {
                requested += url
                true
            } else false
        }
        if (!shouldStart) return
        Thread({
            var connection: HttpURLConnection? = null
            val bitmap = runCatching {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 7000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "NotesAndroid/1.0")
                }
                connection!!.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            connection?.disconnect()
            if (bitmap != null) synchronized(lock) { bitmaps[url] = bitmap }
            onComplete()
        }, "note-video-thumbnail").start()
    }
    fun requestTitle(videoUrl: String, onComplete: (String?) -> Unit) {
        Thread({
            var connection: HttpURLConnection? = null
            val title = runCatching {
                val encodedUrl = URLEncoder.encode(videoUrl, "UTF-8")
                connection = (URL("https://www.youtube.com/oembed?url=$encodedUrl&format=json")
                    .openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 7000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "NotesAndroid/1.0")
                }
                if (connection!!.responseCode !in 200..299) {
                    null
                } else {
                    connection!!.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        parseOEmbedTitle(reader.readText())
                    }
                }
            }.getOrNull()
            connection?.disconnect()
            onComplete(title)
        }, "note-youtube-title").start()
    }

    internal fun parseOEmbedTitle(payload: String): String? = runCatching {
        JSONObject(payload).optString("title")
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }
    }.getOrNull()

}
