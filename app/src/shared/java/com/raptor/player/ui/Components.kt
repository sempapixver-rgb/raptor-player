package com.raptor.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.raptor.player.data.Category
import com.raptor.player.data.MediaEntry
import com.raptor.player.ui.theme.RaptorGreen
import com.raptor.player.ui.theme.RaptorOutline
import com.raptor.player.ui.theme.RaptorSurfaceHigh
import com.raptor.player.ui.theme.RaptorText
import com.raptor.player.ui.theme.RaptorTextDim
import kotlinx.coroutines.delay

enum class Tab(val label: String) {
    CHANNELS("Canais"),
    MOVIES("Filmes"),
    SERIES("Séries"),
    SETTINGS("Ajustes")
}

enum class Filter { ALL, FAVORITES, RECENTS }

// ------------------------------------------------------------------ topo

@Composable
fun TopBar(
    title: String,
    subtitle: String,
    clock: String,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(RaptorSurfaceHigh.copy(alpha = 0.55f))
            .padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "RAPTOR",
            color = RaptorGreen,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 4.sp
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = RaptorText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = RaptorTextDim,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(text = clock, color = RaptorTextDim, fontSize = 13.sp)
        Spacer(Modifier.width(10.dp))
        var refreshFocused by remember { mutableStateOf(false) }
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (refreshFocused) RaptorGreen.copy(alpha = 0.18f) else RaptorSurfaceHigh
                )
                .border(
                    width = if (refreshFocused) 1.5.dp else 0.dp,
                    color = if (refreshFocused) RaptorGreen else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                )
                .onFocusChanged { refreshFocused = it.isFocused }
                .clickable(onClick = onRefresh)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = "⟳  Atualizar",
                color = if (refreshFocused) RaptorGreen else RaptorTextDim,
                fontSize = 12.sp
            )
        }
    }
}

// ------------------------------------------------------------- menu inferior

@Composable
fun BottomNav(tab: Tab, onTab: (Tab) -> Unit) {
    Column {
        HorizontalDivider(color = RaptorOutline.copy(alpha = 0.4f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RaptorSurfaceHigh.copy(alpha = 0.85f))
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { entry ->
                val selected = tab == entry
                var tabFocused by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) RaptorGreen.copy(alpha = 0.16f) else Color.Transparent)
                        .border(
                            width = if (tabFocused) 1.5.dp else 0.dp,
                            color = if (tabFocused) RaptorGreen else Color.Transparent,
                            shape = RoundedCornerShape(9.dp)
                        )
                        .onFocusChanged { tabFocused = it.isFocused }
                        .clickable { onTab(entry) }
                        .padding(horizontal = 30.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = entry.label,
                        color = if (selected || tabFocused) RaptorGreen else RaptorTextDim,
                        fontSize = 13.sp,
                        fontWeight = if (selected || tabFocused) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------- abas no topo

/**
 * Separador de abas (Canais / Filmes / Séries / Ajustes) no topo da tela.
 *
 * No controle remoto, cada aba recebe foco com as setas e abre só com OK.
 */
@Composable
fun TopTabs(tab: Tab, onTab: (Tab) -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RaptorSurfaceHigh.copy(alpha = 0.75f))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { entry ->
                val selected = tab == entry
                var tabFocused by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (selected) RaptorGreen.copy(alpha = 0.18f) else Color.Transparent
                        )
                        .border(
                            width = if (tabFocused) 1.5.dp else 0.dp,
                            color = if (tabFocused) RaptorGreen else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { tabFocused = it.isFocused }
                        .clickable { onTab(entry) }
                        .padding(horizontal = 18.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = entry.label,
                        color = if (selected || tabFocused) RaptorGreen else RaptorTextDim,
                        fontSize = 13.sp,
                        fontWeight = if (selected || tabFocused) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        HorizontalDivider(color = RaptorOutline.copy(alpha = 0.45f))
    }
}

// ------------------------------------------------------------------ busca

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 12.sp, color = RaptorTextDim) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier
    )
}

// -------------------------------------------------------- painel de categorias

