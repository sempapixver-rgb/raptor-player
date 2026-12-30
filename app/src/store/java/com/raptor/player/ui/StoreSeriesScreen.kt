package com.raptor.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.raptor.player.ui.theme.RaptorBackground
import com.raptor.player.ui.theme.RaptorGreen
import com.raptor.player.ui.theme.RaptorOutline
import com.raptor.player.ui.theme.RaptorSurfaceHigh
import com.raptor.player.ui.theme.RaptorText
import com.raptor.player.ui.theme.RaptorTextDim

/**
 * Episode list for the store edition's sample videos, following the Fire TV
 * library UX: focusable heart on the cover, "♥ Favoritar" button on the detail,
 * "▶ VISTO / Continuar" always above episode 1, and a "♥ Favoritos" filter.
 */
@Composable
fun StoreSeriesScreen(
    items: List<DemoPlayItem>,
    favoriteIds: Set<String>,
    lastId: String?,
    initialFavoritesOnly: Boolean = false,
    onToggleFavorite: (String) -> Unit,
    onPlay: (Int) -> Unit,
    onClose: () -> Unit
) {
    var onlyFavorites by remember { mutableStateOf(initialFavoritesOnly) }
    val visible = remember(items, favoriteIds, onlyFavorites) {
        if (onlyFavorites) items.filter { it.id in favoriteIds } else items
    }
    val favFocus = remember { FocusRequester() }
    val activeId = lastId ?: items.firstOrNull()?.id.orEmpty()
    val activeFav = activeId in favoriteIds

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) {
        runCatching { favFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaptorBackground)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // --------------------------------------------- header + favorite
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RaptorSurfaceHigh)
                    .padding(8.dp)
            ) {
                Text(
                    text = "RAPTOR",
                    color = RaptorGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.Center)
                )
                // Small focusable heart on the cover (D-pad up/left + OK).
                var starFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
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
                        .clickable { onToggleFavorite(activeId) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (activeFav) "♥" else "♡",
                        color = if (activeFav) Color(0xFFFF5C8A) else Color.White,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = StoreDemo.COLLECTION,
                    color = RaptorText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${items.size} sample videos",
                    color = RaptorTextDim,
                    fontSize = 11.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(10.dp))
                // "♥ Favoritar" on the same screen as episodes.
                var favBtnFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (favBtnFocused) RaptorGreen.copy(alpha = 0.25f)
                            else RaptorSurfaceHigh
                        )
                        .border(
                            width = if (favBtnFocused) 1.5.dp else 1.dp,
                            color = if (favBtnFocused) RaptorGreen
                            else if (activeFav) Color(0xFFFF5C8A) else RaptorOutline,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { favBtnFocused = it.isFocused }
                        .focusRequester(favFocus)
                        .clickable { onToggleFavorite(activeId) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (activeFav) "♥ Favorito" else "♡ Favoritar",
                        color = if (activeFav) Color(0xFFFF5C8A) else RaptorText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ----------------------------------------- "♥ Favoritos" strip
        var filterFocused by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (filterFocused) RaptorGreen.copy(alpha = 0.25f) else RaptorSurfaceHigh)
                .border(
                    width = if (filterFocused) 1.5.dp else 1.dp,
                    color = if (onlyFavorites) Color(0xFFFF5C8A) else RaptorOutline,
                    shape = RoundedCornerShape(8.dp)
                )
                .onFocusChanged { filterFocused = it.isFocused }
                .clickable { onlyFavorites = !onlyFavorites }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "♥ Favoritos (${favoriteIds.size})",
                color = if (onlyFavorites) Color(0xFFFF5C8A) else RaptorText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(Modifier.height(10.dp))

        // ------------------------------------------------- episode list
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item(key = "ep-header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "EPISODES",
                        color = RaptorGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${visible.size} videos",
                        color = RaptorTextDim,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            // "▶ VISTO / Continuar" stays above episode 1 for the whole series.
            if (!onlyFavorites) {
                val continueIndex = items.indexOfFirst { it.id == lastId }
                if (continueIndex >= 0) {
                    val ce = items[continueIndex]
                    item(key = "ep-continue-${ce.id}") {
                        EpisodeRow(
                            episode = ce,
                            number = continueIndex + 1,
                            label = "Continuar E${continueIndex + 1} - ${ce.title}",
                            highlight = true,
                            isFavorite = ce.id in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(ce.id) },
                            onPlay = { onPlay(continueIndex) }
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }

            itemsIndexed(visible, key = { _, item -> item.id }) { _, ep ->
                EpisodeRow(
                    episode = ep,
                    number = items.indexOfFirst { it.id == ep.id } + 1,
                    label = ep.title,
                    highlight = !onlyFavorites && ep.id == lastId,
                    isFavorite = ep.id in favoriteIds,
                    onToggleFavorite = { onToggleFavorite(ep.id) },
                    onPlay = { onPlay(items.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)) }
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: DemoPlayItem,
    number: Int,
    label: String,
    highlight: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) RaptorGreen.copy(alpha = 0.12f) else RaptorSurfaceHigh.copy(alpha = 0.5f))
            .border(
                width = if (focused || highlight) 1.dp else 0.dp,
                color = if (focused || highlight) RaptorGreen else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onPlay)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (highlight) 62.dp else 40.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(RaptorGreen.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (highlight) "▶ VISTO" else number.toString(),
                color = RaptorGreen,
                fontSize = if (highlight) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = RaptorText,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isFavorite) "♥" else "♡",
            color = if (isFavorite) Color(0xFFFF5C8A) else RaptorTextDim,
            fontSize = 15.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleFavorite)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
