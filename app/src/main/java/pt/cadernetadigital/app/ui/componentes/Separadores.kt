package pt.cadernetadigital.app.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.ui.theme.Contorno
import androidx.compose.ui.graphics.Color
import pt.cadernetadigital.app.ui.theme.Laranja

/** Um separador da barra de baixo. [avisos] aparece num número laranja (por exemplo, pedidos por responder). */
data class Separador(val nome: String, @DrawableRes val icone: Int, val avisos: Int = 0)

/**
 * Separadores com a barra de ícones em baixo. Muda-se de separador a tocar no ícone
 * ou a deslizar o dedo para os lados.
 *
 * O [estadoPaginas] fica guardado por quem chama, para o separador aberto se manter
 * quando se vai a outro ecrã (ficha, registo...) e se volta.
 */
@Composable
fun EcraComSeparadores(
    separadores: List<Separador>,
    estadoPaginas: PagerState,
    pagina: @Composable (indice: Int) -> Unit,
) {
    val escopo = rememberCoroutineScope()

    // "Voltar" num separador que não é o primeiro leva ao primeiro, em vez de fechar a app.
    BackHandler(enabled = estadoPaginas.currentPage != 0) {
        escopo.launch { estadoPaginas.animateScrollToPage(0) }
    }

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(estadoPaginas, Modifier.weight(1f), key = { it }) { indice -> pagina(indice) }
        HorizontalDivider(color = Contorno)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0)) {
            separadores.forEachIndexed { indice, s ->
                NavigationBarItem(
                    selected = estadoPaginas.targetPage == indice,
                    onClick = { escopo.launch { estadoPaginas.animateScrollToPage(indice) } },
                    icon = {
                        if (s.avisos > 0) {
                            BadgedBox(
                                badge = { Badge(containerColor = Laranja, contentColor = Color.White) { Text("${s.avisos}") } },
                                modifier = Modifier.semantics { contentDescription = "${s.nome}, ${s.avisos} por responder" },
                            ) {
                                Icon(painterResource(s.icone), contentDescription = null)
                            }
                        } else {
                            Icon(painterResource(s.icone), contentDescription = s.nome)
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
    }
}
