package es.devfeed.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.devfeed.data.NewsRepository
import es.devfeed.domain.Article
import es.devfeed.domain.ArticleRepository
import es.devfeed.domain.Category
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UiState {
    data object Loading : UiState
    data object Error : UiState
    data class Success(
        val articles: List<Article>,
        val hasMore: Boolean,
        val refreshing: Boolean = false,
        val appending: Boolean = false,
        val failed: Boolean = false,
        val failedAppend: Boolean = false
    ) : UiState
}

class FeedViewModel(
    private val repository: ArticleRepository = NewsRepository()
) : ViewModel() {
    private val _state = MutableStateFlow<UiState>(UiState.Loading)
    val state = _state.asStateFlow()
    private val _category = MutableStateFlow(Category.ALL)
    val category = _category.asStateFlow()
    private val _selected = MutableStateFlow<Article?>(null)
    val selected = _selected.asStateFlow()
    private val _excerpt = MutableStateFlow("")
    val excerpt = _excerpt.asStateFlow()
    private var page = 0
    private var request: Job? = null
    private var detail: Job? = null

    init { refresh() }

    fun selectCategory(value: Category) {
        if (value == category.value) return
        _category.value = value
        _state.value = UiState.Loading
        page = 0
        refresh()
    }

    fun open(article: Article) {
        detail?.cancel()
        _excerpt.value = article.description
        _selected.value = article
        detail = viewModelScope.launch {
            try {
                _excerpt.value = repository.excerpt(article)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Sin conexión se mantiene la descripción que ya se está mostrando.
            }
        }
    }

    fun close() {
        detail?.cancel()
        _selected.value = null
    }

    fun refresh() = load(append = false)

    fun nextPage() {
        val current = state.value as? UiState.Success ?: return
        if (current.hasMore && !current.refreshing && !current.appending) load(append = true)
    }

    fun retry() {
        load(append = (state.value as? UiState.Success)?.failedAppend == true)
    }

    private fun load(append: Boolean) {
        request?.cancel()
        val previous = state.value as? UiState.Success
        val target = if (append) page + 1 else 1
        val pending = previous?.copy(refreshing = !append, appending = append, failed = false)
        _state.value = pending ?: UiState.Loading
        request = viewModelScope.launch {
            try {
                val batch = repository.articles(category.value, target)
                val existing = if (append) previous?.articles.orEmpty() else emptyList()
                page = target
                _state.value = UiState.Success(
                    (existing + batch).distinctBy { it.key },
                    hasMore = batch.isNotEmpty()
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.value = pending?.copy(
                    refreshing = false, appending = false, failed = true, failedAppend = append
                ) ?: UiState.Error
            }
        }
    }
}
