package es.devfeed.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import es.devfeed.data.Bookmarks
import es.devfeed.domain.Article
import java.io.IOException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarkViewModel(application: Application) : AndroidViewModel(application) {
    private val bookmarks = Bookmarks(application)
    val saved = bookmarks.articles
        .catch { error ->
            if (error !is IOException) throw error
            showError()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggle(article: Article) {
        viewModelScope.launch {
            try {
                bookmarks.toggle(article)
            } catch (error: IOException) {
                showError()
            }
        }
    }

    private fun showError() {
        Toast.makeText(getApplication(), "Error al acceder a Leer después", Toast.LENGTH_SHORT).show()
    }
}
