package es.devfeed.domain

data class Article(
    val id: Long,
    val title: String,
    val author: String,
    val cover: String?,
    val tags: List<String>,
    val minutes: Int,
    val description: String,
    val url: String
)

interface ArticleRepository {
    suspend fun articles(tag: String?, page: Int): List<Article>
}
