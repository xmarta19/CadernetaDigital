package pt.cadernetadigital.app

import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import pt.cadernetadigital.app.notificacoes.Avisador
import pt.cadernetadigital.app.ui.navigation.AppNavHost
import pt.cadernetadigital.app.ui.theme.CadernetaDigitalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A app só tem tema claro, por isso os ícones das barras do sistema são sempre escuros.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val container = (application as CadernetaApp).container
        setContent {
            val definicoes by container.definicoes.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalDefinicoes provides definicoes) {
            CadernetaDigitalTheme {
                // A barra de estado fica da cor dos cabeçalhos (sálvia claro), para o topo ser um bloco só.
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ) { innerPadding ->
                    Column(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .windowInsetsTopHeight(WindowInsets.statusBars)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        )
                        AppNavHost(modifier = Modifier.weight(1f))
                    }
                }
            }
            }
        }
    }

    // Com a app já aberta, o toque numa notificação chega aqui. Se a app estava fechada, já abre no primeiro separador.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Avisador.EXTRA_ABRIR, false)) (application as CadernetaApp).container.abrirPrincipal.tryEmit(Unit)
    }

    override fun onStart() {
        super.onStart()
        CadernetaApp.emPrimeiroPlano = true
    }

    override fun onStop() {
        super.onStop()
        CadernetaApp.emPrimeiroPlano = false
        (application as CadernetaApp).container.marcarAtualizado()
    }
}
