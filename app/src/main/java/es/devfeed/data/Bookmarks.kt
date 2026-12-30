package es.devfeed.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import es.devfeed.domain.Article
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("bookmarks")

class Bookmarks(context: Context) {
    private val store = context.applicationContext.store
    private val gson = Gson()

    val articles = store.data.map { preferences ->
        preferences.asMap().values.map { gson.fromJson(it as String, Article::class.java) }
            .sortedByDescending { it.id }
    }

    suspend fun toggle(article: Article) {
        val key = stringPreferencesKey(article.id.toString())
        store.edit { preferences ->
            if (key in preferences) preferences.remove(key)
            else preferences[key] = gson.toJson(article)
        }
    }
}
