package io.legado.neo.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NeoApp : android.app.Application() {

    override fun onCreate() {
        super.onCreate()
        val database = NeoDatabase.get(this)
        scope.launch {
            if (database.bookDao().count() == 0) {
                database.bookDao().upsertAll(LegacySeed.books())
                database.chapterDao().upsertAll(LegacySeed.chapters())
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun database(context: Context): NeoDatabase = NeoDatabase.get(context)
    }
}
