package io.legado.neo.data.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** 书源导入来源：直接粘贴 JSON，或给一个 http(s) 链接现场拉取。 */
object SourceImporter {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun load(text: String): String = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return@withContext trimmed
        }
        val request = Request.Builder()
            .url(trimmed)
            .header("User-Agent", UA)
            .header("Accept", "application/json, text/plain, */*")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw SourceException("HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: Exception) {
            throw SourceException("下载失败", e)
        }
    }
}
