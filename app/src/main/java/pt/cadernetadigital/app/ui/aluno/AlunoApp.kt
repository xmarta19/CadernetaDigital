package pt.cadernetadigital.app.ui.aluno

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.ui.componentes.Avatar
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.theme.Contorno

private object RotasAluno {
    const val INICIO = "inicio"
    const val AGENDA = "agenda"
    const val PROGRESSO = "progresso"
    const val PERFIL = "perfil"
    const val PEDIR = "pedir"
    const val COMPETENCIA = "competencia/{id}"

    fun competencia(id: Int) = "competencia/$id"
}

private data class Separador(val rota: String, val nome: String, @DrawableRes val icone: Int)

private val SEPARADORES = listOf(
    Separador(RotasAluno.INICIO, "Início", R.drawable.ic_inicio),
    Separador(RotasAluno.AGENDA, "Agenda", R.drawable.ic_agenda),
    Separador(RotasAluno.PROGRESSO, "Progresso", R.drawable.ic_progresso),
)

/** Parte da app do aluno: barra de separadores em baixo e os seus ecrãs. */
@Composable
fun AlunoApp(aoSair: () -> Unit) {
    val nav = rememberNavController()
    val vm: AlunoViewModel = viewModel(factory = AlunoViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    val atual by nav.currentBackStackEntryAsState()
    val rotaAtual = atual?.destination?.route
    val mostrarBarra = SEPARADORES.any { it.rota == rotaAtual }
    val contexto = LocalContext.current

    // Mensagens curtas depois de pedir ou cancelar uma aula.
    LaunchedEffect(estado.mensagem) {
        estado.mensagem?.let {
            Toast.makeText(contexto, it, Toast.LENGTH_LONG).show()
            vm.limparMensagem()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (mostrarBarra) {
                Column {
                    HorizontalDivider(color = Contorno)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0)) {
                        SEPARADORES.forEach { s ->
                            NavigationBarItem(
                                selected = rotaAtual == s.rota,
                                onClick = {
                                    nav.navigate(s.rota) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(painterResource(s.icone), contentDescription = null) },
                                label = { Text(s.nome) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = RotasAluno.INICIO, modifier = Modifier.padding(padding)) {
            composable(RotasAluno.INICIO) {
                AlunoInicioScreen(
                    estado,
                    aoAbrirProgresso = { nav.navigate(RotasAluno.PROGRESSO) { launchSingleTop = true } },
                    aoAbrirPerfil = { nav.navigate(RotasAluno.PERFIL) },
                    aoAbrirAgenda = { nav.navigate(RotasAluno.AGENDA) { launchSingleTop = true } },
                )
            }
            composable(RotasAluno.AGENDA) {
                AlunoAgendaScreen(estado, aoPedir = { nav.navigate(RotasAluno.PEDIR) }, aoCancelarPedido = vm::cancelarPedido)
            }
            composable(RotasAluno.PEDIR) {
                PedirAulaScreen(estado, aoPedir = vm::pedir, aoVoltar = { nav.popBackStack() })
            }
            composable(RotasAluno.PROGRESSO) {
                AlunoProgressoScreen(estado, aoAbrirCompetencia = { nav.navigate(RotasAluno.competencia(it)) })
            }
            composable(
                RotasAluno.COMPETENCIA,
                arguments = listOf(navArgument("id") { type = NavType.IntType }),
            ) { entrada ->
                AlunoCompetenciaScreen(
                    estado,
                    competenciaId = entrada.arguments?.getInt("id") ?: 0,
                    aoVoltar = { nav.popBackStack() },
                )
            }
            composable(RotasAluno.PERFIL) {
                PerfilScreen(estado.aluno?.nome.orEmpty(), aoVoltar = { nav.popBackStack() }, aoSair = aoSair)
            }
        }
    }
}

@Composable
private fun PerfilScreen(nome: String, aoVoltar: () -> Unit, aoSair: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Perfil", aoVoltar = aoVoltar)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Cartao(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(nome)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(nome, style = MaterialTheme.typography.titleMedium)
                        Text("Aluno", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            OutlinedButton(onClick = aoSair, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Terminar sessão")
            }
        }
    }
}