@Composable
fun CategoryPanel(
    categories: List<Category>,
    filter: Filter,
    onFilter: (Filter) -> Unit,
    selectedCategory: String?,
    onCategory: (String?) -> Unit,
    modifier: Modifier = Modifier,
    counts: Map<String, Int> = emptyMap(),
    totalCount: Int = 0,
    favoritesCount: Int = 0,
    recentsCount: Int = 0,
    categoryLabel: String = "Buscar categorias",
    // "Tudo" só faz sentido em Canais. Em Filmes/Séries a lista completa é
    // pesada demais, então a pasta é obrigatória (como na versão da LG).
    showAll: Boolean = true,
    // No Fire TV a barra de busca lateral fica escondida (pedido do usuário):
    // o controle remoto digita mal e a busca por nome continua no topo da aba.
    showSearch: Boolean = true
) {
    var query by remember { mutableStateOf("") }
    val filtered = categories.filter {
        query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)
    }

    // Em TV/controle, o foco começa em "Tudo": o D-pad já funciona ao abrir a aba.
    // O pedido é repetido algumas vezes porque a lista pode montar depois do
    // primeiro frame (carregamento da lista) e o foco precisa ser reassumido.
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(8) {
            delay(80)
            if (runCatching { firstFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(RaptorSurfaceHigh.copy(alpha = 0.35f))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        if (showSearch) {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = categoryLabel,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
        }

        // Tudo, Favoritos, Visto recentemente e as categorias ficam na MESMA
        // lista rolável, como na referência: nada fixo, sem traço no meio e
        // sem rodapé espremendo as categorias.
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item(key = "filters") {
                Column {
                    if (showAll) {
                        SideItem(
                            label = "Tudo",
                            selected = filter == Filter.ALL && selectedCategory == null,
                            count = totalCount,
                            focusRequester = firstFocus
                        ) {
                            onFilter(Filter.ALL)
                            onCategory(null)
                        }
                        SideItem("Favoritos", filter == Filter.FAVORITES, favoritesCount) {
                            onFilter(Filter.FAVORITES)
                        }
                    } else {
                        // Sem "Tudo", o foco inicial vai para "Favoritos" para o
                        // controle já ter onde navegar ao abrir a aba.
                        SideItem(
                            label = "Favoritos",
                            selected = filter == Filter.FAVORITES,
                            count = favoritesCount,
                            focusRequester = firstFocus
                        ) {
                            onFilter(Filter.FAVORITES)
                        }
                    }
                    SideItem("Visto recentemente", filter == Filter.RECENTS, recentsCount) {
                        onFilter(Filter.RECENTS)
                    }
                }
            }

            items(count = filtered.size, key = { filtered[it].id }) { index ->
                val category = filtered[index]
                SideItem(
                    label = category.name,
                    selected = filter == Filter.ALL && selectedCategory == category.id,
                    count = counts[category.id]
                ) {
                    onFilter(Filter.ALL)
                    onCategory(category.id)
                }
            }
        }
    }
}

@Composable
fun SideItem(
    label: String,
    selected: Boolean,
    count: Int? = null,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> RaptorGreen.copy(alpha = 0.18f)
                    focused -> RaptorSurfaceHigh
                    else -> Color.Transparent
                }
            )
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected || focused) RaptorGreen else RaptorTextDim,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count != null && count > 0) {
            Text(text = count.toString(), color = RaptorTextDim.copy(alpha = 0.75f), fontSize = 10.sp)
        }
    }
}

// ---------------------------------------------------------------- pôsteres

@Composable
fun PosterCard(
    entry: MediaEntry,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onStar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) RaptorSurfaceHigh else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(9.dp))
                .background(RaptorSurfaceHigh)
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) RaptorGreen else Color.Transparent,
                    shape = RoundedCornerShape(9.dp)
                )
        ) {
            if (!entry.logo.isNullOrBlank()) {
                AsyncImage(
                    model = entry.logo,
                    contentDescription = entry.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = entry.name,
                    color = RaptorTextDim,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(8.dp)
                )
            }

            if (entry.rating != null && entry.rating > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF1E88E5))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = String.format("%.1f", entry.rating),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Coração pequeno na capa, também acessível pelo controle (D-pad
            // para cima/esquerda + OK favorita; OK no centro abre o filme).
            var heartFocused by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(
                        width = if (heartFocused) 1.5.dp else 0.dp,
                        color = if (heartFocused) RaptorGreen else Color.Transparent,
                        shape = RoundedCornerShape(5.dp)
                    )
                    .onFocusChanged { heartFocused = it.isFocused }
                    .clickable(onClick = onStar)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isFavorite) "♥" else "♡",
                    color = if (isFavorite) Color(0xFFFF5C8A) else Color.White,
                    fontSize = 11.sp
                )
            }

            if (focused) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = "▶",
                        color = RaptorGreen,
                        fontSize = 22.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
            }
        }

        Text(
            text = entry.name,
            color = RaptorText,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, top = 5.dp)
        )
    }
}

@Composable
fun PosterGrid(
    items: List<MediaEntry>,
    favoriteIds: Set<String>,
    onClick: (MediaEntry) -> Unit,
    onStar: (MediaEntry) -> Unit,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    columns: Int = 6,
    // false enquanto o player está aberto: ao fechar, o foco volta ao pôster
    // que abriu o vídeo, na mesma posição da grade.
    active: Boolean = true
) {
    val gridState = rememberLazyGridState()
    var focusedId by remember { mutableStateOf<String?>(null) }
    val requesters = remember(items) { List(items.size) { FocusRequester() } }
    var wasActive by remember { mutableStateOf(active) }

    LaunchedEffect(active, items) {
        if (active && !wasActive) {
            val id = focusedId
            if (id != null) {
                val index = items.indexOfFirst { it.id == id }
                if (index >= 0) {
                    val visible = gridState.layoutInfo.visibleItemsInfo
                        .any { it.key == id }
                    if (!visible) gridState.scrollToItem(index)
                    // O item pode ter saído da composição enquanto o player
                    // estava aberto: espera um frame antes de pedir o foco.
                    delay(60L)
                    requesters.getOrNull(index)?.requestFocus()
                }
            }
        }
        wasActive = active
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items.size, key = { items[it].id }) { index ->
            val entry = items[index]
            PosterCard(
                entry = entry,
                isFavorite = entry.id in favoriteIds,
                onClick = { onClick(entry) },
                onStar = { onStar(entry) },
                modifier = Modifier
                    .focusRequester(requesters[index])
                    .onFocusChanged { if (it.isFocused) focusedId = entry.id }
            )
        }
    }
}

