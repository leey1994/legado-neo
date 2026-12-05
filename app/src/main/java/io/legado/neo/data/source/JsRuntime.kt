package io.legado.neo.data.source

import android.util.Log
import com.google.gson.JsonParser
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * 书源规则里的 `@js:` / `{{...}}` 执行器。基于 Rhino（纯解释模式，Android 上不能生成字节码）。
 *
 * 只实现书源作者最常用的一层 Java 接口（ajax / get / post / base64 / md5 / timeFormat），
 * 不追求完整复刻 Legado 的 JS 沙箱；调用不到的函数返回 null，规则降级为空串而不是崩溃。
 */
object JsRuntime {

    /** 一次规则求值的上下文：当前结果、关键字、页码、书源身份。 */
    data class Env(
        val baseUrl: String = "",
        val result: String = "",
        val key: String = "",
        val page: Int = 1,
        val sourceName: String = "",
        val sourceUrl: String = "",
        val book: Map<String, String> = emptyMap()
    )

    private const val TAG = "JsRuntime"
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

    private val INTERPOLATION = Regex("\\{\\{(.+?)\\}\\}")

    fun eval(script: String, env: Env): String {
        val code = script.trim()
        if (code.isEmpty()) return ""
        return try {
            val cx = Context.enter()
            try {
                // Android 没有字节码生成能力，必须走解释模式
                cx.optimizationLevel = -1
                val scope = cx.initStandardObjects()
                bind(scope, cx, env)
                val value = cx.evaluateString(scope, code, "legado-rule", 1, null)
                Context.toString(value)
            } finally {
                Context.exit()
            }
        } catch (e: Throwable) {
            Log.d(TAG, "js failed: ${e.message} | $code")
            ""
        }
    }

    /** 把 `{{表达式}}` 替换成求值结果；表达式里可用 key / page / baseUrl / source。 */
    fun interpolate(text: String, env: Env): String {
        if (!text.contains("{{")) return text
        return INTERPOLATION.replace(text) { match ->
            eval(match.groupValues[1], env)
        }
    }

    private fun bind(scope: Scriptable, cx: Context, env: Env) {
        ScriptableObject.putProperty(scope, "key", env.key)
        ScriptableObject.putProperty(scope, "page", env.page)
        ScriptableObject.putProperty(scope, "baseUrl", env.baseUrl)
        ScriptableObject.putProperty(scope, "result", env.result)

        val book = cx.newObject(scope)
        env.book.forEach { (k, v) -> ScriptableObject.putProperty(book, k, v) }
        ScriptableObject.putProperty(scope, "book", book)

        val source = cx.newObject(scope)
        ScriptableObject.putProperty(source, "bookSourceUrl", env.sourceUrl)
        ScriptableObject.putProperty(source, "bookSourceName", env.sourceName)
        ScriptableObject.putProperty(source, "getKey", fn { null })
        ScriptableObject.putProperty(scope, "source", source)

        // cookie 目前不持久化（未做 CookieJar），先给一个空实现避免规则报错
        val cookie = cx.newObject(scope)
        ScriptableObject.putProperty(cookie, "getCookie", fn { _ -> "" })
        ScriptableObject.putProperty(cookie, "setCookie", fn { null })
        ScriptableObject.putProperty(scope, "cookie", cookie)

        ScriptableObject.putProperty(scope, "java", javaBridge(cx, scope))
    }

    private fun javaBridge(cx: Context, scope: Scriptable): Scriptable {
        val bridge = cx.newObject(scope)
        fun put(name: String, body: (Array<out Any?>) -> Any?) {
            ScriptableObject.putProperty(bridge, name, fn(body))
        }

        put("ajax") { args -> httpGet(arg(args, 0)) }
        put("get") { args -> httpGet(arg(args, 0)) }
        put("post") { args -> httpPost(arg(args, 0), arg(args, 1)) }
        put("base64Encode") { args ->
            Base64.getEncoder().encodeToString(arg(args, 0).toByteArray(Charsets.UTF_8))
        }
        put("base64Decode") { args ->
            runCatching {
                String(Base64.getDecoder().decode(arg(args, 0)), Charsets.UTF_8)
            }.getOrDefault("")
        }
        put("md5Encode") { args ->
            MessageDigest.getInstance("MD5")
                .digest(arg(args, 0).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }
        put("timeFormat") { args ->
            val millis = arg(args, 0).toLongOrNull() ?: 0L
            val pattern = arg(args, 1).ifEmpty { "yyyy/MM/dd HH:mm" }
            runCatching { SimpleDateFormat(pattern).format(Date(millis)) }.getOrDefault("")
        }
        put("htmlFormat") { args ->
            org.jsoup.Jsoup.parse(arg(args, 0)).text()
        }
        put("urlEncode") { args ->
            java.net.URLEncoder.encode(arg(args, 0), "UTF-8")
        }
        put("log") { args ->
            Log.d(TAG, arg(args, 0))
            null
        }
        return bridge
    }

    private fun httpGet(url: String): String {
        if (url.isEmpty()) return ""
        return runCatching {
            val request = Request.Builder().url(url).header("User-Agent", UA).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.bytes() ?: ByteArray(0)
                String(gunzip(body), Charsets.UTF_8)
            }
        }.getOrDefault("")
    }

    private fun httpPost(url: String, payload: String): String {
        if (url.isEmpty()) return ""
        return runCatching {
            val body = if (payload.contains("=") && !payload.trimStart().startsWith("{")) {
                val form = FormBody.Builder()
                payload.split("&").map { it.split("=", limit = 2) }.forEach { pair ->
                    if (pair.size == 2) form.add(pair[0], pair[1])
                }
                form.build()
            } else {
                payload.toRequestBody("text/plain; charset=utf-8".toMediaType())
            }
            val request = Request.Builder().url(url).header("User-Agent", UA).post(body).build()
            client.newCall(request).execute().use { response ->
                String(gunzip(response.body?.bytes() ?: ByteArray(0)), Charsets.UTF_8)
            }
        }.getOrDefault("")
    }

    private fun gunzip(bytes: ByteArray): ByteArray {
        if (bytes.size < 2) return bytes
        if (bytes[0] != 0x1F.toByte() || bytes[1] != 0x8B.toByte()) return bytes
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }.getOrDefault(bytes)
    }

    /** 把 JSON 原文包成 JS 对象字面量，供 `$.` / `JSON.parse` 类规则使用。 */
    fun asJsonLiteral(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return "{}"
        return runCatching {
            JsonParser.parseString(text)
            text
        }.getOrDefault("{}")
    }

    private fun arg(args: Array<out Any?>, index: Int): String {
        val value = args.getOrNull(index) ?: return ""
        return when (value) {
            is Double -> if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
            else -> Context.toString(value)
        }
    }

    private fun fn(body: (Array<out Any?>) -> Any?): BaseFunction =
        object : BaseFunction() {
            override fun call(
                cx: Context,
                scope: Scriptable,
                thisObj: Scriptable?,
                args: Array<out Any?>
            ): Any? = body(args)

            override fun getFunctionName(): String = "legado"
        }

    private class LambdaFunction(private val body: (Array<out Any?>) -> Any?) : BaseFunction() {
        override fun call(
            cx: Context,
            scope: Scriptable,
            thisObj: Scriptable?,
            args: Array<out Any?>
        ): Any? = body(args)

        override fun getFunctionName(): String = "legado"
    }
}
