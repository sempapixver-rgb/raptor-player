package com.raptor.player.ui

import android.view.ViewGroup
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.raptor.player.ui.theme.RaptorGreen
import com.raptor.player.ui.theme.RaptorSurfaceHigh
import com.raptor.player.ui.theme.RaptorText
import com.raptor.player.ui.theme.RaptorTextDim
import kotlinx.coroutines.delay

/** Same constants and watchdog as the Vega OS Live player (PlayerScreen.tsx). */
private const val MAX_RETRIES = 3
private const val MAX_AUTOPLAY_TRIES = 8
private const val NO_DATA_TIMEOUT_MS = 12_000L
private const val STALL_TIMEOUT_MS = 10_000L
private const val TICK_MS = 500L

/** URL nova para forcar conexao limpa na reconexao (igual ao freshUrl do Vega). */
internal fun freshUrl(url: String): String {
    if (url.isBlank()) return url
    val separator = if ('?' in url) "&" else "?"
    return url + separator + "r=" + System.currentTimeMillis()
}

/** One sample video. */
data class DemoPlayItem(
    val url: String,
    val title: String,
    val id: String = url
)

/**
 * Player for the store edition's sample videos. Uses Android's own player,
 * with no media-format libraries. The reconnect/watchdog logic is ported from
 * the Vega OS Live player so a frozen image recreates the decoder instead of
 * staying stuck.
 */