// ------------------------------------------------------ barra de favoritos

/**
 * Faixa horizontal "♥ Favoritos" no topo de Filmes e Séries, visível em
 * qualquer pasta (igual ao site). Compacta para não roubar espaço das capas.
 */
@Composable
fun FavoriteStrip(
    favorites: List<MediaEntry>,
    onClick: (MediaEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favorites.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(RaptorSurfaceHigh.copy(alpha = 0.3f))
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "♥ Favoritos",
            color = Color(0xFFFF5C8A),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(end = 10.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(count = favorites.size, key = { favorites[it].id }) { index ->
                val entry = favorites[index]
                var focused by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .size(width = 34.dp, height = 48.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(RaptorSurfaceHigh)
                        .border(
                            width = if (focused) 1.5.dp else 0.dp,
                            color = if (focused) RaptorGreen else Color.Transparent,
                            shape = RoundedCornerShape(5.dp)
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .clickable { onClick(entry) }
                ) {
                    if (!entry.logo.isNullOrBlank()) {
                        AsyncImage(
                            model = entry.logo,
                            contentDescription = entry.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = entry.name.take(1).uppercase(),
                            color = RaptorTextDim,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    Text(
                        text = "♥",
                        color = Color(0xFFFF5C8A),
                        fontSize = 9.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(2.dp)
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------------------- paginação

/** Itens desenhados por página — mesmo valor da versão da LG (60). */
const val PAGE_SIZE = 60

/**
 * Barra "◀ Voltar / Página X de Y / Próximo ▶" no fim da lista.
 *
 * Igual à LG: a pasta inteira fica no índice, mas só 60 itens são criados por
 * vez. É o que deixa a abertura de Filmes/Séries leve no Fire TV antigo.
 */
@Composable
fun PagerBar(
    page: Int,
    pageCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pageCount <= 1) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PagerButton("◀ Voltar", enabled = page > 0, onClick = onPrev)
        Text(
            text = "Página ${page + 1} de $pageCount",
            color = RaptorTextDim,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        PagerButton("Próximo ▶", enabled = page < pageCount - 1, onClick = onNext)
    }
}

@Composable
private fun PagerButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (focused && enabled) RaptorGreen.copy(alpha = 0.18f) else RaptorSurfaceHigh
            )
            .border(
                width = 1.5.dp,
                color = if (focused && enabled) RaptorGreen else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (enabled) RaptorGreen else RaptorTextDim.copy(alpha = 0.5f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ------------------------------------------------------------- linha de canal

@Composable
fun ChannelRow(
    number: Int,
    entry: MediaEntry,
    isFavorite: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onStar: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> RaptorGreen.copy(alpha = 0.14f)
                    focused -> RaptorSurfaceHigh
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (selected || focused) 1.dp else 0.dp,
                color = when {
                    selected -> RaptorGreen.copy(alpha = 0.6f)
                    focused -> RaptorGreen
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = number.toString(),
            color = RaptorTextDim.copy(alpha = 0.7f),
            fontSize = 10.sp,
            modifier = Modifier.width(30.dp)
        )

        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(RaptorSurfaceHigh)
        ) {
            if (!entry.logo.isNullOrBlank()) {
                AsyncImage(
                    model = entry.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp)
                )
            }
        }

        Spacer(Modifier.width(9.dp))

        Text(
            text = entry.name,
            color = if (selected) RaptorGreen else RaptorText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box(
            Modifier
                .clip(RoundedCornerShape(6.dp))
                // Mesmo caso do pôster: o coração não entra na navegação do
                // controle. O foco fica na linha do canal (OK seleciona).
                .focusProperties { canFocus = false }
                .clickable(onClick = onStar)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = if (isFavorite) "♥" else "♡",
                color = if (isFavorite) Color(0xFFFF5C8A) else RaptorTextDim,
                fontSize = 11.sp
            )
        }
    }
}

// ---------------------------------------------------------------- utilidades

@Composable
fun LoadingBox(text: String = "Carregando…") {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = RaptorGreen, strokeWidth = 2.dp)
            Spacer(Modifier.height(10.dp))
            Text(text, color = RaptorTextDim, fontSize = 12.sp)
        }
    }
}

@Composable
fun EmptyBox(text: String, action: (@Composable () -> Unit)? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = RaptorTextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
            if (action != null) {
                Spacer(Modifier.height(10.dp))
                action()
            }
        }
    }
}

@Composable
fun ErrorBox(text: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onRetry) { Text("Tentar novamente") }
        }
    }
}
