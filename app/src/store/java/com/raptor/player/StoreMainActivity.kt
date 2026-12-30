package com.raptor.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.raptor.player.data.StorePrefs
import com.raptor.player.ui.DemoPlayerScreen
import com.raptor.player.ui.StoreDemo
import com.raptor.player.ui.StoreHomeScreen
import com.raptor.player.ui.StoreSeriesScreen
import com.raptor.player.ui.STORE_TERMS_VERSION
import com.raptor.player.ui.StoreTermsScreen
import com.raptor.player.ui.theme.RaptorTheme

class StoreMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val prefs = StorePrefs(this)

        setContent {
            RaptorTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var accepted by remember {
                        mutableStateOf(prefs.acceptedTermsVersion() >= STORE_TERMS_VERSION)
                    }
                    var screen by remember { mutableStateOf(Screen.HOME) }
                    var favorites by remember { mutableStateOf(prefs.favorites()) }
                    var lastId by remember { mutableStateOf(prefs.lastEpisode()) }
                    var startIndex by remember { mutableIntStateOf(0) }
                    var favoritesOnly by remember { mutableStateOf(false) }
                    var savedPosition by remember { mutableLongStateOf(0L) }

                    fun toggleFavorite(id: String) {
                        if (id.isBlank()) return
                        prefs.toggleFavorite(id)
                        favorites = prefs.favorites()
                    }

                    fun markOpened(id: String) {
                        prefs.saveLastEpisode(id)
                        lastId = id
                    }

                    if (!accepted) {
                        StoreTermsScreen(
                            onAccept = {
                                prefs.acceptTerms(STORE_TERMS_VERSION)
                                accepted = true
                            },
                            onDecline = { finish() }
                        )
                    } else when (screen) {
                        Screen.HOME -> StoreHomeScreen(
                            favoriteCount = favorites.size,
                            lastTitle = lastId?.let { id ->
                                StoreDemo.items.firstOrNull { it.id == id }?.title
                            },
                            onEpisodes = {
                                favoritesOnly = false
                                screen = Screen.EPISODES
                            },
                            onFavorites = {
                                favoritesOnly = true
                                screen = Screen.EPISODES
                            }
                        )

                        Screen.EPISODES -> StoreSeriesScreen(
                            items = StoreDemo.items,
                            favoriteIds = favorites,
                            lastId = lastId,
                            initialFavoritesOnly = favoritesOnly,
                            onToggleFavorite = { toggleFavorite(it) },
                            onPlay = { index ->
                                startIndex = index
                                savedPosition = 0L
                                screen = Screen.PLAYER
                            },
                            onClose = { screen = Screen.HOME }
                        )

                        Screen.PLAYER -> {
                            val item = StoreDemo.items.getOrNull(startIndex)
                                ?: StoreDemo.items.first()
                            DemoPlayerScreen(
                                url = item.url,
                                title = item.title,
                                queue = StoreDemo.items,
                                startIndex = startIndex,
                                autoAdvance = false,
                                showCastButton = false,
                                isFavorite = item.id in favorites,
                                onToggleFavorite = { toggleFavorite(item.id) },
                                onOpened = { markOpened(it) },
                                savedPosition = savedPosition,
                                onSavePosition = { pos ->
                                    prefs.saveResume(item.url, pos)
                                    savedPosition = pos
                                },
                                onClose = { screen = Screen.EPISODES }
                            )
                        }
                    }
                }
            }
        }
    }

    private enum class Screen { HOME, EPISODES, PLAYER }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Hides the status bar and navigation buttons (immersive). */
    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
