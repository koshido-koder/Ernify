package com.ernify.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.withFrameNanos
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder

private val Lime = Color(0xFFB7FF00)
private val Background = Color(0xFF090B08)
private val Surface = Color(0xFF151A12)
private val SurfaceRaised = Color(0xFF1C2317)
private val Muted = Color(0xFF92998A)
private val TextMain = Color(0xFFF3F5EF)

private data class Category(val id: String, val ru: String, val en: String)
private val categories = listOf(
    Category("Главная", "Главная", "Home"), Category("Фильмы", "Фильмы", "Movies"),
    Category("Сериалы", "Сериалы", "Series"), Category("Аниме", "Аниме", "Anime"),
    Category("Мультфильмы", "Мультфильмы", "Cartoons"), Category("Документальные", "Документальные", "Documentaries"),
    Category("Музыка", "Музыка", "Music"), Category("Избранное", "Избранное", "Favorites"), Category("Смотреть", "Смотреть", "Watch"), Category("Мир", "Мир", "World")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AccountStore.init(this)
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
    val rating: Double,
    val streamUrl: String? = null,
    val subtitle: String? = null
) {
    val posterUrl: String? get() = posterPath?.takeIf { it.startsWith("http") }
    val backdropUrl: String? get() = backdropPath?.takeIf { it.startsWith("http") }
}

@Composable
fun ErnifyApp() {
    var splash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1450); splash = false }
    MaterialTheme(colorScheme = darkColorScheme(primary = Lime, background = Background, surface = Surface)) {
        Box(Modifier.fillMaxSize()) {
            if (splash) SplashScreen() else if (!AccountStore.signedIn) AuthScreen() else ErnifyMainScreen()
            if (AccountStore.snowEnabled) SnowOverlay()
        }
    }
}

@Composable
private fun SplashScreen() {
    val transition = rememberInfiniteTransition(label = "ernifySplash")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Restart), label = "logoRotation"
    )
    Box(Modifier.fillMaxSize().background(Background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.ernify_mark), contentDescription = "Ernify",
                modifier = Modifier.size(88.dp).graphicsLayer { rotationZ = rotation }, contentScale = ContentScale.Fit
            )
            Spacer(Modifier.height(24.dp))
            Image(painter = painterResource(R.drawable.ic_snowflake), contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(10.dp))
            Text("ERNIFY", color = Lime, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Spacer(Modifier.height(8.dp))
            Text("ТВОЯ КИНОТЕРРИТОРИЯ", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp)
        }
    }
}

