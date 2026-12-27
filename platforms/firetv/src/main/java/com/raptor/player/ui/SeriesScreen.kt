package com.raptor.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.raptor.player.BuildConfig
import com.raptor.player.data.Category
import com.raptor.player.data.ContentStore
import com.raptor.player.data.Episode
import com.raptor.player.data.MediaEntry
import com.raptor.player.data.MediaKind
import com.raptor.player.data.PlaylistSource
import com.raptor.player.data.Season
import com.raptor.player.data.SeriesDetail
import com.raptor.player.ui.theme.RaptorGreen
import com.raptor.player.ui.theme.RaptorOutline
import com.raptor.player.ui.theme.RaptorSurfaceHigh
import com.raptor.player.ui.theme.RaptorText
import com.raptor.player.ui.theme.RaptorTextDim
import kotlinx.coroutines.delay

/**
 * Séries em três níveis, como o usuário pediu:
 *   categoria (ex.: "Series | Netflix") -> série -> temporada -> episódio
 *
 * Nada de episódio solto na grade: a grade mostra apenas séries. Os episódios
 * só aparecem depois de abrir a série e escolher a temporada.
 */
@Composable
fun SeriesScreen(
    source: PlaylistSource,
    favorites: List<MediaEntry>,
    recents: List<MediaEntry>,
    cacheKey: String = "",
    refreshKey: Int = 0,
    active: Boolean = true,
    prefs: com.raptor.player.data.Prefs? = null,
    onPlayEpisode: (queue: List<PlayItem>, index: Int, series: MediaEntry) -> Unit,
    onToggleFavorite: (MediaEntry) -> Unit
) {
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var allItems by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var categoriesReady by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var itemsLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    var filter by remember { mutableStateOf(Filter.ALL) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    // Busca em todas as pastas (igual à LG): o índice só é baixado quando o
    // usuário digita 2+ letras, nunca ao entrar na aba.
    var searchIndex by remember { mutableStateOf<List<MediaEntry>?>(null) }
    var searchLoading by remember { mutableStateOf(false) }

    // Série aberta (null = grade de séries).
    var opened by remember { mutableStateOf<MediaEntry?>(null) }
    var detail by remember { mutableStateOf<SeriesDetail?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var detailTick by remember { mutableIntStateOf(0) }

    val base = cacheKey
    // Muda quando as pastas terminam de carregar. Os itens esperam por isso
    // para não baixar a pasta errada antes da hora.
    var catsVersion by remember { mutableIntStateOf(0) }

    // Pastas da aba (leves). Ao entrar, o app já as baixou — aqui só reaproveita.
    LaunchedEffect(retry, refreshKey) {
        error = null

        val cached = ContentStore.cachedCategories(base, MediaKind.SERIES)
        if (cached != null) {
            categories = cached
            categoriesReady = true
            loading = false
        } else {
            loading = categories.isEmpty()
            try {
                categories = kotlinx.coroutines.withTimeout(LOAD_TIMEOUT_MS) {
                    ContentStore.categories(source, base, MediaKind.SERIES)
                }
                categoriesReady = true
            } catch (e: Throwable) {
                error = loadErrorMessage(e, "as séries")
            } finally {
                loading = false
            }
        }

        if (categoriesReady) {
            // Filmes/Séries nunca abrem em "Tudo": volta na última pasta usada
            // ou entra na primeira. A lista completa passa de 8 MB.
            val saved = ContentStore.lastFolder(base, MediaKind.SERIES)
            var escolhida = when {
                saved != null && categories.any { it.id == saved } -> saved
                categories.isNotEmpty() -> categories.first().id
                else -> null
            }
            if (escolhida != null && ContentStore.cachedItems(base, MediaKind.SERIES, escolhida).isNullOrEmpty()) {
                val cheia = kotlinx.coroutines.withTimeout(LOAD_TIMEOUT_MS) {
                    ContentStore.firstNonEmptyCategory(source, base, MediaKind.SERIES, categories)
                }
                if (cheia != null) escolhida = cheia
            }
            selectedCategory = escolhida
            catsVersion++
        }
    }

    // Itens SÓ da pasta escolhida.
    LaunchedEffect(selectedCategory, catsVersion) {
        if (!categoriesReady) return@LaunchedEffect
        val folder = selectedCategory
        if (folder == null) {
            allItems = emptyList()
            itemsLoading = false
            return@LaunchedEffect
        }

        ContentStore.cachedItems(base, MediaKind.SERIES, folder)?.let { list ->
            allItems = list
            itemsLoading = false
            return@LaunchedEffect
        }

        itemsLoading = true
        allItems = emptyList()
        error = null
        try {
            allItems = kotlinx.coroutines.withTimeout(LOAD_TIMEOUT_MS) {
                ContentStore.items(source, base, MediaKind.SERIES, folder)
            }
        } catch (e: Throwable) {
            error = loadErrorMessage(e, "as séries")
        } finally {
            itemsLoading = false
        }
    }

    // Busca global da aba: baixa o índice uma vez, só depois de digitar.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2 || searchIndex != null || searchLoading) return@LaunchedEffect
        // Aba já pesquisada antes: reaproveita o índice sem tocar na rede.
        ContentStore.cachedSearch(base, MediaKind.SERIES)?.let {
            searchIndex = it
            return@LaunchedEffect
        }
        searchLoading = true
        try {
            searchIndex = kotlinx.coroutines.withTimeout(LOAD_TIMEOUT_MS) {
                ContentStore.searchIndex(source, base, MediaKind.SERIES)
            }
        } catch (_: Throwable) {
            // Sem o índice a busca continua na pasta aberta.
        } finally {
            searchLoading = false
        }
    }

    val favoritesSeries = remember(favorites) { favorites.filter { it.kind == MediaKind.SERIES } }
    val recentsSeries = remember(recents) { recents.filter { it.kind == MediaKind.SERIES } }
    val favoriteIds = remember(favoritesSeries) { favoritesSeries.mapTo(HashSet()) { it.id } }

    // Abre a série e monta temporadas/episódios.
    LaunchedEffect(opened?.id, detailTick) {
        val entry = opened ?: run {
            detail = null
            detailError = null
            return@LaunchedEffect
        }
        detailLoading = true
        detailError = null
        detail = null
        try {
            val info = source.seriesDetail(entry.id)
            if (info == null) {
                detailError = "Não foi possível abrir esta série."
            } else {
                detail = if (info.name.isBlank()) info.copy(name = entry.name) else info
            }
        } catch (e: Exception) {
            detailError = e.message ?: "Não foi possível abrir esta série."
        } finally {
            detailLoading = false
        }
    }

    val current = opened
    if (current != null) {
        BackHandler { opened = null }
        SeriesDetailView(
            entry = current,
            detail = detail,
            loading = detailLoading,
            error = detailError,
            isFavorite = current.id in favoriteIds,
            onBack = { opened = null },
            onRetry = { detailTick++ },
            onStar = { onToggleFavorite(current) },
            prefs = prefs,
            onPlayEpisode = onPlayEpisode,
            active = active
        )
        return
    }

    if (loading) {
        LoadingBox("Carregando séries…")
        return
    }
    if (error != null) {
        ErrorBox(error ?: "", onRetry = { retry++ })
        return
    }

    // Só a pasta atual está em memória; a contagem das outras não é conhecida.
    val counts = remember(allItems, selectedCategory) {
        val folder = selectedCategory
        if (folder == null) emptyMap() else mapOf(folder to allItems.size)
    }

    val trimmedQuery = query.trim()
    val searching = trimmedQuery.isNotBlank()

    val visible = remember(filter, selectedCategory, trimmedQuery, allItems, favoritesSeries, recentsSeries, searchIndex) {
        val base = when {
            // Busca em todas as pastas da aba (igual à LG). Enquanto o índice
            // não chega, procura só na pasta aberta.
            searching -> searchIndex ?: allItems
            filter == Filter.FAVORITES -> favoritesSeries
            filter == Filter.RECENTS -> recentsSeries
            else -> allItems.filter {
                selectedCategory == null || selectedCategory in it.allCategoryIds()
            }
        }
        if (!searching) base
        else base.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
    }

    Row(Modifier.fillMaxSize()) {
        CategoryPanel(
            categories = categories,
            filter = filter,
            onFilter = { filter = it },
            selectedCategory = selectedCategory,
            onCategory = {
                selectedCategory = it
                ContentStore.rememberFolder(base, MediaKind.SERIES, it)
            },
            counts = counts,
            totalCount = allItems.size,
            favoritesCount = favoritesSeries.size,
            recentsCount = recentsSeries.size,
            modifier = Modifier.width(196.dp),
            showAll = false,
            showSearch = BuildConfig.FLAVOR != "firetv"
        )

        Box(
            Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(RaptorOutline.copy(alpha = 0.45f))
        )

        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Busca séries",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (searching) {
                        "${visible.size} resultados" + when {
                            searchLoading -> " · buscando em todas as pastas…"
                            searchIndex != null -> " · todas as pastas"
                            else -> " · nesta pasta"
                        }
                    } else {
                        "${visible.size} séries"
                    },
                    color = RaptorTextDim,
                    fontSize = 11.sp
                )
            }

            val favStripItems = if (filter == Filter.FAVORITES) emptyList() else favoritesSeries
            FavoriteStrip(
                favorites = favStripItems,
                onClick = { opened = it }
            )

            when {
                itemsLoading && allItems.isEmpty() -> LoadingBox("Carregando séries…")

                visible.isEmpty() -> EmptyBox(
                    if (searching) "Nenhum resultado para \"$trimmedQuery\"."
                    else when (filter) {
                        Filter.FAVORITES -> "Nenhuma série favorita."
                        Filter.RECENTS -> "Nenhuma série vista ainda."
                        Filter.ALL -> "Nenhuma série nesta categoria."
                    }
                )

                else -> {
                    // Sem paginação: a pasta inteira rola seguida, igual aos
                    // filmes. A grade é lazy — só os pôsteres visíveis são
                    // criados e baixados, então não pesa.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val columns = (maxWidth.value / 128f).toInt().coerceIn(2, 10)
                        PosterGrid(
                            items = visible,
                            favoriteIds = favoriteIds,
                            onClick = { opened = it },
                            onStar = onToggleFavorite,
                            columns = columns,
                            active = active
                        )
                    }
                }
            }
        }
    }
}

