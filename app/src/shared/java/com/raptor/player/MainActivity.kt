package com.raptor.player

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.raptor.player.BuildConfig
import com.raptor.player.data.Prefs
import com.raptor.player.data.Session
import com.raptor.player.ui.Demo
import com.raptor.player.ui.HomeScreen
import com.raptor.player.ui.LoginScreen
import com.raptor.player.ui.PlayerScreen
import com.raptor.player.ui.TERMS_SECTIONS
import com.raptor.player.ui.TERMS_VERSION
import com.raptor.player.ui.TermsScreen
import com.raptor.player.ui.theme.RaptorTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        val prefs = Prefs(this)

        try {
            setContent {
                RaptorTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        var session by remember { mutableStateOf<Session?>(prefs.current()) }
                        var accepted by remember {
                            mutableStateOf(prefs.acceptedTermsVersion() >= TERMS_VERSION)
                        }
                        // Modo demonstração: toca vídeos públicos de exemplo, sem
                        // lista e sem login (usado por quem avalia o app).
                        var demo by remember { mutableStateOf(false) }

                        if (!accepted) {
                            // Primeiro acesso (ou termo novo): só libera depois do aceite.
                            TermsScreen(
                                onAccept = {
                                    prefs.acceptTerms(TERMS_VERSION)
                                    accepted = true
                                },
                                onDecline = { finish() }
                            )
                        } else if (demo) {
                            PlayerScreen(
                                url = Demo.first.url,
                                title = Demo.first.title,
                                queue = Demo.items,
                                autoAdvance = true,
                                showCastButton = !BuildConfig.IS_STORE,
                                onClose = { demo = false }
                            )
                        } else {
                            val current = session
                            if (current == null) {
                                LoginScreen(
                                    onLoggedIn = { logged ->
                                        prefs.saveList(logged)
                                        prefs.setCurrent(logged)
                                        session = logged
                                    },
                                    onDemo = { demo = true }
                                )
                            } else {
                                HomeScreen(
                                    session = current,
                                    onSwitch = {
                                        prefs.setCurrent(null)
                                        session = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e("Raptor", "Falha ao abrir o app", t)
            showFatalFallback(t)
        }
    }

    /**
     * Rede de segurança no Fire OS: se o Compose falhar ao abrir, mostra o erro
     * e oferece "Tentar novamente" / "Limpar dados" em vez de fechar o app e
     * devolver o usuário à tela de instalação do Downloader.
     */
    private fun showFatalFallback(error: Throwable) {
        try {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val text = TextView(this).apply {
                setTextColor(Color.WHITE)
                textSize = 16f
                setText("O Raptor encontrou um erro ao abrir.\n\n" +
                    error.toString() +
                    "\n\nTente novamente ou limpe os dados do aplicativo.")
                setPadding(32, 32, 32, 16)
            }
            val retry = Button(this).apply {
                setText("Tentar novamente")
                setOnClickListener { recreate() }
            }
            val reset = Button(this).apply {
                setText("Limpar dados e reiniciar")
                setOnClickListener {
                    getSharedPreferences("raptor_session", MODE_PRIVATE)
                        .edit().clear().commit()
                    runCatching { cacheDir.deleteRecursively() }
                    recreate()
                }
            }
            box.addView(text)
            box.addView(retry)
            box.addView(reset)
            setContentView(ScrollView(this).apply { addView(box) })
        } catch (ignored: Throwable) {
            throw error
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** Esconde barra de status e botões de navegação (imersivo). */
    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
