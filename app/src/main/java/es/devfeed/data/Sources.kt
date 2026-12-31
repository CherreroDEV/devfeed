package es.devfeed.data

import com.google.gson.annotations.SerializedName
import es.devfeed.domain.Article
import es.devfeed.domain.Category
import es.devfeed.domain.Source
import java.time.Instant
import java.time.format.DateTimeParseException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

fun interface ArticleSource {
    /** Las páginas empiezan en 1. Una fuente sin contenido para la categoría devuelve una lista vacía. */
    suspend fun articles(category: Category, page: Int): List<Article>
}

private inline fun <reified T> api(baseUrl: String): T = Retrofit.Builder()
    .baseUrl(baseUrl)
    .addConverterFactory(GsonConverterFactory.create())
    .build()
    .create(T::class.java)

private fun epochSeconds(date: String?): Long = try {
    date?.let { Instant.parse(it).epochSecond } ?: 0
} catch (error: DateTimeParseException) {
    0
}

// Dev.to

private interface DevApi {
    @GET("articles")
    suspend fun articles(
        @Query("tag") tag: String?,
        @Query("page") page: Int,
        @Query("per_page") size: Int = 20
    ): List<DevArticleDto>

    @GET("articles/{id}")
    suspend fun article(@Path("id") id: Long): DevDetailDto
}

private data class DevDetailDto(@SerializedName("body_markdown") val body: String?)

private data class DevUserDto(val name: String?, val username: String?)

private data class DevArticleDto(
    val id: Long,
    val title: String?,
    val user: DevUserDto?,
    @SerializedName("cover_image") val cover: String?,
    @SerializedName("tag_list") val tags: List<String>?,
    @SerializedName("reading_time_minutes") val minutes: Int,
    @SerializedName("published_at") val published: String?,
    val description: String?,
    val url: String?
) {
    fun toDomain(): Article? {
        if (title == null || url == null) return null
        val author = user?.name.orEmpty().ifBlank { user?.username.orEmpty() }
        return Article(
            id, title, author, cover, tags.orEmpty(), minutes, description.orEmpty(), url,
            Source.DEV, epochSeconds(published)
        )
    }
}

class DevSource : ArticleSource {
    private val api = api<DevApi>("https://dev.to/api/")

    override suspend fun articles(category: Category, page: Int): List<Article> {
        val tag = when (category) {
            Category.ALL -> null
            Category.KOTLIN -> "kotlin"
            Category.ANDROID -> "android"
            Category.AI -> "ai"
            Category.WEB -> "webdev"
            Category.SECURITY -> "cybersecurity"
            Category.DEVOPS -> "devops"
            Category.CLOUD -> "cloud"
            Category.SCIENCE -> "science"
        }
        return api.articles(tag, page).mapNotNull { it.toDomain() }
    }

    suspend fun excerpt(id: Long): String = excerpt(cleanMarkdown(api.article(id).body.orEmpty()))
}

// Hacker News (Algolia)

private interface HackerNewsApi {
    @GET("search")
    suspend fun frontPage(
        @Query("page") page: Int,
        @Query("tags") tags: String = "front_page",
        @Query("hitsPerPage") size: Int = 10
    ): HackerNewsDto

    // Sin tolerancia a erratas: con ella, "cloud" también encuentra "Claude".
    @GET("search_by_date")
    suspend fun search(
        @Query("query") query: String,
        @Query("page") page: Int,
        @Query("tags") tags: String = "story",
        @Query("numericFilters") filters: String = "points>20",
        @Query("restrictSearchableAttributes") attributes: String = "title",
        @Query("typoTolerance") typos: Boolean = false,
        @Query("queryType") type: String = "prefixNone",
        @Query("hitsPerPage") size: Int = 10
    ): HackerNewsDto

    @GET("search")
    suspend fun comments(
        @Query("tags") tags: String,
        @Query("numericFilters") filters: String,
        @Query("hitsPerPage") size: Int = 20
    ): HackerNewsCommentsDto
}

