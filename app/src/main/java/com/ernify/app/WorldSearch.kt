package com.ernify.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WLime = Color(0xFFCFEA6B)
private val WBg = Color(0xFF0B0D0A)
private val WSurface = Color(0xFF13160F)
private val WMuted = Color(0xFF92998A)
private val WText = Color(0xFFF3F5EF)

@Composable
fun WorldSearchScreen(onOpen: (MediaItemData) -> Unit) {
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<MediaItemData>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun runSearch() {
        if (query.isBlank()) return
        scope.launch {
            loading = true
            items = withContext(Dispatchers.IO) { TmdbApi.search(query) }
            loading = false
            searched = true
        }
    }

    Column(Modifier.fillMaxSize().background(WBg).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("Поиск по миру", color = WLime, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text("Фильмы и сериалы из разных стран", color = WMuted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Название на любом языке") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = WText,
                    unfocusedTextColor = WText,
                    focusedBorderColor = WLime,
                    unfocusedBorderColor = WMuted.copy(alpha = 0.4f),
                    cursorColor = WLime
                )
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.height(56.dp).clip(RoundedCornerShape(14.dp)).background(WLime)
                    .clickable { runSearch() }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Найти", color = WBg, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))

        when {
            !TmdbApi.hasKey -> Text(
                "Ключ TMDB не добавлен в сборку. Добавь tmdb.api.key в local.properties.",
                color = Color(0xFFFF8A80), fontSize = 12.sp
            )
            loading -> Text("Ищем...", color = WMuted, fontSize = 13.sp)
            searched && items.isEmpty() -> Text("Ничего не найдено", color = WMuted, fontSize = 13.sp)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(items, key = { it.id }) { item ->
                WorldRow(item) { onOpen(item) }
            }
        }

        Text("Данные предоставлены TMDB", color = WMuted, fontSize = 10.sp)
    }
}

@Composable
private fun WorldRow(item: MediaItemData, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(WSurface)
            .clickable(onClick = onClick).padding(10.dp)
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(70.dp, 100.dp).clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = WText, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val rating = if (item.rating > 0) "★ %.1f".format(item.rating) else "без рейтинга"
            Text("${item.mediaType} · ${item.year} · $rating", color = WMuted, fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            Text(item.overview, color = WMuted, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}
