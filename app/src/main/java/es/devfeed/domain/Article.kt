package es.devfeed.domain

enum class Source(val label: String) {
    DEV("Dev.to"),
    HACKER_NEWS("Hacker News"),
    SPACEFLIGHT("Spaceflight News")
}

enum class Category(val label: String) {
    ALL("Todos"),
    KOTLIN("Kotlin"),
    ANDROID("Android"),
    AI("IA"),
    WEB("Web"),
    SECURITY("Ciberseguridad"),
    DEVOPS("DevOps"),
    CLOUD("Cloud"),
    SCIENCE("Ciencia & Espacio")
}

data class Article(
    val id: Long,
    val title: String,
    val author: String,
    val cover: String?,
    val tags: List<String>,
    val minutes: Int,
    val description: String,
    val url: String,
    val source: Source = Source.DEV,
    val published: Long = 0
) {
    // Cada API numera por su cuenta. DEV conserva la clave de los marcadores ya guardados.
    val key: String get() = if (source == Source.DEV) id.toString() else "$source-$id"
}

interface ArticleRepository {
    suspend fun articles(category: Category, page: Int): List<Article>
    suspend fun excerpt(article: Article): String
}