private data class HackerNewsCommentsDto(val hits: List<HackerNewsCommentDto>?)

private data class HackerNewsCommentDto(
    val author: String?,
    @SerializedName("comment_text") val text: String?
)

private data class HackerNewsDto(val hits: List<HackerNewsHitDto>?)

private data class HackerNewsHitDto(
    @SerializedName("objectID") val id: String?,
    val title: String?,
    val author: String?,
    val url: String?,
    val points: Int,
    @SerializedName("num_comments") val comments: Int,
    @SerializedName("story_text") val text: String?,
    @SerializedName("created_at_i") val published: Long
) {
    fun toDomain(tags: List<String>): Article? {
        val number = id?.toLongOrNull()
        if (number == null || title == null) return null
        return Article(
            number, title, author.orEmpty(), null, tags, 0,
            text?.let(::cleanMarkup).orEmpty().ifBlank {
                "Noticia destacada en Hacker News con $points puntos y $comments comentarios."
            },
            url.orEmpty().ifBlank { "https://news.ycombinator.com/item?id=$id" },
            Source.HACKER_NEWS, published
        )
    }
}

class HackerNewsSource : ArticleSource {
    private val api = api<HackerNewsApi>("https://hn.algolia.com/api/v1/")

    override suspend fun articles(category: Category, page: Int): List<Article> {
        val query = when (category) {
            Category.ALL -> null
            Category.KOTLIN -> "kotlin"
            Category.ANDROID -> "android"
            Category.AI -> "ai"
            Category.WEB -> "web"
            Category.SECURITY -> "security"
            Category.DEVOPS -> "devops"
            Category.CLOUD -> "cloud"
            Category.SCIENCE -> "space"
        }
        // Algolia numera las páginas desde 0.
        val result = if (query == null) api.frontPage(page - 1) else api.search(query, page - 1)
        return result.hits.orEmpty().mapNotNull { it.toDomain(listOf(query ?: "tech")) }
    }

    /** Hacker News no resume los enlaces, así que se completa con comentarios directos, citando al autor. */
    suspend fun excerpt(article: Article): String {
        val comments = api.comments("comment,story_${article.id}", "parent_id=${article.id}").hits.orEmpty()
            .mapNotNull { comment ->
                val text = cleanMarkup(comment.text.orEmpty()).replace("\n\n", " ")
                if (text.length < 80 || comment.author == null) null
                else "Comentario de ${comment.author}: «${excerpt(text, limit = 400)}»"
            }
        return excerpt((listOf(article.description) + comments).joinToString("\n\n"))
    }
}

// Spaceflight News

private interface SpaceflightApi {
    @GET("articles/")
    suspend fun articles(@Query("limit") limit: Int, @Query("offset") offset: Int): SpaceflightDto
}

private data class SpaceflightDto(val results: List<SpaceflightArticleDto>?)

private data class SpaceflightArticleDto(
    val id: Long,
    val title: String?,
    @SerializedName("news_site") val site: String?,
    @SerializedName("image_url") val image: String?,
    val summary: String?,
    @SerializedName("published_at") val published: String?,
    val url: String?
) {
    fun toDomain(): Article? {
        if (title == null || url == null) return null
        return Article(
            id, title, site.orEmpty(), image, listOf("space"), 0,
            cleanMarkup(summary.orEmpty()), url, Source.SPACEFLIGHT, epochSeconds(published)
        )
    }
}

class SpaceflightSource : ArticleSource {
    private val api = api<SpaceflightApi>("https://api.spaceflightnewsapi.net/v4/")

    override suspend fun articles(category: Category, page: Int): List<Article> {
        val size = when (category) {
            Category.ALL -> 6
            Category.SCIENCE -> 20
            else -> return emptyList()
        }
        return api.articles(size, (page - 1) * size).results.orEmpty().mapNotNull { it.toDomain() }
    }
}