// --------------------------------------------------------------- detalhe

/** "Series | Netflix" e "Filmes | ..." são pastas da lista, não gêneros. */
private fun isFolderGenre(value: String): Boolean {
    val lower = value.lowercase()
    return lower.startsWith("series |") || lower.startsWith("series|") ||
        lower.startsWith("filmes |") || lower.startsWith("filmes|")
}

@Composable
private fun SeriesDetailView(
    entry: MediaEntry,
    detail: SeriesDetail?,
    loading: Boolean,
    error: String?,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onStar: () -> Unit,
    prefs: com.raptor.player.data.Prefs? = null,
    onPlayEpisode: (List<PlayItem>, Int, MediaEntry) -> Unit,
    active: Boolean = true
) {
    var seasonIndex by remember(detail?.id) { mutableIntStateOf(0) }
    var backFocused by remember { mutableStateOf(false) }
    var starFocused by remember { mutableStateOf(false) }
    var favBtnFocused by remember { mutableStateOf(false) }
    val seasons: List<Season> = detail?.seasons.orEmpty()
    val lastEpisode = prefs?.lastEpisode(entry.id)
    // Volta na temporada do último episódio assistido ao reabrir a série.
    LaunchedEffect(detail?.id, lastEpisode?.id) {
        val last = lastEpisode ?: return@LaunchedEffect
        val idx = seasons.indexOfFirst { s ->
            s.episodes.any { ep ->
                (last.id.isNotBlank() && ep.id == last.id) ||
                    (ep.season == last.season && ep.number == last.number)
            }
        }
        if (idx >= 0) seasonIndex = idx
    }
    val safeIndex = seasonIndex.coerceIn(0, (seasons.size - 1).coerceAtLeast(0))
    val season = seasons.getOrNull(safeIndex)

    // Fila da série inteira: "Próximo" segue para o episódio seguinte,
    // inclusive na virada de temporada.
    val flatEpisodes = remember(seasons) { seasons.flatMap { it.episodes } }
    val playQueue = remember(flatEpisodes, detail?.name) {
        val seriesName = detail?.name.orEmpty()
        flatEpisodes.map { ep ->
            PlayItem(ep.url, "$seriesName · T${ep.season}E${ep.number} · ${ep.title}")
        }
    }
    val indexById = remember(flatEpisodes) {
        flatEpisodes.withIndex().associate { it.value.id to it.index }
    }

    // Ao abrir a série, mostramos temporadas/episódios para o usuário escolher.
    // O episódio só toca quando ele seleciona um (não automático). A emenda
    // automática entre episódios continua no PlayerScreen via autoAdvance.

    Column(Modifier.fillMaxSize()) {

        // ------------------------------------------------------- barra voltar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RaptorSurfaceHigh.copy(alpha = 0.55f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (backFocused) RaptorGreen.copy(alpha = 0.16f) else RaptorSurfaceHigh)
                    .border(
                        width = if (backFocused) 1.5.dp else 0.dp,
                        color = if (backFocused) RaptorGreen else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { backFocused = it.isFocused }
                    .clickable(onClick = onBack)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "← Séries",
                    color = if (backFocused) RaptorGreen else RaptorGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = detail?.name ?: entry.name,
                color = RaptorText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        when {
            loading -> LoadingBox("Carregando temporadas e episódios…")

            error != null -> ErrorBox(error, onRetry = onRetry)

            detail == null || seasons.isEmpty() -> EmptyBox(
                "Esta série não tem episódios disponíveis na lista."
            )

            else -> Row(Modifier.fillMaxSize()) {

                // -------------------------------------------- capa + favorito
                BoxWithConstraints(
                    Modifier
                        .width(150.dp)
                        .fillMaxHeight()
                        .background(RaptorSurfaceHigh.copy(alpha = 0.3f))
                        .padding(10.dp)
                ) {
                    // Só a capa e o botão de favoritar: gênero, ano, nota,
                    // sinopse e elenco saíram para dar espaço aos episódios.
                    val posterWidth = maxWidth
                    val posterHeight = (posterWidth * 1.5f)
                        .coerceAtMost(maxHeight - 46.dp)
                    Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .width(posterWidth)
                            .height(posterHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(RaptorSurfaceHigh)
                    ) {
                        val art = detail.cover ?: entry.logo
                        if (!art.isNullOrBlank()) {
                            AsyncImage(
                                model = art,
                                contentDescription = detail.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = detail.name,
                                color = RaptorTextDim,
                                fontSize = 11.sp,
                                modifier = Modifier.align(Alignment.Center).padding(8.dp)
                            )
                        }

                        if (detail.rating != null && detail.rating > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFF1E88E5))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = String.format("%.1f", detail.rating),
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Coração pequeno junto da capa.
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (starFocused) RaptorGreen.copy(alpha = 0.3f)
                                    else Color.Black.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = if (starFocused) 1.dp else 0.dp,
                                    color = if (starFocused) RaptorGreen else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .onFocusChanged { starFocused = it.isFocused }
                                .clickable(onClick = onStar)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isFavorite) "♥" else "♡",
                                color = if (isFavorite) Color(0xFFFF5C8A) else Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // Botão "♥ Favoritar" na mesma tela da capa, temporadas
                    // e episódios — fácil de achar com o controle.
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (favBtnFocused) RaptorGreen.copy(alpha = 0.25f)
                                else RaptorSurfaceHigh
                            )
                            .border(
                                width = if (favBtnFocused) 1.5.dp else 1.dp,
                                color = if (favBtnFocused) RaptorGreen
                                else if (isFavorite) Color(0xFFFF5C8A) else RaptorOutline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .onFocusChanged { favBtnFocused = it.isFocused }
                            .clickable(onClick = onStar)
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isFavorite) "♥ Favorito" else "♡ Favoritar",
                            color = if (isFavorite) Color(0xFFFF5C8A) else RaptorText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    }
                }

                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(RaptorOutline.copy(alpha = 0.45f))
                )

                // -------------------------------------- temporadas + episódios
                // Temporadas pequenas e fixas no topo; a lista de episódios
                // ocupa todo o resto, com barra de rolagem visível à direita
                // para saber onde você está na lista.
                Column(Modifier.weight(1f).fillMaxHeight().padding(12.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(count = seasons.size, key = { seasons[it].number }) { index ->
                            val item = seasons[index]
                            val selected = index == safeIndex
                            var chipFocused by remember { mutableStateOf(false) }
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        when {
                                            selected -> RaptorGreen.copy(alpha = 0.2f)
                                            chipFocused -> RaptorGreen.copy(alpha = 0.12f)
                                            else -> RaptorSurfaceHigh
                                        }
                                    )
                                    .border(
                                        width = if (selected || chipFocused) 1.dp else 0.dp,
                                        color = if (selected || chipFocused) RaptorGreen else Color.Transparent,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .onFocusChanged { chipFocused = it.isFocused }
                                    .clickable { seasonIndex = index }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "T${item.number}",
                                        color = if (selected) RaptorGreen else RaptorText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${item.episodes.size} ep.",
                                        color = RaptorTextDim,
                                        fontSize = 8.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val episodes = season?.episodes.orEmpty()
                    val last = lastEpisode
                    // O "▶ VISTO / Continuar" vale para a série inteira (todas
                    // as temporadas), igual ao site: fica sempre ACIMA do ep 1.
                    val continueFlatIndex = remember(flatEpisodes, last) {
                        if (last == null) -1 else flatEpisodes.indexOfFirst { ep ->
                            (last.id.isNotBlank() && ep.id == last.id) ||
                                (ep.season == last.season && ep.number == last.number)
                        }
                    }
                    val continueOffset = if (continueFlatIndex >= 0) 1 else 0
                    val listState = rememberLazyListState()
                    // Ao trocar de temporada, volta ao topo da lista.
                    LaunchedEffect(seasonIndex) { listState.scrollToItem(0) }
                    // Ao fechar o player, o foco e a rolagem voltam ao episódio
                    // que estava selecionado (mesmo comportamento do Vega).
                    var focusedEpisodeId by remember {
                        mutableStateOf<String?>(null)
                    }
                    val episodeRequesters = remember(episodes) {
                        List(episodes.size) { FocusRequester() }
                    }
                    var wasActive by remember { mutableStateOf(active) }
                    LaunchedEffect(active, episodes) {
                        if (active && !wasActive) {
                            val id = focusedEpisodeId
                            if (id != null) {
                                val index = episodes.indexOfFirst { it.id == id }
                                if (index >= 0) {
                                    if (listState.layoutInfo.visibleItemsInfo
                                        .none { it.key == id }
                                    ) {
                                        // Antes dos episódios: cabeçalho e "▶ VISTO".
                                        listState.scrollToItem(index + 1 + continueOffset)
                                    }
                                    delay(60L)
                                    episodeRequesters.getOrNull(index)?.requestFocus()
                                }
                            }
                        }
                        wasActive = active
                    }
                    // A barra aparece ao tocar/rolar e some depois de 1,4 s,
                    // como a barra de rolagem padrão do Android.
                    var barVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(barVisible, listState.isScrollInProgress) {
                        if (barVisible || listState.isScrollInProgress) {
                            barVisible = true
                            delay(1400L)
                            if (!listState.isScrollInProgress) barVisible = false
                        }
                    }
                    val barAlpha by animateFloatAsState(
                        targetValue = if (barVisible) 1f else 0f,
                        animationSpec = tween(250),
                        label = "scrollbar"
                    )
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    barVisible = true
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                // O Compose não desenha barra de rolagem por
                                // padrão; desenhamos uma aqui para o usuário
                                // ver quanto falta da lista.
                                val info = listState.layoutInfo
                                val total = info.totalItemsCount
                                val visible = info.visibleItemsInfo
                                if (total > 0 && visible.isNotEmpty()) {
                                    val avg = visible.sumOf { it.size } / visible.size.toFloat()
                                    val contentH = avg * total
                                    val viewport = size.height
                                    if (contentH > viewport && barAlpha > 0.01f) {
                                        val first = visible.first()
                                        val scrolled = first.index * avg - first.offset
                                        val thumbH = (viewport * viewport / contentH)
                                            .coerceAtLeast(24.dp.toPx())
                                        val travel = viewport - thumbH
                                        val y = (scrolled / (contentH - viewport) * travel)
                                            .coerceIn(0f, travel)
                                        val barW = 3.dp.toPx()
                                        drawRoundRect(
                                            color = RaptorOutline.copy(alpha = 0.35f * barAlpha),
                                            topLeft = Offset(size.width - barW, 0f),
                                            size = Size(barW, viewport),
                                            cornerRadius = CornerRadius(barW / 2)
                                        )
                                        drawRoundRect(
                                            color = RaptorGreen.copy(alpha = barAlpha),
                                            topLeft = Offset(size.width - barW, y),
                                            size = Size(barW, thumbH),
                                            cornerRadius = CornerRadius(barW / 2)
                                        )
                                    }
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 10.dp, end = 8.dp)
                    ) {
                        item(key = "ep-header") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "EPISÓDIOS · TEMPORADA ${season?.number ?: 1}",
                                    color = RaptorGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${episodes.size} episódios",
                                    color = RaptorTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        if (continueFlatIndex >= 0) {
                            val ce = flatEpisodes[continueFlatIndex]
                            item(key = "ep-continue-${ce.id}") {
                                EpisodeRow(
                                    episode = ce,
                                    label = "Continuar T${ce.season} E${ce.number} — ${ce.title}",
                                    highlight = true,
                                    onPlay = {
                                        val si = seasons.indexOfFirst { s -> s.episodes.contains(ce) }
                                        if (si >= 0) seasonIndex = si
                                        onPlayEpisode(playQueue, continueFlatIndex, entry)
                                    }
                                )
                            }
                        }

                        items(count = episodes.size, key = { episodes[it].id }) { index ->
                            EpisodeRow(
                                episode = episodes[index],
                                modifier = Modifier
                                    .focusRequester(episodeRequesters[index])
                                    .onFocusChanged {
                                        if (it.isFocused) {
                                            focusedEpisodeId = episodes[index].id
                                        }
                                    },
                                onPlay = {
                                    val ep = episodes[index]
                                    onPlayEpisode(playQueue, indexById[ep.id] ?: 0, entry)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    highlight: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    highlight -> RaptorGreen.copy(alpha = 0.18f)
                    focused -> RaptorGreen.copy(alpha = 0.12f)
                    else -> RaptorSurfaceHigh.copy(alpha = 0.4f)
                }
            )
            .border(
                width = if (focused || highlight) 1.dp else 0.dp,
                color = if (focused || highlight) RaptorGreen else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onPlay)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(if (highlight) 62.dp else 40.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(RaptorGreen.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (highlight) "▶ VISTO" else if (episode.number > 0) episode.number.toString() else "•",
                color = RaptorGreen,
                fontSize = if (highlight) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = label ?: episode.title,
                color = RaptorText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val extra = listOfNotNull(
                if (episode.number > 0) "T${episode.season} E${episode.number}" else null,
                episode.duration
            ).joinToString(" · ")
            if (extra.isNotBlank()) {
                Text(extra, color = RaptorTextDim, fontSize = 9.sp)
            }
        }

        Box(
            Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(RaptorGreen)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text("▶", color = Color(0xFF00210F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
