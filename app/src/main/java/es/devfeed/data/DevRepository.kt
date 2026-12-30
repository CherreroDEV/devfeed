package es.devfeed.data

import com.google.gson.annotations.SerializedName
import es.devfeed.domain.Article
import es.devfeed.domain.ArticleRepository
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

private interface DevApi {
    @GET("articles")
    suspend fun articles(
        @Query("tag") tag: String?,
        @Query("page") page: Int,
        @Query("per_page") size: Int = 20
    ): List<ArticleDto>
}

private data class UserDto(val name: String?, val username: String)

private data class ArticleDto(
    val id: Long,
    val title: String,
    val user: UserDto,
    @SerializedName("cover_image") val cover: String?,
    @SerializedName("tag_list") val tags: List<String>?,
    @SerializedName("reading_time_minutes") val minutes: Int,
    val description: String?,
    val url: String
) {
    fun toDomain() = Article(
        id, title, user.name.orEmpty().ifBlank { user.username },
        cover, tags.orEmpty(), minutes, description.orEmpty(), url
    )
}

class DevRepository : ArticleRepository {
    private val api = Retrofit.Builder()
        .baseUrl("https://dev.to/api/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(DevApi::class.java)

    override suspend fun articles(tag: String?, page: Int) =
        api.articles(tag, page).map { it.toDomain() }
}