@Composable
private fun ErnifyMainScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ernify_preferences", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MediaItemData>>(emptyList()) }
    var selected by remember { mutableStateOf<MediaItemData?>(null) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Подборка для тебя") }
    var tab by remember { mutableStateOf("Главная") }
    var settingsOpen by remember { mutableStateOf(false) }
    var profileOpen by remember { mutableStateOf(false) }
    var language by remember { mutableStateOf(prefs.getString("language", "ru") ?: "ru") }
    var descriptionLanguage by remember { mutableStateOf(prefs.getString("description_language", "ru") ?: "ru") }
    var quality by remember { mutableStateOf(prefs.getString("quality", "Авто") ?: "Авто") }

    fun updateFavorites(next: Set<String>) {
        favorites = next
        prefs.edit().putStringSet("favorites", next).apply()
    }

    fun loadCatalog(category: String = tab, searchQuery: String = query) {
        loading = true
        scope.launch {
            try {
                val data = withContext(Dispatchers.IO) {
                    if (category == "Избранное") emptyList() else if (searchQuery.isBlank()) CatalogApi.trending(category) else CatalogApi.search(searchQuery, category)
                }
                results = if (category == "Избранное") results.filter { it.id in favorites } else data
                message = when (category) {
                    "Музыка" -> text("music_catalog", language)
                    "Мультфильмы" -> text("cartoon_catalog", language)
                    "Документальные" -> text("documentary_catalog", language)
                    else -> if (searchQuery.isBlank()) text("popular", language) else "${text("found", language)}: ${data.size}"
                }
            } catch (_: Exception) {
                message = text("catalog_error", language)
            }
            loading = false
        }
    }

    fun runSearch() {
        selected = null
        loadCatalog(tab, query.trim())
    }

    LaunchedEffect(Unit) { loadCatalog("Главная", "") }
    LaunchedEffect(language) { prefs.edit().putString("language", language).apply() }

    Column(Modifier.fillMaxSize().background(Background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ernify_mark), null, Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)), contentScale = ContentScale.Fit)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ERNIFY", color = Lime, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Spacer(Modifier.width(6.dp))
                    Image(painterResource(R.drawable.ic_snowflake), null, Modifier.size(16.dp))
                }
                Text(text("tagline", language), color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            }
            Surface(color = Surface, shape = CircleShape) {
                IconButton(onClick = { profileOpen = true }) {
                    Image(painterResource(AccountStore.avatarRes()), null, Modifier.size(28.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(color = Surface, shape = CircleShape) {
                IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, text("settings", language), tint = Lime) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(17.dp)).background(Surface).padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = Lime)
            Spacer(Modifier.width(10.dp))
            BasicTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 14.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Lime),
                decorationBox = { inner -> if (query.isEmpty()) Text(text("search_hint", language), color = Muted, fontSize = 13.sp); inner() })
            Text(text("search", language), color = Lime, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { runSearch() }.padding(start = 10.dp))
        }

        if (tab == "Главная") Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF1E2E22), Color(0xFF13160F), Color(0xFF2B2216)))).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Новогодняя подборка", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("Фильмы и сериалы к празднику", color = Muted, fontSize = 11.sp)
                }
                Image(painterResource(R.drawable.ic_snowflake), null, Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { category ->
                val active = tab == category.id
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (active) Lime else Surface).clickable {
                        tab = category.id
                        selected = null
                        query = ""
                        if (category.id == "Мир") {
                            message = ""
                        } else if (category.id == "Смотреть") {
                            results = WatchCatalog.load(context)
                            message = if (results.isEmpty()) "Каталог пуст: добавь ссылки в assets/watch_catalog.json" else "Смотреть онлайн"
                        } else if (category.id == "Избранное") {
                            results = results.filter { it.id in favorites }
                            message = text("favorites", language)
                        } else loadCatalog(category.id, "")
                    }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (active) {
                        Image(painterResource(R.drawable.ic_tree), null, Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(category.label(language), color = if (active) Background else Muted, fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        if (tab == "Мир" && selected == null && !profileOpen && !settingsOpen) {
            WorldSearchScreen(onOpen = { selected = it })
        } else if (profileOpen) {
            ProfileScreen(onBack = { profileOpen = false })
        } else if (settingsOpen) {
            SettingsScreen(
                language = language, descriptionLanguage = descriptionLanguage, quality = quality,
                onLanguage = { language = it; prefs.edit().putString("language", it).apply(); loadCatalog(tab, query) },
                onDescriptionLanguage = { descriptionLanguage = it; prefs.edit().putString("description_language", it).apply() },
                onQuality = { quality = it; prefs.edit().putString("quality", it).apply() },
                onBack = { settingsOpen = false }
            )
        } else if (selected != null) {
            DetailScreen(
                item = selected!!, isFavorite = selected!!.id in favorites, language = language,
                descriptionLanguage = descriptionLanguage,
                onFavorite = { item -> updateFavorites(if (item.id in favorites) favorites - item.id else favorites + item.id) },
                onBack = { selected = null },
                onPlay = { item ->
                    val stream = item.streamUrl
                    if (stream != null) context.startActivity(Intent(context, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_STREAM_URL, stream).putExtra(PlayerActivity.EXTRA_TITLE, item.title))
                    else {
                        val url = "https://www.justwatch.com/us/search?q=" + URLEncoder.encode(item.title, "UTF-8")
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }
            )
        } else {
            Text(message, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 3.dp))
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Lime, trackColor = Surface)
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                items(results, key = { it.id }) { item ->
                    MediaCard(item, item.id in favorites, descriptionLanguage,
                        onClick = { selected = item },
                        onFavorite = { updateFavorites(if (item.id in favorites) favorites - item.id else favorites + item.id) })
                }
                if (results.isEmpty() && !loading) item { Text(text("empty", language), color = Muted, modifier = Modifier.padding(18.dp)) }
            }
        }
    }
}

