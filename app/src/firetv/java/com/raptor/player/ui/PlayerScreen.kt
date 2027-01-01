package com.raptor.player.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.raptor.player.BuildConfig
import com.raptor.player.data.Dlna
import com.raptor.player.data.DlnaDevice
import com.raptor.player.data.Prefs
import java.io.FileNotFoundException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/**
 * Enquadramento da imagem. O padrao e NORMAL (imagem inteira, sem cortar).
 * O cliente pode trocar no proprio player e a escolha fica salva.
 */
private enum class ScreenFit(val mode: Int, val label: String) {
    NORMAL(AspectRatioFrameLayout.RESIZE_MODE_FIT, "Normal"),
    ZOOM(AspectRatioFrameLayout.RESIZE_MODE_ZOOM, "Zoom"),
    ESTICAR(AspectRatioFrameLayout.RESIZE_MODE_FILL, "Esticar");

    companion object {
        fun fromMode(mode: Int): ScreenFit =
            values().firstOrNull { it.mode == mode } ?: NORMAL
    }
}

/** Epis├│dios de s├®rie: ponto em que a abertura termina. */
private const val SKIP_OPENING_MS = 40_000L

private data class TrackOption(val label: String, val override: TrackSelectionOverride?)

/** Um item reproduz├¡vel: epis├│dio ou filme/canal. */
data class PlayItem(val url: String, val title: String)

/** Epis├│dio na lista dentro do player (├¡ndice na fila + r├│tulo curto). */
private data class EpisodePick(val index: Int, val label: String, val title: String)

/** Temporada com seus epis├│dios, para escolher sem sair do player. */
private data class SeasonGroup(val season: String, val entries: List<EpisodePick>)

// Mesmo mecanismo do base.apk: o MIME vai explicito para o ExoPlayer
// escolher o analisador certo mesmo quando o servidor responde com
// Content-Type generico (evita travar logo apos o primeiro trecho).
@OptIn(UnstableApi::class)
internal fun mediaItemFor(url: String): ExoMediaItem {
    val mime = Util.getAdaptiveMimeTypeForContentType(Util.inferContentType(url))
    return ExoMediaItem.Builder().setUri(url).apply {
        if (!mime.isNullOrBlank()) setMimeType(mime)
    }.build()
}

/**
 * Corre├º├úo que j├í existe na LG: o servidor ├ás vezes deixa a conex├úo anterior
 * presa e nunca entrega os dados. Um par├ómetro novo for├ºa uma conex├úo limpa.
 * Repetir a URL exata (como o Android fazia) dava "Source error" no filme.
 */
