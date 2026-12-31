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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import es.devfeed.domain.Article

@Composable
fun DevFeed(model: FeedViewModel = viewModel()) {
    val bookmarks: BookmarkViewModel = viewModel()
    val saved by bookmarks.saved.collectAsStateWithLifecycle()
    var readingList by rememberSaveable { mutableStateOf(false) }
    val savedList = rememberLazyListState()
    val selected by model.selected.collectAsStateWithLifecycle()
    val tag by model.tag.collectAsStateWithLifecycle()
    // Cada etiqueta empieza arriba; al volver del detalle se conserva la posición.
    val list = rememberSaveable(tag, saver = LazyListState.Saver) { LazyListState() }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Color(0xFF264EE4),
        background = Color(0xFFF5F6FA),
        surface = Color.White
    )) {
        Scaffold { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                val article = selected
                if (article != null) {
                    BackHandler { model.selected.value = null }
                    Detail(article, saved.any { it.id == article.id }, { bookmarks.toggle(article) }) {
                        model.selected.value = null
                    }
                } else {
                    Row(Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("DevFeed", style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold)
                        TextButton(onClick = { readingList = !readingList }) {
                            Text(if (readingList) "Volver al feed" else "Leer después")
                        }
                    }
                    if (readingList) {
                        BackHandler { readingList = false }
                        ArticleList(saved, savedList, model) {
                            if (saved.isEmpty()) Text("Aún no has guardado artículos")
                        }
                    } else Feed(model, list)
                }
            }
        }
    }
}

@Composable
private fun Feed(model: FeedViewModel, list: LazyListState) {
    val tag by model.tag.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(listOf(null, "kotlin", "javascript", "android", "ai")) { value ->
            FilterChip(tag == value, { model.selectTag(value) }, { Text(value ?: "Todo") })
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
                    current.articles.isEmpty() -> Text("No hay artículos para esta etiqueta")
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
    footer: @Composable () -> Unit
) {
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(articles, key = { it.id }) { article ->
            Card(onClick = { model.selected.value = article },
                colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Summary(article)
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

@Composable
private fun Summary(article: Article) {
    article.cover?.let {
        AsyncImage(it, null, Modifier.fillMaxWidth().aspectRatio(2.4f),
            contentScale = ContentScale.Crop)
    }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(article.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("${article.author} · ${article.minutes} min", style = MaterialTheme.typography.bodyMedium)
        Text(article.tags.joinToString("  ") { "#$it" }, color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Detail(article: Article, saved: Boolean, toggle: () -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = back) { Text("← Volver") }
        Summary(article)
        OutlinedButton(onClick = toggle) {
            Text(if (saved) "Quitar de Leer después" else "Guardar en Leer después")
        }
        Text(article.description, Modifier.padding(vertical = 16.dp))
        Button(onClick = {
            try {
                CustomTabsIntent.Builder().setShowTitle(true).build()
                    .launchUrl(context, Uri.parse(article.url))
            } catch (error: ActivityNotFoundException) {
                Toast.makeText(context, "No hay navegador disponible", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Leer artículo en DEV") }
    }
}

@Composable
private fun Shimmer() {
    val transition = rememberInfiniteTransition(label = "Carga")
    val offset by transition.animateFloat(
        -600f, 1600f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "Brillo"
    )
    val brush = Brush.horizontalGradient(
        listOf(Color(0xFFE0E4ED), Color.White, Color(0xFFE0E4ED)), offset, offset + 600f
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
