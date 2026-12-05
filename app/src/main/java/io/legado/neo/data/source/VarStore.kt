package io.legado.neo.data.source

import java.util.concurrent.ConcurrentHashMap

/**
 * 书源变量表：对应 Legado 的 `@put:{key:"规则"}` / `@get:{key}`。
 * 按书源隔离（key = sourceUrl#name），内存级、进程死掉就清空。
 * 跨书源不会串，避免 A 源的 token 被 B 源读到。
 */
object VarStore {

    private val map = ConcurrentHashMap<String, String>()

    fun put(sourceUrl: String, key: String, value: String) {
        map["${sourceUrl.trimEnd('/')}#$key"] = value
    }

    fun get(sourceUrl: String, key: String): String =
        map["${sourceUrl.trimEnd('/')}#$key"].orEmpty()

    fun clear() = map.clear()
}
