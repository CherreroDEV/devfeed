package es.devfeed.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import es.devfeed.domain.Article
import es.devfeed.domain.Category
import es.devfeed.ui.theme.Cyan
import es.devfeed.ui.theme.DevFeedTheme
import es.devfeed.ui.theme.Graphite
import es.devfeed.ui.theme.Slate800

@Composable
fun DevFeed(model: FeedViewModel = viewModel()) {
    val bookmarks: BookmarkViewModel = viewModel()
    val saved by bookmarks.saved.collectAsStateWithLifecycle()
    var showFavorites by rememberSaveable { mutableStateOf(false) }
    val savedList = rememberLazyListState()
    val selected by model.selected.collectAsStateWithLifecycle()
    val category by model.category.collectAsStateWithLifecycle()
    // Cada categoría empieza arriba; al volver del detalle se conserva la posición.
    val list = rememberSaveable(category, saver = LazyListState.Saver) { LazyListState() }
    DevFeedTheme {
        Scaffold { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                val article = selected
                if (article != null) {
                    val excerpt by model.excerpt.collectAsStateWithLifecycle()
                    BackHandler(onBack = model::close)
                    Detail(article, excerpt, saved.any { it.key == article.key },
                        { bookmarks.toggle(article) }, model::close)
                } else {
                    Row(Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (showFavorites) "Favoritos" else "DevFeed", style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold)
                        TextButton(onClick = { showFavorites = !showFavorites }) {
                            Text(if (showFavorites) "Volver al feed" else "Favoritos",
                                fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (showFavorites) {
                        BackHandler { showFavorites = false }
                        ArticleList(saved, savedList, model, large = true) {
                            if (saved.isEmpty()) Text(
                                "Aún no tienes artículos en Favoritos",
                                fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else Feed(model, list)
                }
            }
        }
    }
}

@Composable
private fun Feed(model: FeedViewModel, list: LazyListState) {
    val category by model.category.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(Category.entries) { value ->
            FilterChip(category == value, { model.selectCategory(value) }, { Text(value.label) })
        }
    }
    when (val current = state) {
        UiState.Loading -> Shimmer()
        UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Retry(model::retry)
        }
        is UiState.Success -> PullToRefreshBox(
            isRefreshing = current.refreshing,
            onRefresh = model::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            ArticleList(current.articles, list, model) {
                when {
                    current.failed -> Retry(model::retry)
                    current.appending -> CircularProgressIndicator()
                    current.articles.isEmpty() -> Text("No hay artículos para esta categoría")
                }
            }
            LaunchedEffect(current, list) {
                if (current.hasMore && !current.failed && !current.refreshing && !current.appending) {
                    snapshotFlow {
                        val layout = list.layoutInfo
                        layout.visibleItemsInfo.lastOrNull()?.index == layout.totalItemsCount - 1
                    }.collect { end -> if (end) model.nextPage() }
                }
            }
        }
    }
}

@Composable
private fun ArticleList(
    articles: List<Article>,
    list: LazyListState,
    model: FeedViewModel,
    large: Boolean = false,
    footer: @Composable () -> Unit
) {
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(articles, key = { it.key }) { article ->
            Card(onClick = { model.open(article) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Summary(article, large)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                footer()
            }
        }
    }
}

@Composable
private fun Retry(action: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No se pudieron cargar los artículos")
        Button(onClick = action) { Text("Reintentar") }
    }
}

private fun Article.byline() = listOfNotNull(
    source.label,
    author.ifBlank { null },
    if (minutes > 0) "$minutes min" else null
).joinToString(" · ")

/** El fondo se ve cuando el artículo no trae portada y mientras carga o si falla la imagen. */
@Composable
private fun Cover(article: Article) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(2.4f)
            .background(Brush.linearGradient(listOf(Graphite, Slate800, Color(0xFF312E81)))),
        contentAlignment = Alignment.Center
    ) {
        Text("</>", color = Cyan, style = MaterialTheme.typography.displayMedium,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics {})
        article.cover?.let {
            AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun Summary(article: Article, large: Boolean = false) {
    val typography = MaterialTheme.typography
    Cover(article)
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(article.title, style = if (large) typography.headlineSmall else typography.titleLarge,
            fontWeight = if (large) FontWeight.ExtraBold else FontWeight.Bold)
        Text(article.byline(), style = if (large) typography.bodyLarge else typography.bodyMedium,
            fontWeight = if (large) FontWeight.Medium else null,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(article.tags.joinToString("  ") { "#$it" }, color = MaterialTheme.colorScheme.primary,
            style = if (large) typography.titleMedium else typography.labelLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Detail(article: Article, excerpt: String, saved: Boolean, toggle: () -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    TopAppBar(
        title = { Text(article.source.label, fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
            IconButton(onClick = back, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", Modifier.size(30.dp),
                    tint = MaterialTheme.colorScheme.onBackground)
            }
        },
        // El Scaffold ya aplica el espacio de la barra de estado.
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Summary(article)
        OutlinedButton(onClick = toggle) {
            Text(if (saved) "Quitar de Favoritos" else "Guardar en Favoritos",
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(excerpt, Modifier.padding(vertical = 16.dp), fontSize = 18.sp, lineHeight = 28.sp,
            minLines = 6, maxLines = 16, overflow = TextOverflow.Ellipsis)
        Button(onClick = {
            try {
                CustomTabsIntent.Builder().setShowTitle(true).build()
                    .launchUrl(context, Uri.parse(article.url))
            } catch (error: ActivityNotFoundException) {
                Toast.makeText(context, "No hay navegador disponible", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Leer artículo completo") }
    }
}

@Composable
private fun Shimmer() {
    val transition = rememberInfiniteTransition(label = "Carga")
    val offset by transition.animateFloat(
        -600f, 1600f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "Brillo"
    )
    val base = MaterialTheme.colorScheme.outlineVariant
    val brush = Brush.horizontalGradient(
        listOf(base, MaterialTheme.colorScheme.surfaceVariant, base), offset, offset + 600f
    )
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items(4) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(150.dp).background(brush, RoundedCornerShape(16.dp)))
                Box(Modifier.fillMaxWidth().height(24.dp).background(brush))
                Box(Modifier.fillMaxWidth(.6f).height(16.dp).background(brush))
            }
        }
    }
}