@Composable
fun DemoPlayerScreen(
    url: String,
    title: String,
    onClose: () -> Unit,
    queue: List<DemoPlayItem> = emptyList(),
    startIndex: Int = 0,
    autoAdvance: Boolean = false,
    showCastButton: Boolean = false,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onOpened: ((String) -> Unit)? = null,
    savedPosition: Long = 0L,
    onSavePosition: ((Long) -> Unit)? = null
) {
    val items = remember(queue, url, title) {
        if (queue.isNotEmpty()) queue else listOf(DemoPlayItem(url, title))
    }
    var index by remember(items) {
        mutableIntStateOf(startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    val current = items.getOrNull(index) ?: DemoPlayItem(url, title)

    var attempt by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Opening an episode marks it as "VISTO" for the "VISTO / Continuar" row.
    LaunchedEffect(current.id) {
        onOpened?.invoke(current.id)
    }
    LaunchedEffect(current.id) {
        attempt = 0
        errorText = null
    }

    val playUrl = remember(current.url, attempt) {
        if (attempt > 0) freshUrl(current.url) else current.url
    }

    BackHandler(onBack = onClose)

    val fail = { reason: String ->
        if (attempt < MAX_RETRIES) {
            attempt += 1
            reload += 1
        } else {
            errorText = reason
        }
    }

    val retryAll = {
        attempt = 0
        errorText = null
        reload += 1
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionCenter -> errorText != null
                    Key.Back -> {
                        onClose()
                        true
                    }
                    else -> false
                }
            }
    ) {
        // Recria o VideoView (e o MediaPlayer interno) a cada reconexao:
        // e a correcao do Vega OS Live para imagem congelada.
        key(reload, current.url) {
            DemoPlayerInstance(
                url = playUrl,
                title = current.title,
                savedPosition = savedPosition,
                autoAdvance = autoAdvance,
                hasNext = index < items.lastIndex,
                onAdvance = {
                    attempt = 0
                    errorText = null
                    index += 1
                },
                onEnded = {
                    if (!autoAdvance) onClose()
                },
                onFail = fail,
                onSavePosition = onSavePosition,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                onClose = onClose
            )
        }

        if (errorText != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9000000))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Unable to open this video",
                        color = RaptorText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = errorText.orEmpty(),
                        color = RaptorTextDim,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val retryFocus = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            delay(100)
                            runCatching { retryFocus.requestFocus() }
                        }
                        Button(
                            onClick = retryAll,
                            modifier = Modifier
                                .height(44.dp)
                                .focusRequester(retryFocus),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RaptorGreen,
                                contentColor = Color.Black
                            )
                        ) {
                            Text("Try again", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = onClose,
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = RaptorGreen
                            )
                        ) {
                            Text("Back", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoPlayerInstance(
    url: String,
    title: String,
    savedPosition: Long,
    autoAdvance: Boolean,
    hasNext: Boolean,
    onAdvance: () -> Unit,
    onEnded: () -> Unit,
    onFail: (String) -> Unit,
    onSavePosition: ((Long) -> Unit)?,
    isFavorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
    onClose: () -> Unit
) {
    val videoRef = remember { mutableStateOf<VideoView?>(null) }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    val closeFocus = remember { FocusRequester() }

    val failState = rememberUpdatedState(onFail)
    val advanceState = rememberUpdatedState(onAdvance)
    val endedState = rememberUpdatedState(onEnded)
    val saveState = rememberUpdatedState(onSavePosition)

    var noDataSince by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lastPosition by remember { mutableLongStateOf(-1L) }
    var lastChangeAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var readyRetries by remember { mutableIntStateOf(0) }
    var userPaused by remember { mutableStateOf(false) }
    var prepared by remember { mutableStateOf(false) }

    // Save the position BEFORE releasing the player (never lose the resume point).
    DisposableEffect(url) {
        onDispose {
            val last = videoRef.value?.currentPosition?.toLong() ?: 0L
            if (last > 5L) saveState.value?.invoke(last)
            videoRef.value?.setOnPreparedListener(null)
            videoRef.value?.setOnErrorListener(null)
            videoRef.value?.setOnCompletionListener(null)
            videoRef.value?.stopPlayback()
        }
    }

    LaunchedEffect(url) {
        position = 0L
        duration = 0L
        playing = true
        userPaused = false
        prepared = false
        readyRetries = 0
        noDataSince = System.currentTimeMillis()
        lastPosition = -1L
        lastChangeAt = noDataSince
        delay(60)
        val video = videoRef.value ?: return@LaunchedEffect
        video.setVideoPath(url)
        video.setOnPreparedListener { mp ->
            prepared = true
            noDataSince = System.currentTimeMillis()
            duration = mp.duration.toLong()
            if (savedPosition > 5L && duration > 0L && savedPosition < duration - 2000L) {
                mp.seekTo(savedPosition.toInt())
                position = savedPosition
            }
            if (playing) mp.start()
        }
        video.setOnErrorListener { _, _, _ ->
            failState.value("Unable to play this item. Reconnecting...")
            true
        }
        video.setOnCompletionListener {
            if (autoAdvance && hasNext) {
                advanceState.value()
            } else {
                playing = false
                endedState.value()
            }
        }
    }

    // Watchdog + autoplay retry, same timings as the Vega OS Live player.
    LaunchedEffect(url) {
        var ticks = 0
        while (true) {
            delay(TICK_MS)
            val video = videoRef.value ?: continue
            val current = video.currentPosition.toLong()
            val total = video.duration.toLong()
            val now = System.currentTimeMillis()
            position = current
            if (total > 0L) duration = total

            // Autoplay: insist when prepared but the device refused to start.
            if (prepared && playing && !video.isPlaying && !userPaused) {
                readyRetries += 1
                if (readyRetries <= MAX_AUTOPLAY_TRIES) {
                    delay(500L + readyRetries * 300L)
                    runCatching { video.start() }
                } else {
                    failState.value("Unable to start playback.")
                    break
                }
            } else if (video.isPlaying) {
                readyRetries = 0
            }

            // No data after 12 s (buffer that never starts) is also a freeze.
            if (!prepared && !userPaused && now - noDataSince > NO_DATA_TIMEOUT_MS) {
                failState.value("Server sent no video. Reconnecting...")
                noDataSince = now
            }

            // Frozen frame watchdog: 10 s without position change while playing.
            if (current > 0L && video.isPlaying) {
                if (lastPosition >= 0L && current - lastPosition < 200L) {
                    if (now - lastChangeAt > STALL_TIMEOUT_MS) {
                        failState.value("Video stalled. Reconnecting...")
                        lastPosition = -1L
                        lastChangeAt = now
                    }
                } else {
                    lastPosition = current
                    lastChangeAt = now
                }
            } else if (current > 0L) {
                lastPosition = current
                lastChangeAt = now
            }

            ticks += 1
            if (ticks >= 20) {
                ticks = 0
                if (current > 5L) saveState.value?.invoke(current)
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { closeFocus.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                VideoView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    videoRef.value = this
                }
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xCC000000))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = title,
                color = RaptorText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))

            Slider(
                value = position.toFloat().coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
                valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                onValueChange = {},
                enabled = false,
                colors = SliderDefaults.colors(
                    activeTrackColor = RaptorGreen,
                    thumbColor = RaptorGreen
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControlButton(if (playing) "Pause" else "Play") {
                    playing = !playing
                    userPaused = !playing
                    if (playing) videoRef.value?.start() else videoRef.value?.pause()
                    if (playing) noDataSince = System.currentTimeMillis()
                }
                if (onToggleFavorite != null) {
                    Spacer(Modifier.width(6.dp))
                    ControlButton(if (isFavorite) "♥ Favorito" else "♡ Favoritar", onToggleFavorite)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onClose,
                    modifier = Modifier
                        .height(38.dp)
                        .focusRequester(closeFocus),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = RaptorGreen
                    )
                ) {
                    Text("Close", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ControlButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .padding(end = 5.dp)
            .height(38.dp)
            .sizeIn(minWidth = 60.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = RaptorSurfaceHigh,
            contentColor = RaptorText
        )
    ) {
        Text(label, fontSize = 11.sp)
    }
}
