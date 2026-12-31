package es.devfeed.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import es.devfeed.domain.Article
import es.devfeed.domain.Source
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("bookmarks")

class Bookmarks(context: Context) {
    private val store = context.applicationContext.store
    private val gson = Gson()

    val articles = store.data.map { preferences ->
        preferences.asMap().values.map { decode(it as String) }
            .sortedWith(compareByDescending<Article> { it.published }.thenByDescending { it.id })
    }

    // Los marcadores de versiones anteriores no tienen fuente y Gson la deja a null.
    @Suppress("USELESS_ELVIS")
    private fun decode(json: String): Article {
        val article = gson.fromJson(json, Article::class.java)
        return article.copy(source = article.source ?: Source.DEV)
    }

    suspend fun toggle(article: Article) {
        val key = stringPreferencesKey(article.key)
        store.edit { preferences ->
            if (key in preferences) preferences.remove(key)
            else preferences[key] = gson.toJson(article)
        }
    }
}
