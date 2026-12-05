package io.legado.neo.data

import android.app.Application
import android.content.Context
import io.legado.neo.data.source.CookieStore
import io.legado.neo.data.source.SourceRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NeoApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CookieStore.init(this)

        val database = NeoDatabase.get(this)
        scope.launch {
            if (database.bookDao().count() == 0) {
                database.bookDao().upsertAll(LegacySeed.books())
                database.chapterDao().upsertAll(LegacySeed.chapters())
            }
            if (database.sourceDao().count() == 0) {
                database.sourceDao().upsertAll(listOf(SourceRegistry.demo.toEntity()))
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun database(context: Context): NeoDatabase = NeoDatabase.get(context)
    }
}
