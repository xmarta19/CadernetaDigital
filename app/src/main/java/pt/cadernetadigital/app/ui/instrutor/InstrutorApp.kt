package pt.cadernetadigital.app.ui.instrutor

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import pt.cadernetadigital.app.ui.theme.AmbarTexto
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

private object RotasInstrutor {
    const val AGENDA = "agenda"
    const val ALUNOS = "alunos"
    const val DEFINICOES = "definicoes"
    const val FICHA = "ficha/{alunoId}"
    const val REGISTAR = "registar/{alunoId}"

    fun ficha(alunoId: String) = "ficha/$alunoId"
    fun registar(alunoId: String) = "registar/$alunoId"
}

private data class Separador(val rota: String, val nome: String, @DrawableRes val icone: Int)

private val SEPARADORES = listOf(
    Separador(RotasInstrutor.AGENDA, "Agenda", R.drawable.ic_agenda),
    Separador(RotasInstrutor.ALUNOS, "Alunos", R.drawable.ic_alunos),
    Separador(RotasInstrutor.DEFINICOES, "Definições", R.drawable.ic_definicoes),
)

/** Parte da app do instrutor: barra de separadores em baixo e os seus ecrãs. */
@Composable
fun InstrutorApp(aoSair: () -> Unit) {
    val nav = rememberNavController()
    val instrutorVm: InstrutorViewModel = viewModel(factory = InstrutorViewModel.Factory)
    val estado by instrutorVm.estado.collectAsStateWithLifecycle()
    val atual by nav.currentBackStackEntryAsState()
    val rotaAtual = atual?.destination?.route
    val mostrarBarra = SEPARADORES.any { it.rota == rotaAtual }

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
        NavHost(nav, startDestination = RotasInstrutor.ALUNOS, modifier = Modifier.padding(padding)) {
            composable(RotasInstrutor.AGENDA) { AgendaProvisoria(estado.instrutor?.nome) }
            composable(RotasInstrutor.ALUNOS) {
                AlunosScreen(estado, aoAbrirAluno = { nav.navigate(RotasInstrutor.ficha(it)) })
            }
            composable(RotasInstrutor.DEFINICOES) {
                DefinicoesScreen(estado = estado, aoMudarModo = instrutorVm::mudarModo, aoSair = aoSair)
            }
            composable(
                RotasInstrutor.FICHA,
                arguments = listOf(navArgument("alunoId") { type = NavType.StringType }),
            ) { entrada ->
                val alunoId = entrada.arguments?.getString("alunoId").orEmpty()
                FichaAlunoScreen(
                    item = estado.aluno(alunoId),
                    aoVoltar = { nav.popBackStack() },
                    aoRegistar = { nav.navigate(RotasInstrutor.registar(alunoId)) },
                )
            }
            composable(
                RotasInstrutor.REGISTAR,
                arguments = listOf(navArgument("alunoId") { type = NavType.StringType }),
            ) { entrada ->
                val alunoId = entrada.arguments?.getString("alunoId").orEmpty()
                RegistarAulaScreen(
                    item = estado.aluno(alunoId),
                    aoVoltar = { nav.popBackStack() },
                    aoGuardar = { nav.popBackStack() },
                )
            }
        }
    }
}

// Substituída pela agenda verdadeira no passo das marcações.
@Composable
private fun AgendaProvisoria(nome: String?) {
    Column(Modifier.fillMaxSize()) {
        BarraTopo(if (nome.isNullOrBlank()) "Agenda" else "Olá, ${nome.substringBefore(' ')}")
        Text(
            "A agenda aparece aqui quando as marcações estiverem prontas. Para já, regista as aulas a partir do separador Alunos.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun DefinicoesScreen(estado: InstrutorEstado, aoMudarModo: (String) -> Unit, aoSair: () -> Unit) {
    val nome = estado.instrutor?.nome ?: ""
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Definições")
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Cartao(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(nome)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(nome, style = MaterialTheme.typography.titleMedium)
                        Text("Instrutor", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Cartao(Modifier.fillMaxWidth()) {
                Text("Gravação das aulas", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Modo de demonstração para comparar as duas abordagens",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("A" to "A - Só online", "B" to "B - Offline-first").forEachIndexed { i, (modo, texto) ->
                        SegmentedButton(
                            selected = estado.modo == modo,
                            onClick = { aoMudarModo(modo) },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(texto) }
                    }
                }
                Text(
                    if (estado.modo == "A") "Grava direto no Firestore. Sem rede, a gravação falha e aparece um aviso."
                    else "Grava primeiro no telemóvel e envia para o Firestore quando houver rede, mesmo que a app seja fechada.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider(color = Contorno)
                Row {
                    Text("Por sincronizar", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        if (estado.pendentes == 1) "1 aula" else "${estado.pendentes} aulas",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (estado.pendentes > 0) AmbarTexto else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Sair apaga os dados do telemóvel. Com aulas pendentes, perdiam-se: por isso não deixa.
            if (estado.pendentes > 0) {
                Text(
                    "Há aulas por sincronizar. Liga a internet e espera que sejam enviadas antes de terminar a sessão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmbarTexto,
                )
            }
            OutlinedButton(
                onClick = aoSair,
                enabled = estado.pendentes == 0,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text("Terminar sessão")
            }
        }
    }
}
