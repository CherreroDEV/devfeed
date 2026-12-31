package es.devfeed.data

import es.devfeed.domain.Article
import es.devfeed.domain.Category
import es.devfeed.domain.Source
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsRepositoryTest {
    private fun article(id: Long, source: Source) =
        Article(id, "Título $id", "Autora", null, emptyList(), 0, "", "https://example.com/$id", source)

    private val dev = ArticleSource { _, _ -> listOf(article(1, Source.DEV), article(2, Source.DEV)) }
    private val hackerNews = ArticleSource { _, _ -> listOf(article(1, Source.HACKER_NEWS)) }
    private val broken = ArticleSource { _, _ -> throw IOException("sin conexión") }
    private val slow = ArticleSource { _, _ -> awaitCancellation() }
    private val empty = ArticleSource { _, _ -> emptyList() }

    private fun load(vararg sources: ArticleSource) = runBlocking {
        NewsRepository(sources = sources.toList(), timeoutMillis = 100).articles(Category.ALL, 1)
    }

    @Test
    fun alternatesSourcesWithoutMixingTheirIds() {
        assertEquals(listOf("1", "HACKER_NEWS-1", "2"), load(dev, hackerNews).map { it.key })
    }

    @Test
    fun keepsWorkingWhenASourceFailsOrHangs() {
        assertEquals(listOf("1", "2"), load(broken, dev, slow).map { it.key })
    }

    @Test
    fun failsOnlyWhenThereIsNothingToShow() {
        assertThrows(IOException::class.java) { load(broken, slow) }
        assertThrows(IOException::class.java) { load(broken, empty) }
        assertTrue(load(empty, empty).isEmpty())
    }
}
