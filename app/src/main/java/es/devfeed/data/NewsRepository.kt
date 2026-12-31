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
    private val sources: List<ArticleSource> = listOf(dev, HackerNewsSource(), SpaceflightSource()),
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

    /** DEV solo incluye una frase en el listado; las demás fuentes ya traen todo su texto. */
    override suspend fun excerpt(article: Article): String =
        if (article.source == Source.DEV) dev.excerpt(article.id).ifBlank { article.description }
        else article.description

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
