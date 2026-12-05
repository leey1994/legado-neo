package io.legado.neo.data.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/** 书源导入来源：直接粘贴 JSON，或给一个 http(s) 链接现场拉取。 */
object SourceImporter {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            // 订阅合集动辄几 MB，读超时放宽
            .readTimeout(90, TimeUnit.SECONDS)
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
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val plain = gunzipIfNeeded(bytes)
                String(plain, Charsets.UTF_8)
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: Exception) {
            throw SourceException("下载失败", e)
        }
    }

    /** 部分书源站不报 Content-Encoding 却直接回 gzip 字节，按魔数识别。 */
    private fun gunzipIfNeeded(bytes: ByteArray): ByteArray {
        if (bytes.size < 2) return bytes
        if (bytes[0] != 0x1F.toByte() || bytes[1] != 0x8B.toByte()) return bytes
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }.getOrDefault(bytes)
    }
}
