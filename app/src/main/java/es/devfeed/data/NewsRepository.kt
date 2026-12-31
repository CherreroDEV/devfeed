package es.devfeed.data

import es.devfeed.domain.Article
import es.devfeed.domain.ArticleRepository
import es.devfeed.domain.Category
import es.devfeed.domain.Source
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

class NewsRepository(
    private val dev: DevSource = DevSource(),
    private val hackerNews: HackerNewsSource = HackerNewsSource(),
    private val sources: List<ArticleSource> = listOf(dev, hackerNews, SpaceflightSource()),
    private val timeoutMillis: Long = 6_000
) : ArticleRepository {

    override suspend fun articles(category: Category, page: Int): List<Article> = coroutineScope {
        val batches = sources.map { source ->
            async { load(source, category, page) }
        }.awaitAll()
        val articles = interleave(batches.filterNotNull())
        // Solo es un error si no hay nada que enseñar y alguna fuente ha fallado.
        if (articles.isEmpty() && null in batches) throw IOException("No hay fuentes disponibles")
        articles
    }

    /** Spaceflight News ya trae su resumen completo en el listado; las otras fuentes piden más texto. */
    override suspend fun excerpt(article: Article): String = when (article.source) {
        Source.DEV -> dev.excerpt(article.id).ifBlank { article.description }
        Source.HACKER_NEWS -> hackerNews.excerpt(article)
        Source.SPACEFLIGHT -> article.description
    }

    /** Devuelve null si la fuente falla o supera el tiempo límite, sin afectar a las demás. */
    private suspend fun load(source: ArticleSource, category: Category, page: Int): List<Article>? =
        try {
            withTimeoutOrNull(timeoutMillis) { source.articles(category, page) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            null
        }

    /** Alterna las fuentes para que ninguna ocupe sola el principio de la lista. */
    private fun interleave(batches: List<List<Article>>): List<Article> =
        (0 until (batches.maxOfOrNull { it.size } ?: 0)).flatMap { index ->
            batches.mapNotNull { it.getOrNull(index) }
        }
}