@Composable
private fun MediaCard(item: MediaItemData, favorite: Boolean, descriptionLanguage: String, onClick: () -> Unit, onFavorite: () -> Unit) {
    var cardDescription by remember(item.id, descriptionLanguage) { mutableStateOf(item.overview) }
    LaunchedEffect(item.id, descriptionLanguage) {
        cardDescription = item.overview
        if (item.overview.isNotBlank()) {
            val translated = withContext(Dispatchers.IO) { CatalogApi.translateDescription(item.overview, descriptionLanguage) }
            if (!translated.isNullOrBlank()) cardDescription = translated
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Surface).clickable(onClick = onClick).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(94.dp).height(136.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceRaised), contentAlignment = Alignment.Center) {
            AsyncImage(model = item.posterUrl, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                error = painterResource(R.drawable.ernify_mark), fallback = painterResource(R.drawable.ernify_mark))
            if (item.mediaType == "ПЕСНЯ") Surface(color = Color(0xCC090B08), shape = CircleShape, modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp)) {
                Icon(Icons.Default.MusicNote, null, tint = Lime, modifier = Modifier.padding(6.dp).size(15.dp))
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(item.subtitle ?: "${item.mediaType}  ·  ${item.year.ifBlank { "—" }}", color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(cardDescription.ifBlank { "Описание пока недоступно." }, color = Color(0xFFBFC5B7), fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            Spacer(Modifier.height(8.dp))
            if (item.rating > 0) Text("★ ${"%.1f".format(item.rating)}", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            else Text(if (item.streamUrl != null) "30 сек · превью" else "Открыть карточку  ↗", color = Lime, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (favorite) Lime else Muted) }
    }
}

@Composable
private fun DetailScreen(
    item: MediaItemData, isFavorite: Boolean, language: String, descriptionLanguage: String,
    onFavorite: (MediaItemData) -> Unit, onBack: () -> Unit, onPlay: (MediaItemData) -> Unit
) {
    var description by remember(item.id, descriptionLanguage) { mutableStateOf(item.overview) }
    var translating by remember(item.id, descriptionLanguage) { mutableStateOf(false) }
    var entered by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) { entered = true }
    val heroAlpha by animateFloatAsState(targetValue = if (entered) 1f else 0f, animationSpec = tween(700), label = "heroAlpha")
    LaunchedEffect(item.id, descriptionLanguage) {
        description = item.overview
        if (item.overview.isNotBlank() && descriptionLanguage == "ru") {
            translating = true
            val translated = withContext(Dispatchers.IO) { CatalogApi.translateDescription(item.overview, "ru") }
            if (!translated.isNullOrBlank()) description = translated
            translating = false
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.ArrowBack, null, tint = Lime, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 12.dp).size(20.dp))
            Text(text("back", language), color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onBack).padding(start = 8.dp, top = 12.dp, bottom = 12.dp))
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Box(Modifier.fillMaxWidth().height(220.dp).graphicsLayer { alpha = heroAlpha; translationY = (1f - heroAlpha) * 40f }.clip(RoundedCornerShape(22.dp)).background(SurfaceRaised)) {
                    AsyncImage(model = item.backdropUrl ?: item.posterUrl, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        error = painterResource(R.drawable.ernify_mark), fallback = painterResource(R.drawable.ernify_mark))
                    Box(Modifier.fillMaxSize().background(Color(0x44090B08)))
                    Text(item.mediaType, color = Lime, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
                }
                Text(item.title, color = TextMain, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
                Text("${item.year.ifBlank { "—" }}  ·  ${if (item.rating > 0) "★ ${"%.1f".format(item.rating)}" else item.subtitle.orEmpty()}", color = Lime, fontSize = 13.sp)
                if (translating) Text("Переводим описание…", color = Muted, fontSize = 11.sp)
                Text(description.ifBlank { text("no_description", language) }, color = Color(0xFFBFC5B7), fontSize = 14.sp, lineHeight = 22.sp)
                GradientButton(onClick = { onPlay(item) }) {
                    Icon(if (item.streamUrl != null) Icons.Default.PlayArrow else Icons.Default.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (item.streamUrl != null) text("listen_preview", language) else text("find_watch", language), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { onFavorite(item) }, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Lime)) {
                    Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isFavorite) text("in_favorites", language) else text("add_favorites", language), fontWeight = FontWeight.SemiBold)
                }
                Text(if (item.streamUrl != null) text("preview_note", language) else text("watch_note", language), color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    language: String, descriptionLanguage: String, quality: String,
    onLanguage: (String) -> Unit, onDescriptionLanguage: (String) -> Unit, onQuality: (String) -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ArrowBack, null, tint = Lime, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 14.dp).size(20.dp))
            Text(text("settings", language), color = TextMain, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
        }
        Text(text("settings_subtitle", language), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 18.dp))
        SettingTitle(Icons.Default.Language, text("interface_language", language))
        SettingChoice(if (language == "en") listOf("Russian" to "ru", "English" to "en") else listOf("Русский" to "ru", "English" to "en"), language, onLanguage)
        Spacer(Modifier.height(18.dp))
        SettingTitle(Icons.Default.Tune, text("description_language", language))
        SettingChoice(if (language == "en") listOf("Russian" to "ru", "Original / English" to "en") else listOf("Русский" to "ru", "Оригинал / English" to "en"), descriptionLanguage, onDescriptionLanguage)
        Spacer(Modifier.height(18.dp))
        SettingTitle(Icons.Default.PlayArrow, text("video_quality", language))
        SettingChoice(if (language == "en") listOf("Auto" to "Авто", "High" to "Высокое", "Medium" to "Среднее", "Data saver" to "Экономия") else listOf("Авто" to "Авто", "Высокое" to "Высокое", "Среднее" to "Среднее", "Экономия" to "Экономия"), quality, onQuality)
        Spacer(Modifier.height(22.dp))
        Surface(color = Surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(text("account_title", language), color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Text(text("account_note", language), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                Text(if (language == "en") "Google sign-in · coming soon" else "Google-вход · скоро", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(text("settings_local_note", language), color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun SettingTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Lime, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text(title, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun SettingChoice(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        options.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(if (selected == value) Color(0xFF263019) else Surface).clickable { onSelect(value) }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = if (selected == value) Lime else TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                RadioButton(selected == value, onClick = { onSelect(value) }, colors = RadioButtonDefaults.colors(selectedColor = Lime, unselectedColor = Muted))
            }
        }
    }
}

private fun Category.label(language: String) = if (language == "en") en else ru

private fun text(key: String, language: String): String {
    val en = language == "en"
    return when (key) {
        "tagline" -> if (en) "YOUR CINEMA UNIVERSE" else "ТВОЯ КИНОТЕРРИТОРИЯ"
        "settings" -> if (en) "Settings" else "Настройки"
        "search_hint" -> if (en) "Movie, series, anime or song…" else "Фильм, сериал, аниме или песня…"
        "search" -> if (en) "SEARCH" else "НАЙТИ"
        "popular" -> if (en) "Trending · free catalogs" else "Популярное · бесплатные каталоги"
        "found" -> if (en) "Found" else "Найдено"
        "music_catalog" -> if (en) "Songs · free previews" else "Песни · бесплатные превью"
        "cartoon_catalog" -> if (en) "Animation picks" else "Подборка мультфильмов"
        "documentary_catalog" -> if (en) "Documentaries" else "Документальные фильмы"
        "catalog_error" -> if (en) "Catalog unavailable. Check your connection." else "Каталог временно недоступен. Проверь интернет."
        "favorites" -> if (en) "Favorites" else "Избранное"
        "empty" -> if (en) "Nothing here yet. Try another search." else "Пока ничего нет. Попробуй другой поиск."
        "back" -> if (en) "BACK" else "НАЗАД"
        "no_description" -> if (en) "Description is not available yet." else "Описание пока недоступно."
        "listen_preview" -> if (en) "Play music preview" else "Слушать превью"
        "find_watch" -> if (en) "Find where to watch" else "Найти где смотреть"
        "in_favorites" -> if (en) "Added to favorites" else "В избранном"
        "add_favorites" -> if (en) "Add to favorites" else "Добавить в избранное"
        "preview_note" -> if (en) "This is a short official preview. Full track availability depends on the music service." else "Это короткое превью. Полная песня доступна в зависимости от музыкального сервиса."
        "watch_note" -> if (en) "Ernify catalog provides metadata. This button searches legal streaming services; full playback requires a connected licensed provider." else "Каталог Ernify показывает информацию. Кнопка ищет легальные видеосервисы; для полного просмотра нужен подключённый лицензированный источник."
        "settings_subtitle" -> if (en) "Personalize your Ernify experience" else "Настрой свой Ernify под себя"
        "interface_language" -> if (en) "Interface language" else "Язык интерфейса"
        "description_language" -> if (en) "Description language" else "Язык описаний"
        "video_quality" -> if (en) "Playback quality preference" else "Предпочтение качества"
        "account_title" -> if (en) "Account and sync" else "Аккаунт и синхронизация"
        "account_note" -> if (en) "Settings and favorites work locally without signing in. Google account sync will be enabled after secure sign-in is configured." else "Настройки и избранное работают локально без входа. Синхронизация Google появится после подключения безопасной авторизации."
        "settings_local_note" -> if (en) "Settings and favorites are saved on this device. Quality preference will apply when an adaptive video provider is connected. Sign-in is optional and does not disable settings." else "Настройки и избранное сохраняются на устройстве. Предпочтение качества начнёт влиять на видео после подключения адаптивного источника. Вход необязателен и не отключает настройки."
        else -> key
    }
}

@Composable
internal fun GradientButton(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "pressScale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFE6F7A8), Lime, Color(0xFF9CB83A))))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides Background) { content() }
    }
}

private class SnowFlake(var x: Float, var y: Float, val radius: Float, val speed: Float, val sway: Float, val phase: Float)

@Composable
private fun SnowOverlay() {
    val flakes = remember {
        List(60) {
            SnowFlake(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = 1.2f + Random.nextFloat() * 2.6f,
                speed = 0.04f + Random.nextFloat() * 0.07f,
                sway = 0.02f + Random.nextFloat() * 0.04f,
                phase = Random.nextFloat() * 6.28f
            )
        }
    }
    var frame by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                flakes.forEach { f ->
                    f.y += f.speed * dt
                    f.x += sin(f.phase + f.y * 6f) * f.sway * dt
                    if (f.y > 1.02f) {
                        f.y = -0.02f
                        f.x = Random.nextFloat()
                    }
                }
            }
            frame++
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val tick = frame
        flakes.forEach { f ->
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = f.radius.dp.toPx(),
                center = Offset(f.x * size.width, f.y * size.height)
            )
        }
    }
}
