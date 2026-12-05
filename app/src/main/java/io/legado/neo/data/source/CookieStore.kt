package io.legado.neo.data.source

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * 持久化 Cookie：按 host 存 `name=value` 到 SharedPreferences。
 *
 * 书源里的 `loginUrl`、`{{cookie.getCookie('https://x.com')}}`、需要登录才能搜的站，
 * 都靠它把第一次响应里的 Set-Cookie 存下来、后续请求自动带上。
 * 不做完整 RFC 匹配（不区分 path / 过期时间、不处理父域名），
 * 对书源场景够用：同一 host 内的 cookie 全量透传。
 */
object CookieStore : CookieJar {

    private const val PREFS = "neo_cookies"
    private const val SEP = "\u0001"

    private var prefs: SharedPreferences? = null

    /** 内存缓存，避免每次请求都读一次 SharedPreferences。 */
    private val cache = ConcurrentHashMap<String, Map<String, String>>()

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host
        val merged = load(host).toMutableMap()
        cookies.forEach { cookie ->
            if (cookie.value.isNotEmpty()) merged[cookie.name] = cookie.value
        }
        persist(host, merged)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        load(url.host).mapNotNull { (name, value) ->
            runCatching {
                Cookie.Builder()
                    .domain(url.host)
                    .path("/")
                    .name(name)
                    .value(value)
                    .build()
            }.getOrNull()
        }

    /** 给 `{{cookie.getCookie('url')}}` 用：直接返回 Cookie 头字符串。 */
    fun header(url: String): String {
        val host = hostOf(url) ?: return ""
        return load(host).entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /** 给 `cookie.setCookie(url, 'a=1; b=2')` 用。 */
    fun setCookie(url: String, raw: String) {
        val host = hostOf(url) ?: return
        if (raw.isBlank()) return
        val merged = load(host).toMutableMap()
        raw.split(';', ',').map { it.trim() }.filter { it.contains('=') }.forEach { pair ->
            val index = pair.indexOf('=')
            if (index > 0) {
                val name = pair.substring(0, index).trim()
                val value = pair.substring(index + 1).trim()
                if (name.isNotEmpty()) merged[name] = value
            }
        }
        persist(host, merged)
    }

    fun clear() {
        cache.clear()
        prefs?.edit()?.clear()?.apply()
    }

    private fun hostOf(url: String): String? = runCatching { URL(url).host }.getOrNull()

    private fun load(host: String): Map<String, String> {
        cache[host]?.let { return it }
        val store = prefs ?: return emptyMap()
        val raw = store.getString("h_$host", "").orEmpty()
        val map = if (raw.isBlank()) emptyMap() else raw.split(SEP).mapNotNull { item ->
            val index = item.indexOf('=')
            if (index <= 0) null else item.substring(0, index) to item.substring(index + 1)
        }.toMap()
        cache[host] = map
        return map
    }

    private fun persist(host: String, map: Map<String, String>) {
        cache[host] = map
        prefs?.edit()
            ?.putString("h_$host", map.entries.joinToString(SEP) { "${it.key}=${it.value}" })
            ?.apply()
    }
}