private fun freshUrl(url: String): String {
    val separator = if (url.contains('?')) '&' else '?'
    return "$url${separator}r=${System.currentTimeMillis()}"
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    url: String,
    title: String,
    onClose: () -> Unit,
    queue: List<PlayItem> = emptyList(),
    startIndex: Int = 0,
    autoAdvance: Boolean = false,
    // S├®ries e filmes podem arrastar a barra; canais ao vivo, nunca.
    allowSeek: Boolean = true,
    showCastButton: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(context) { Prefs(context) }

    // A aba define se ├® canal ao vivo. Detectar pela URL classificava filmes
    // .m3u8 como "ao vivo" e ligava o watchdog de reconex├úo no filme.
    val isLive = !allowSeek

    // Sem fila (filme/canal) toca um item s├│. Com fila (s├®rie) os bot├Áes
    // Anterior/Pr├│ximo trocam o epis├│dio sem fechar o player.
    val items = remember(queue, url, title) {
        if (queue.isNotEmpty()) queue else listOf(PlayItem(url, title))
    }
    var index by remember(items) {
        mutableIntStateOf(startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    val current = items.getOrNull(index) ?: PlayItem(url, title)

    var screenFit by remember { mutableStateOf(ScreenFit.fromMode(prefs.screenFitMode())) }
    var showFit by remember { mutableStateOf(false) }
    // Referencia direta do PlayerView: aplica o enquadramento na hora, mesmo
    // com o video tocando (o Compose pode reaproveitar o AndroidView).
    val playerViewRef = remember { arrayOfNulls<PlayerView>(1) }
    var speed by remember { mutableFloatStateOf(1f) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    // Arrastar a barra de tempo: mant├®m o dedo/enquanto o v├¡deo acompanha.
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(0L) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var showSpeed by remember { mutableStateOf(false) }
    var showAudio by remember { mutableStateOf(false) }
    var showSubs by remember { mutableStateOf(false) }
    var audioLabel by remember { mutableStateOf("├üudio") }
    var subsLabel by remember { mutableStateOf("Legendas") }
    // Erro de reprodu├º├úo: aparece quando o v├¡deo n├úo carrega mesmo ap├│s retries.
    var playbackError by remember { mutableStateOf<String?>(null) }
    var retryCount by remember { mutableIntStateOf(0) }
    val retryRef = rememberUpdatedState(retryCount)
    // Guarda do watchdog: nunca recarrega v├¡deo com o app em segundo plano.
    var appInForeground by remember { mutableStateOf(true) }
    val foregroundRef = rememberUpdatedState(appInForeground)
    var userPaused by remember { mutableStateOf(false) }
    val userPausedRef = rememberUpdatedState(userPaused)

    // Transmiss├úo DLNA: o v├¡deo vai direto para a TV, sem espelhar a tela.
    var showCast by remember { mutableStateOf(false) }
    var castLoading by remember { mutableStateOf(false) }
    var castDevices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var castStatus by remember { mutableStateOf<String?>(null) }
    var castDevice by remember { mutableStateOf<DlnaDevice?>(null) }
    val castScope = rememberCoroutineScope()
    val castFocus = remember { FocusRequester() }
    val castRetryFocus = remember { FocusRequester() }

    BackHandler {
        when {
            showCast -> {
                showCast = false
                controlsVisible = true
            }
            showSpeed || showAudio || showSubs || showFit -> {
                showSpeed = false; showAudio = false; showSubs = false; showFit = false
            }
            else -> onClose()
        }
    }

    // Buffer menor que o padr├úo: abre mais r├ípido e usa menos mem├│ria.
    // Causa real do "Source error" (vista no logcat): o servidor responde com
    // redirecionamento 302, ├ás vezes trocando http<->https. O ExoPlayer N├âO
    // segue isso por padr├úo; o navegador da LG segue sozinho ÔÇö por isso l├í
    // funciona. Aqui liberamos o redirecionamento e damos mais tempo de
    // conex├úo, que no celular (Wi-Fi/4G) costuma ser mais lento que no Fire TV.
    // Mesma base do APK de referencia (com.ar.netmixplus): buffer padrao do
    // ExoPlayer (30 s minimo / 60 s maximo), redirecionamento 302 liberado e
    // uma instancia nova do player a cada reconexao. Reciclar a mesma
    // instancia deixava o decodificador de video preso: o video comeca e
    // depois congela (audio segue), que e o relato dos clientes.
    fun buildPlayer(): ExoPlayer {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(30_000)
        // No ao vivo, segmento 404 e trecho que ja saiu da janela do servidor.
        // Abrir o erro na hora deixa o onPlayerError saltar para a borda do
        // vivo; repetir a mesma URL prendia o player em 59,88 s sem imagem.
        val retryPolicy = object : DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long {
                val error = loadErrorInfo.exception
                val gone = error is HttpDataSource.InvalidResponseCodeException ||
                    error is FileNotFoundException
                return if (isLive && gone) C.TIME_UNSET
                       else super.getRetryDelayMsFor(loadErrorInfo).coerceAtMost(2_000L)
            }
        }
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(httpFactory)
                    .setLoadErrorHandlingPolicy(retryPolicy)
            )
            // Mesmo motor do base.apk: DefaultRenderersFactory com extension
            // renderers no modo PREFER. No Fire OS mantemos o padrao, que ja
            // esta estavel e nao pode ser alterado sem autorizacao.
            .setRenderersFactory(
                DefaultRenderersFactory(context).setExtensionRendererMode(
                    if (BuildConfig.FLAVOR == "mobile")
                        DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    else
                        DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                )
            )
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(30_000, 60_000, 2_500, 5_000)
                    .build()
            )
            .build()
    }

    var player by remember { mutableStateOf(buildPlayer()) }
    // Ultimo frame de video processado: base do vigia de imagem congelada.
    val lastFrameAt = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    // Só liga o vigia depois do primeiro frame desta instância do player:
    // em aparelhos que não informam frames o vigia fica desligado em vez de
    // recriar o player sem necessidade.
    val framesSeen = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var stallRebuilds by remember { mutableIntStateOf(0) }

    // Recarrega o item atual do zero. Usado pelo bot├úo "Tentar novamente" e
    // quando o usu├írio aperta play com o player em IDLE/erro.
    fun reloadCurrent() {
        playbackError = null
        userPaused = false
        controlsVisible = true
        player.playWhenReady = true
        player.setMediaItem(mediaItemFor(freshUrl(current.url)))
        player.prepare()
        player.play()
    }

    // Play/pause do usu├írio: decide pelo estado REAL do player, n├úo por
    // playWhenReady. Se o v├¡deo travou carregando, playWhenReady j├í ├® true e
    // o bot├úo antigo PAUSAVA em vez de tocar ÔÇö parecia que o play n├úo funcionava.
    fun togglePlay() {
        // isPlaying ├® true tamb├®m durante BUFFERING. S├│ consideramos "tocando"
        // quando h├í imagem na tela (STATE_READY); sen├úo o bot├úo ÔûÂ pausava um
        // v├¡deo travado carregando e parecia n├úo responder.
        val reallyPlaying = player.isPlaying && player.playbackState == Player.STATE_READY
        if (reallyPlaying) {
            userPaused = true
            player.playWhenReady = false
            player.pause()
        } else {
            userPaused = false
            playbackError = null
            // O usu├írio pediu para tocar de novo: d├í uma nova chance de retry
            // (as 3 tentativas autom├íticas podiam j├í ter se esgotado).
            retryCount = 0
            player.playWhenReady = true
            if (player.playbackState == Player.STATE_IDLE ||
                player.playbackState == Player.STATE_ENDED ||
                player.playbackState == Player.STATE_BUFFERING ||
                player.playerError != null
            ) {
                player.setMediaItem(mediaItemFor(freshUrl(current.url)))
                player.prepare()
            }
            player.play()
        }
    }

    // Troca de epis├│dio: salva a posi├º├úo do anterior, carrega o novo e
    // retoma de onde parou (filmes/s├®ries).
    val currentUrl by rememberUpdatedState(current.url)
    val currentTitle by rememberUpdatedState(current.title)

    var lastUrl by remember { mutableStateOf<String?>(null) }
    var lastTitle by remember { mutableStateOf<String?>(null) }
    val resumeApplied = remember { mutableStateOf(false) }
    val resumeTarget = remember { mutableLongStateOf(0L) }
    val appliedRef = rememberUpdatedState(resumeApplied)
    val targetRef = rememberUpdatedState(resumeTarget)

    /** Recarrega com conexao nova sem perder o ponto atual do video. */
    fun reloadPreservingPosition() {
        val saved = if (!isLive) player.currentPosition else 0L
        if (saved > 5_000L) {
            resumeTarget.longValue = saved
            resumeApplied.value = false
        }
        playbackError = null
        player.playWhenReady = true
        player.setMediaItem(mediaItemFor(freshUrl(currentUrl)))
        player.prepare()
        player.play()
    }

    /**
     * Recria o ExoPlayer do zero, como o base.apk faz a cada play
     * (release + instancia nova). Usado quando a imagem congela com o audio
     * seguindo: o decodificador de video da TV fica preso e somente uma
     * instancia nova o libera.
     */
    fun rebuildPlayer(startAtMs: Long = 0L) {
        val old = player
        playbackError = null
        userPaused = false
        if (!isLive && startAtMs > 5_000L) {
            resumeTarget.longValue = startAtMs
            resumeApplied.value = false
        }
        old.stop()
        old.release()
        playerViewRef[0]?.player = null
        player = buildPlayer()
        playerViewRef[0]?.player = player
        player.playWhenReady = true
        player.setMediaItem(
            mediaItemFor(if (isLive) currentUrl else freshUrl(currentUrl))
        )
        player.prepare()
        player.play()
        framesSeen.set(false)
        lastFrameAt.set(SystemClock.elapsedRealtime())
    }

    /** Move o v├¡deo para um ponto escolhido (barra de tempo ou "Pular abertura"). */
    fun seekTo(ms: Long, reveal: Boolean = true) {
        // Canais ao vivo n├úo t├¬m ponto fixo: seek neles pode travar a transmiss├úo.
        if (isLive) return
        val target = ms.coerceIn(0L, if (duration > 0L) duration else Long.MAX_VALUE)
        // A retomada autom├ítica n├úo pode voltar a acertar depois de um seek manual.
        resumeApplied.value = true
        player.seekTo(target)
        position = target
        scrubPosition = target
        // Seek pelo controle com os controles escondidos NAO abre a barra:
        // assim da para apertar esquerda/direita varias vezes sem perder o foco.
        if (reveal) controlsVisible = true
    }

    // Aviso central de quanto o controle pulou (some sozinho).
    var seekHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(900)
            seekHint = null
        }
    }

    /** 10 s no toque; segurando a tecla acelera ate 5 min. */
    fun remoteStep(repeats: Int): Long = when {
        repeats <= 0 -> 10_000L
        repeats < 10 -> 30_000L
        repeats < 20 -> 60_000L
        else -> 300_000L
    }

    fun stepLabel(step: Long): String {
        val abs = if (step < 0) -step else step
        val label = if (abs >= 60_000L) "${abs / 60_000L} min" else "${abs / 1000L} s"
        return (if (step < 0) "−" else "+") + label
    }

    // S├│ epis├│dios de s├®rie usam fila com avan├ºo autom├ítico. Canais ao vivo
    // e filmes n├úo ganham bot├úo de abertura nem seek manual na barra.
    val isSeries = autoAdvance && items.size > 1

    // Lista de epis├│dios para escolher dentro do player. Os t├¡tulos v├¬m da
    // tela de s├®ries no formato "S├®rie ┬À T1E2 ┬À Nome do epis├│dio".
    val episodeGroups = remember(items) {
        val rex = Regex("""T(\d+)E(\d+)""", RegexOption.IGNORE_CASE)
        val groups = LinkedHashMap<String, MutableList<EpisodePick>>()
        items.forEachIndexed { i, item ->
            val match = rex.find(item.title)
            val season = match?.groupValues?.get(1)?.let { "T$it" } ?: "T1"
            val label = match?.groupValues?.get(2)?.let { "E$it" } ?: "${i + 1}"
            groups.getOrPut(season) { mutableListOf() }
                .add(EpisodePick(i, label, item.title))
        }
        groups.map { (season, entries) -> SeasonGroup(season, entries) }
    }
    val currentGroupIndex = remember(current.title, episodeGroups) {
        val key = Regex("""T(\d+)E""", RegexOption.IGNORE_CASE)
            .find(current.title)?.groupValues?.get(1)?.let { "T$it" }
        episodeGroups.indexOfFirst { it.season == key }.coerceAtLeast(0)
    }
    var pickedGroup by remember { mutableIntStateOf(0) }
    LaunchedEffect(current.url, currentGroupIndex) { pickedGroup = currentGroupIndex }
    val shownGroup = episodeGroups.getOrNull(pickedGroup)

    /** Escolhe um epis├│dio da lista sem fechar o player. */
    fun pickEpisode(target: Int) {
        val t = target.coerceIn(0, items.lastIndex)
        if (t != index) {
            controlsVisible = true
            index = t
        }
    }

    LaunchedEffect(current.url) {
        val previous = lastUrl
        val previousTitle = lastTitle
        if (previous != null && previous != current.url) {
            val pos = player.currentPosition
            if (pos > 5_000L && previousTitle != null && !isLive) {
                runCatching { prefs.saveResumeStable(previousTitle, pos) }
            }
        }
        lastUrl = current.url
        lastTitle = current.title
        position = 0L
        duration = 0L
        scrubbing = false
        scrubPosition = 0L
        isPlaying = true
        playbackError = null
        userPaused = false
        retryCount = 0
        stallRebuilds = 0
        framesSeen.set(false)
        lastFrameAt.set(SystemClock.elapsedRealtime())
        // A chave de retomada ├® o T├ìTULO (est├ível), n├úo a URL (que muda no Xtream).
        resumeTarget.longValue = if (!isLive) prefs.resumeForStable(current.title) else 0L
        resumeApplied.value = false
        // playWhenReady primeiro: garante que o v├¡deo comece sozinho assim que
        // o primeiro frame estiver pronto (canais ao vivo, filmes e s├®ries).
        player.playWhenReady = true
        // Primeira abertura usa a URL exata do servidor, como no base.apk.
        // O cache-buster fica s├│ nas reconex├Áes: some M3U com token na URL
        // rejeita par├ómetro acrescentado.
        player.setMediaItem(mediaItemFor(current.url))
        player.prepare()
        player.play()
    }

    // Aplica a posi├º├úo salva S├ô quando o jogador j├í tem dura├º├úo conhecida.
    // (seekTo antes do prepare ser conclu├¡do ├® ignorado e faz o v├¡deo come├ºar do zero.)
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Filme falhou ao carregar: tenta de novo algumas vezes sem
                // pedir nada ao usu├írio (o servidor costuma recusar a 1┬¬ conex├úo).
                playbackError = error.message ?: "N├úo foi poss├¡vel reproduzir"
                val tries = retryRef.value
                if (tries < 3 && !isLive) {
                    retryCount = tries + 1
                    playbackError = null
                    // URL nova e posi├º├úo preservada: repetir a mesma faz o
                    // servidor devolver o erro; recome├ºar do zero perdia a retomada.
                    rebuildPlayer(player.currentPosition)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_READY) return
                playbackError = null
                // Autoplay: garante que comece sozinho quando o v├¡deo fica pronto.
                // Nunca reativa com o app em segundo plano.
                if (!player.playWhenReady && foregroundRef.value) {
                    player.playWhenReady = true
                    player.play()
                }
                if (!appliedRef.value.value && targetRef.value.longValue > 5_000L) {
                    val dur = player.duration
                    val target = targetRef.value.longValue
                    if (dur > 0L && target < dur - 2_000L) {
                        player.seekTo(target)
                    }
                    appliedRef.value.value = true
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // Watchdog: alguns servidores recusam a primeira conex├úo e o ExoPlayer fica
    // preso em BUFFERING sem disparar onPlayerError. Se o rel├│gio n├úo andar por
    // 10 s, recarregamos o item ÔÇö sem isso o filme abria e ficava preto.
    LaunchedEffect(player) {
        while (true) {
            delay(2_000)
            if (!foregroundRef.value) continue
            if (player.playbackState != Player.STATE_BUFFERING || isLive) continue
            val before = player.currentPosition
            delay(10_000)
            if (player.playbackState != Player.STATE_BUFFERING ||
                player.currentPosition > before + 500L
            ) continue
            val tries = retryRef.value
            if (tries >= 3) {
                playbackError = "O v├¡deo n├úo carregou. Verifique sua conex├úo."
                continue
            }
            retryCount = tries + 1
            rebuildPlayer(if (isLive) 0L else player.currentPosition)
        }
    }

    // Mesma corre├º├úo da LG: em alguns aparelhos o primeiro play() ├® recusado
    // e o v├¡deo fica parado. Insiste algumas vezes se o v├¡deo ficou pronto
    // mas n├úo come├ºou ÔÇö nunca se o usu├írio pausou ou o app saiu de plano.
    // Cada frame de video realmente desenhado atualiza o relogio do vigia.
    // O onVideoFrameProcessingOffset do Media3 1.3.1 só chega quando o
    // renderizador para; para detectar imagem congelada é preciso o
    // VideoFrameMetadataListener, que é chamado a cada frame.
    DisposableEffect(player) {
        val listener = VideoFrameMetadataListener { _, _, _, _ ->
            framesSeen.set(true)
            lastFrameAt.set(SystemClock.elapsedRealtime())
        }
        player.setVideoFrameMetadataListener(listener)
        onDispose { player.clearVideoFrameMetadataListener(listener) }
    }

    // Vigia de imagem congelada (canal, filme e serie): se o player diz que
    // esta tocando e nenhum frame novo chega por 12 s, o decoder de video
    // travou. O base.apk resolve recriando o player; fazemos o mesmo, no
    // maximo 5 vezes por item para nao entrar em loop com stream fora do ar.
    LaunchedEffect(player) {
        while (true) {
            delay(4_000)
            if (!foregroundRef.value || !player.isPlaying ||
                player.playbackState != Player.STATE_READY
            ) {
                lastFrameAt.set(SystemClock.elapsedRealtime())
                continue
            }
            val hasVideo = runCatching {
                player.currentTracks.groups.any { it.type == C.TRACK_TYPE_VIDEO }
            }.getOrDefault(false)
            if (!hasVideo || !framesSeen.get()) continue
            val last = lastFrameAt.get()
            if (last == 0L) {
                lastFrameAt.set(SystemClock.elapsedRealtime())
                continue
            }
            if (SystemClock.elapsedRealtime() - last < 12_000L) {
                stallRebuilds = 0
                continue
            }
            if (stallRebuilds >= 5) {
                playbackError = "A imagem travou. Toque em Tentar novamente."
                continue
            }
            stallRebuilds += 1
            rebuildPlayer(if (isLive) 0L else player.currentPosition)
        }
    }

    LaunchedEffect(current.url) {
        var tries = 0
        while (tries < 8) {
            delay(700L + tries * 500L)
            if (currentUrl != current.url) return@LaunchedEffect
            if (!foregroundRef.value || userPausedRef.value || playbackError != null) continue
            if (player.playbackState == Player.STATE_READY && !player.isPlaying) {
                player.playWhenReady = true
                player.play()
            }
            tries += 1
        }
    }

    // Mantem a tela ligada enquanto o player esta aberto.
    DisposableEffect(player) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Salva a posicao e libera o player ao sair da tela.
    // (Salvar aqui, antes do release: depois do release o position vira 0
    // e o filme/serie recomecava do zero.)
    DisposableEffect(Unit) {
        onDispose {
            val p = playerRef.value
            val pos = runCatching { p.currentPosition }.getOrDefault(0L)
            if (!isLive && pos > 5_000L) {
                runCatching { prefs.saveResumeStable(currentTitle, pos) }
            }
            playerView?.player = null
            runCatching { p.release() }
        }
    }

    // Ao sair do app (home, recentes, tela bloqueada) o v├¡deo para.
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Ao sair do app/homescreen, derruba playWhenReady: s├│ pause()
                // deixava o ExoPlayer com inten├º├úo de tocar e o ├íudio continuava
                // em segundo plano (canais e filmes).
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_PAUSE -> {
                    appInForeground = false
                    player.playWhenReady = false
                    player.pause()
                }
                Lifecycle.Event.ON_START -> appInForeground = true
                Lifecycle.Event.ON_RESUME -> {
                    appInForeground = true
                    if (!userPausedRef.value && player.playbackState != Player.STATE_IDLE) {
                        player.playWhenReady = true
                        player.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Atualiza a interface periodicamente (s├│ quando o valor muda).
    LaunchedEffect(player) {
        while (true) {
            val playingNow = player.isPlaying
            if (playingNow != isPlaying) isPlaying = playingNow
            val pos = player.currentPosition.coerceAtLeast(0)
            if (pos != position) position = pos
            val dur = player.duration
            if (dur != duration) duration = dur
            delay(1000)
        }
    }

    // Salva a posi├º├úo a cada 10 segundos (somente em filmes/epis├│dios).
    LaunchedEffect(player) {
        while (true) {
            delay(10_000)
            if (player.isPlaying && !isLive) {
                val pos = player.currentPosition
                if (pos > 5_000L) runCatching { prefs.saveResumeStable(currentTitle, pos) }
            }
        }
    }

    // Canais ao vivo: se o rel├│gio parar, abrimos de novo com URL nova ÔÇö
    // mesma corre├º├úo da LG. O servidor prende a conex├úo antiga e a imagem
    // some; com o par├ómetro novo a reconex├úo volta na primeira tentativa.
    // Nenhum seek em canal ao vivo, por pedido do usu├írio.
    LaunchedEffect(player, current.url) {
        var lastPosition = -1L
        var stalled = 0
        while (true) {
            delay(10_000)
            if (!isLive || !player.isPlaying ||
                player.playbackState != Player.STATE_READY
            ) {
                lastPosition = -1L
                stalled = 0
                continue
            }
            val pos = player.currentPosition
            if (lastPosition >= 0 && pos <= lastPosition + 500L) stalled += 1 else stalled = 0
            lastPosition = pos
            if (stalled >= 2) {
                // Reabrir no MESMO player deixava a posicao presa e o
                // decoder sem entrada. Instancia nova resolve.
                rebuildPlayer()
                stalled = 0
                lastPosition = -1L
            }
        }
    }

    // Esconde os controles sozinhos (s├│ enquanto o v├¡deo est├í rodando e
    // nenhum menu esta aberto: senao a lista de opcoes sumia no meio do uso).
    LaunchedEffect(controlsVisible, isPlaying, showSpeed, showAudio, showSubs, showFit) {
        if (controlsVisible && isPlaying && !showSpeed && !showAudio && !showSubs && !showFit) {
            delay(4500)
            controlsVisible = false
        }
    }

    // S├®rie: quando um epis├│dio termina, come├ºa o pr├│ximo sozinho.
    DisposableEffect(player, autoAdvance) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && autoAdvance && index < items.lastIndex) {
                    controlsVisible = true
                    index += 1
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // L├¬ as faixas de ├íudio e legenda dispon├¡veis.
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                val audio = ArrayList<TrackOption>()
                val text = ArrayList<TrackOption>()
                tracks.groups.forEach { group ->
                    if (group.type != C.TRACK_TYPE_AUDIO && group.type != C.TRACK_TYPE_TEXT) return@forEach
                    val target = if (group.type == C.TRACK_TYPE_AUDIO) audio else text
                    for (index in 0 until group.length) {
                        if (!group.isTrackSupported(index)) continue
                        val format = group.getTrackFormat(index)
                        val label = format.label
                            ?: format.language
                            ?: if (group.type == C.TRACK_TYPE_AUDIO) "Faixa ${index + 1}" else "Legenda ${index + 1}"
                        target.add(
                            TrackOption(
                                label = label,
                                override = TrackSelectionOverride(group.mediaTrackGroup, index)
                            )
                        )
                    }
                }
                audioTracks = audio
                textTracks = text
                if (audio.size > 1) audioLabel = "├üudio (${audio.size})"
                if (text.isNotEmpty()) subsLabel = "Legendas (${text.size})"
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    fun applyAudio(option: TrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (option?.override == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        } else {
            builder.setOverrideForType(option.override)
        }
        player.trackSelectionParameters = builder.build()
        audioLabel = option?.label ?: "├üudio"
    }

    fun applySubs(option: TrackOption?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (option?.override == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            subsLabel = "Legendas"
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(option.override)
            subsLabel = option.label
        }
        player.trackSelectionParameters = builder.build()
    }

    fun toggleControls() {
        controlsVisible = !controlsVisible
    }

    fun go(delta: Int) {
        val target = (index + delta).coerceIn(0, items.lastIndex)
        if (target != index) {
            controlsVisible = true
            index = target
        }
    }

    fun chooseFit(fit: ScreenFit) {
        screenFit = fit
        prefs.saveScreenFitMode(fit.mode)
        // Aplica imediatamente, sem depender do proximo frame do Compose.
        playerViewRef[0]?.resizeMode = fit.mode
        showFit = false
        controlsVisible = true
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val activity = context.findActivity() ?: return
        runCatching {
            activity.enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }
    }

    fun openCast() {
        showCast = true
        controlsVisible = false
        castStatus = null
        castDevices = emptyList()
        castLoading = true
        castScope.launch {
            val found = Dlna.discover(context)
            castDevices = found
            castLoading = false
            if (found.isEmpty()) {
                castStatus = "Nenhuma TV encontrada. Confira se o celular e a TV est├úo na mesma Wi-Fi."
            }
        }
    }

    fun castTo(device: DlnaDevice) {
        val item = current
        castStatus = "Enviando para ${device.name}ÔÇª"
        castScope.launch {
            Dlna.cast(device, item.url, item.title)
                .onSuccess {
                    castDevice = device
                    // O v├¡deo agora toca na TV: pausa o player local para n├úo
                    // gastar duas conex├Áes da lista.
                    player.pause()
                    showCast = false
                    castStatus = null
                    controlsVisible = true
                }
                .onFailure { error ->
                    castStatus = "N├úo foi poss├¡vel: ${error.message ?: "erro de rede"}"
                }
        }
    }

    fun stopCast() {
        val device = castDevice ?: return
        castScope.launch {
            Dlna.stop(device)
            castDevice = null
            showCast = false
            controlsVisible = true
        }
    }

    // Foco raiz do player: permite usar o D-pad/controle remoto.
    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    var rootSelfFocused by remember { mutableStateOf(true) }
    LaunchedEffect(controlsVisible) {
        delay(60)
        runCatching {
            // Controles vis├¡veis: foco no play (D-pad navega os bot├Áes).
            // Controles escondidos: foco no v├¡deo (qualquer tecla reabre).
            if (controlsVisible) playFocus.requestFocus() else rootFocus.requestFocus()
        }
    }

    // Ao abrir a lista de TVs, leva o foco do controle para o primeiro item.
    LaunchedEffect(showCast, castLoading, castDevices.size) {
        if (!showCast) return@LaunchedEffect
        delay(150)
        runCatching {
            if (castDevices.isNotEmpty()) castFocus.requestFocus()
            else if (!castLoading) castRetryFocus.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onFocusChanged { rootSelfFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    // Bot├Áes de m├¡dia do controle (play/pause e faixas).
                    // Teclas separadas de play/pause de alguns controles.
                    Key.MediaPlay -> {
                        userPaused = false
                        playbackError = null
                        player.playWhenReady = true
                        if (player.playbackState == Player.STATE_IDLE ||
                            player.playbackState == Player.STATE_ENDED
                        ) {
                            player.setMediaItem(mediaItemFor(freshUrl(current.url)))
                            player.prepare()
                        }
                        player.play()
                        controlsVisible = true
                        true
                    }

                    Key.MediaPause -> {
                        userPaused = true
                        player.playWhenReady = false
                        player.pause()
                        controlsVisible = true
                        true
                    }

                    Key.MediaPlayPause -> {
                        togglePlay()
                        controlsVisible = true
                        true
                    }

                    Key.MediaNext -> {
                        if (index < items.lastIndex) go(1)
                        true
                    }

                    Key.MediaPrevious -> {
                        if (index > 0) go(-1)
                        true
                    }

                    // ÔÅ¬ / ÔÅ® do controle: volta/avanza 10 s em v├¡deos com dura├º├úo.
                    Key.MediaRewind, Key.MediaFastForward -> {
                        if (!isLive && duration > 0) {
                            val dir = if (event.key == Key.MediaFastForward) 1L else -1L
                            // 10 s no toque; eventos repetidos (segurar) aceleram ate 5 min.
                            val step = remoteStep(event.nativeKeyEvent.repeatCount) * dir
                            seekTo(player.currentPosition + step, reveal = controlsVisible)
                            seekHint = stepLabel(step)
                        }
                        true
                    }

                    Key.MediaStop -> {
                        onClose()
                        true
                    }

                    // Bot├úo Ôÿ░ (Menu) do controle: mostra ou esconde os controles.
                    Key.Menu -> {
                        controlsVisible = !controlsVisible
                        true
                    }

                    // Com os controles escondidos, esquerda/direita voltam/avancam.
                    // Com os controles abertos, navegam entre os botoes.
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (!controlsVisible && !isLive && duration > 0) {
                            // Com os controles escondidos, esquerda/direita fazem
                            // o papel de voltar/avancar (10 s, acelerando ao segurar).
                            val dir = if (event.key == Key.DirectionRight) 1L else -1L
                            val step = remoteStep(event.nativeKeyEvent.repeatCount) * dir
                            seekTo(player.currentPosition + step, reveal = false)
                            seekHint = stepLabel(step)
                            true
                        } else if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }

                    // Qualquer dire├º├úo/OK mostra os controles.
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else {
                            false
                        }
                    }

                    Key.DirectionCenter, Key.Enter -> {
                        if (!controlsVisible) {
                            controlsVisible = true
                            true
                        } else if (rootSelfFocused) {
                            togglePlay()
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    resizeMode = screenFit.mode
                    playerViewRef[0] = this
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = screenFit.mode
            },
            modifier = Modifier.fillMaxSize()
        )
        // Reaplica quando o cliente troca a opcao: funciona com o video
        // tocando, pausado ou durante a troca de episodio.
        LaunchedEffect(screenFit) {
            playerViewRef[0]?.resizeMode = screenFit.mode
        }

        // Toque/clique em qualquer lugar mostra ou esconde os controles.
        // pointerInput (em vez de clickable) evita que a camada inteira entre
        // na navega├º├úo por D-pad e roube o foco dos bot├Áes.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { toggleControls() }
                }
        )

        // Feedback do pulo feito pelo controle (some em menos de 1 s).
        seekHint?.let { hint ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .background(Color(0xCC000000), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = hint,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (controlsVisible) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.72f),
                            0.35f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.82f)
                        )
                    )
            ) {
                // Topo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = current.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        TextButton(onClick = { showFit = true }) {
                            Text(
                                text = "Tela: ${screenFit.label}",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                        DropdownMenu(
                            expanded = showFit,
                            onDismissRequest = { showFit = false }
                        ) {
                            ScreenFit.values().forEach { option ->
                                val active = option == screenFit
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (active) {
                                                "${option.label}  \u2713"
                                            } else {
                                                option.label
                                            },
                                            fontWeight = if (active) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Normal
                                            }
                                        )
                                    },
                                    onClick = { chooseFit(option) }
                                )
                            }
                        }
                    }
                    Box {
                        TextButton(onClick = { showSpeed = true }) {
                            Text(
                                text = if (speed == 1f) "1.0x" else "${speed}x",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                        DropdownMenu(expanded = showSpeed, onDismissRequest = { showSpeed = false }) {
                            SPEEDS.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text("${option}x") },
                                    onClick = {
                                        speed = option
                                        player.setPlaybackSpeed(option)
                                        showSpeed = false
                                    }
                                )
                            }
                        }
                    }
                    if (audioTracks.size > 1) {
                        Box {
                            TextButton(onClick = { showAudio = true }) {
                                Text(audioLabel, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                            }
                            DropdownMenu(expanded = showAudio, onDismissRequest = { showAudio = false }) {
                                audioTracks.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = { applyAudio(option); showAudio = false }
                                    )
                                }
                            }
                        }
                    }
                    if (textTracks.isNotEmpty()) {
                        Box {
                            TextButton(onClick = { showSubs = true }) {
                                Text(subsLabel, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                            }
                            DropdownMenu(expanded = showSubs, onDismissRequest = { showSubs = false }) {
                                DropdownMenuItem(
                                    text = { Text("Desligadas") },
                                    onClick = { applySubs(null); showSubs = false }
                                )
                                textTracks.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = { applySubs(option); showSubs = false }
                                    )
                                }
                            }
                        }
                    }
                    if (showCastButton) {
                        TextButton(onClick = { openCast() }) {
                            Text(
                                text = if (castDevice != null) "­ƒô║ ON" else "­ƒô║ TV",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        TextButton(onClick = { enterPip() }) {
                            Text("PiP", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                        }
                    }
                    TextButton(onClick = onClose) {
                        Text("Fechar", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }

                // Com a lista de epis├│dios aberta, o espa├ºo do meio ├® dela;
                // em filme/canal os controles continuam centralizados.
                if (isSeries && shownGroup != null) Spacer(Modifier.height(8.dp))
                else Spacer(Modifier.weight(1f))

                // Centro
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val canPrev = index > 0
                        TextButton(onClick = { go(-1) }, enabled = canPrev) {
                            Text(
                                text = "ÔÅ« Anterior",
                                color = if (canPrev) Color.White else Color.White.copy(alpha = 0.35f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        var playFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .background(
                                    if (playFocused) Color.White.copy(alpha = 0.30f)
                                    else Color.White.copy(alpha = 0.16f),
                                    RoundedCornerShape(50)
                                )
                                .border(
                                    width = if (playFocused) 2.dp else 0.dp,
                                    color = if (playFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(50)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = {
                                    togglePlay()
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(playFocus)
                                    .onFocusChanged { playFocused = it.isFocused }
                            ) {
                                Text(
                                    text = if (isPlaying) "ÔØÜÔØÜ" else "ÔûÂ",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        val canNext = index < items.lastIndex
                        TextButton(onClick = { go(1) }, enabled = canNext) {
                            Text(
                                text = "Pr├│ximo ÔÅ¡",
                                color = if (canNext) Color.White else Color.White.copy(alpha = 0.35f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // S├®ries: atalho para pular os 40 s iniciais da abertura.
                    if (isSeries && duration > SKIP_OPENING_MS + 2_000L &&
                        position < SKIP_OPENING_MS
                    ) {
                        TextButton(onClick = { seekTo(SKIP_OPENING_MS) }) {
                            Text(
                                text = "ÔÅ¡ Pular abertura (40s)",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Posi├º├úo na fila (ex.: "Epis├│dio 3 de 12").
                if (items.size > 1) {
                    Text(
                        text = "${index + 1} de ${items.size}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        textAlign = TextAlign.Center
                    )
                }

                // Epis├│dios da s├®rie/temporada, embaixo da barra de tempo e
                // dos controles, para o cliente escolher sem sair do player.
                if (isSeries && shownGroup != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        // Temporadas daquela s├®rie.
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            episodeGroups.forEachIndexed { gi, group ->
                                val selected = gi == pickedGroup
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            Color.White.copy(alpha = if (selected) 0.22f else 0.08f)
                                        )
                                        .clickable { pickedGroup = gi }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = group.season,
                                        color = Color.White.copy(alpha = if (selected) 1f else 0.7f),
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        val episodeListState = rememberLazyListState()
                        LaunchedEffect(shownGroup.season, index) {
                            val pos = shownGroup.entries.indexOfFirst { it.index == index }
                            if (pos >= 0) episodeListState.scrollToItem(pos)
                        }
                        LazyColumn(
                            state = episodeListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(shownGroup.entries, key = { it.index }) { pick ->
                                val active = pick.index == index
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                            else Color.White.copy(alpha = 0.08f)
                                        )
                                        .clickable { pickEpisode(pick.index) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pick.label,
                                        color = if (active) MaterialTheme.colorScheme.primary else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = pick.title.substringAfter(" ┬À ", pick.title),
                                        color = Color.White.copy(alpha = if (active) 1f else 0.8f),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "ÔûÂ",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                // Base
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(if (scrubbing) scrubPosition else position),
                        color = Color.White,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.width(10.dp))
                    if (!isLive && duration > 0) {
                        Slider(
                            value = (if (scrubbing) scrubPosition else position)
                                .coerceIn(0, duration).toFloat(),
                            onValueChange = { value ->
                                scrubbing = true
                                scrubPosition = value.toLong().coerceIn(0, duration)
                            },
                            onValueChangeFinished = {
                                val target = scrubPosition
                                scrubbing = false
                                seekTo(target)
                            },
                            valueRange = 0f..duration.toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                // Arraste com o dedo/mouse ou ÔåÉ ÔåÆ no D-pad; OK pausa/continua.
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (event.key) {
                                        Key.DirectionLeft -> {
                                            seekTo(player.currentPosition - 10_000L)
                                            true
                                        }

                                        Key.DirectionRight -> {
                                            seekTo(player.currentPosition + 10_000L)
                                            true
                                        }

                                        Key.DirectionCenter, Key.Enter -> {
                                            togglePlay()
                                            controlsVisible = true
                                            true
                                        }

                                        else -> false
                                    }
                                }
                        )
                    } else {
                        Text(
                            text = "AO VIVO",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (duration > 0) formatTime(duration) else "",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Falha de reprodu├º├úo: sem isso o v├¡deo ficava preto e o bot├úo ÔûÂ
        // parecia n├úo funcionar. Agora h├í retry e uma sa├¡da expl├¡cita.
        if (playbackError != null && !showCast) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "N├úo foi poss├¡vel reproduzir",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = playbackError ?: "",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { retryCount = 0; reloadCurrent() }) {
                        Text("Tentar novamente", color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = onClose) {
                        Text("Voltar", color = Color.White)
                    }
                }
            }
        }

        // Escolha da TV (DLNA). Fica fora dos controles para continuar
        // vis├¡vel mesmo com a barra escondida.
        if (showCast) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .background(Color(0xFF0E1A12), RoundedCornerShape(16.dp))
                        .padding(22.dp)
                ) {
                    Text(
                        text = "­ƒô║ Transmitir para a TV",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "O celular e a TV precisam estar na mesma rede Wi-Fi.",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(16.dp))

                    when {
                        castLoading -> Text(
                            text = "Procurando TVsÔÇª",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.sp
                        )

                        castDevices.isEmpty() -> Text(
                            text = castStatus ?: "Nenhuma TV encontrada.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )

                        else -> {
                            castStatus?.let { status ->
                                Text(
                                    text = status,
                                    color = Color(0xFFFFB74D),
                                    fontSize = 12.sp
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            castDevices.forEachIndexed { i, device ->
                                TextButton(
                                    onClick = { castTo(device) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (i == 0) Modifier.focusRequester(castFocus)
                                            else Modifier
                                        )
                                ) {
                                    Text(
                                        text = "ÔûÂ  ${device.name}",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (castDevice != null) {
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { stopCast() }) {
                            Text(
                                text = "ÔÅ╣ Parar TV (${castDevice?.name})",
                                color = Color(0xFFFF8A80),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { openCast() },
                            modifier = if (castDevices.isEmpty() && !castLoading) {
                                Modifier.focusRequester(castRetryFocus)
                            } else {
                                Modifier
                            }
                        ) {
                            Text(
                                text = "Procurar de novo",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { showCast = false; controlsVisible = true }) {
                            Text(
                                text = "Fechar",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    if (millis <= 0) return "00:00"
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
