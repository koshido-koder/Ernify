package com.ernify.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

private val Lime = Color(0xFFB7FF00)
private val Background = Color(0xFF090B08)
private val Surface = Color(0xFF151811)
private val Muted = Color(0xFF92978B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ErnifyApp() }
    }
}

data class MediaItemData(
    val id: String,
    val mediaType: String,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val year: String,
    val rating: Double
) {
    val posterUrl: String? get() = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }
    val backdropUrl: String? get() = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" }
}

@Composable
fun ErnifyApp() {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MediaItemData>>(emptyList()) }
    var selected by remember { mutableStateOf<MediaItemData?>(null) }
    var favorites by remember { mutableStateOf(setOf<String>()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Загружаем подборку…") }
    var tab by remember { mutableStateOf("Главная") }

    fun loadTrending() {
        loading = true
        scope.launch {
            try {
                results = withContext(Dispatchers.IO) { CatalogApi.trending(tab) }
                message = if (results.isEmpty()) "Каталог временно недоступен" else "Популярное · бесплатные каталоги"
            } catch (e: Exception) {
                message = "Не удалось загрузить каталог. Проверь интернет и повтори попытку."
            }
            loading = false
        }
    }

    fun search() {
        val q = query.trim()
        if (q.isBlank()) { loadTrending(); return }
        loading = true
        selected = null
        scope.launch {
            try {
                results = withContext(Dispatchers.IO) { CatalogApi.search(q, tab) }
                message = "Найдено: ${results.size} · бесплатные источники"
            } catch (e: Exception) {
                message = "Поиск не выполнен. Проверь интернет и повтори попытку."
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadTrending() }

    MaterialTheme(colorScheme = darkColorScheme(primary = Lime, background = Background, surface = Surface)) {
        Column(Modifier.fillMaxSize().background(Background).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(painterResource(R.drawable.ernify_mark), null, Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("ERNIFY", color = Lime, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("ТВОЯ КИНОТЕРРИТОРИЯ", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                }
                Text("0.1", color = Muted, fontSize = 11.sp)
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(Surface).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, tint = Lime)
                Spacer(Modifier.width(10.dp))
                BasicTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Lime), decorationBox = { inner ->
                    if (query.isEmpty()) Text("Фильм, сериал или аниме…", color = Muted, fontSize = 14.sp)
                    inner()
                })
                Text("НАЙТИ", color = Lime, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { search() }.padding(start = 10.dp))
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Главная", "Фильмы", "Сериалы", "Аниме", "Избранное").forEach { name ->
                    val active = tab == name
                    Text(name, color = if (active) Background else Muted, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) Lime else Surface).clickable {
                            tab = name
                            if (name == "Избранное") {
                                results = results.filter { it.id in favorites }
                                message = "Избранное"
                            } else {
                                query = ""
                                loadTrending()
                            }
                        }.padding(horizontal = 13.dp, vertical = 9.dp))
                }
            }

            if (selected != null) {
                DetailPanel(item = selected!!, isFavorite = selected!!.id in favorites,
                    onFavorite = { item -> favorites = if (item.id in favorites) favorites - item.id else favorites + item.id },
                    onBack = { selected = null })
            } else {
                Text(message, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Lime, trackColor = Surface)
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(results, key = { it.id }) { item ->
                        MediaRow(item, item.id in favorites, onClick = { selected = item }, onFavorite = { favorites = if (item.id in favorites) favorites - item.id else favorites + item.id })
                    }
                    if (results.isEmpty() && !loading) item { Text("Ничего не найдено. Попробуй другое название.", color = Muted, modifier = Modifier.padding(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MediaRow(item: MediaItemData, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).clickable(onClick = onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(model = item.posterUrl, contentDescription = item.title, modifier = Modifier.width(76.dp).height(108.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text("${item.mediaType}  ·  ${item.year.ifBlank { "—" }}", color = Muted, fontSize = 10.sp, letterSpacing = .7.sp)
            Spacer(Modifier.height(7.dp))
            Text(item.overview.ifBlank { "Описание пока недоступно." }, color = Color(0xFFB9BDB4), fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            Spacer(Modifier.height(6.dp))
            Text("★ ${"%.1f".format(item.rating)}", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (favorite) Lime else Muted) }
    }
}

@Composable
private fun DetailPanel(item: MediaItemData, isFavorite: Boolean, onFavorite: (MediaItemData) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("‹  НАЗАД", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        AsyncImage(model = item.backdropUrl ?: item.posterUrl, contentDescription = item.title, modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.height(16.dp))
        Text(item.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("${item.year}  ·  ★ ${"%.1f".format(item.rating)}", color = Lime, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Text(item.overview.ifBlank { "Описание пока недоступно." }, color = Color(0xFFB9BDB4), fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(18.dp))
        Button(onClick = { onFavorite(item) }, colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Background), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
            Spacer(Modifier.width(8.dp))
            Text(if (isFavorite) "В избранном" else "Добавить в избранное", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Каталог показывает информацию о произведении. Для просмотра нужен подключённый легальный видеосервис.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

