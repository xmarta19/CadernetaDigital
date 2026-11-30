package pt.cadernetadigital.app.ui.instrutor

import androidx.annotation.DrawableRes
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import pt.cadernetadigital.app.ui.theme.Ambar
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.ui.dataEHora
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
    const val REGISTAR = "registar/{alunoId}?marcacao={marcacao}&inicio={inicio}"
    const val MARCAR = "marcar?aluno={aluno}&inicio={inicio}"

    fun ficha(alunoId: String) = "ficha/$alunoId"
    fun registar(alunoId: String, marcacao: Marcacao? = null) =
        if (marcacao == null) "registar/$alunoId" else "registar/$alunoId?marcacao=${marcacao.id}&inicio=${marcacao.inicio}"
    fun marcar(alunoId: String? = null, inicio: Long? = null) =
        "marcar?aluno=${alunoId.orEmpty()}&inicio=${inicio ?: 0L}"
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
    val contexto = LocalContext.current
    var porCancelar by remember { mutableStateOf<Marcacao?>(null) }

    // Mensagens curtas depois das ações na agenda ("Aula marcada", "Sem internet"...).
    LaunchedEffect(estado.mensagem) {
        estado.mensagem?.let {
            Toast.makeText(contexto, it, Toast.LENGTH_SHORT).show()
            instrutorVm.limparMensagem()
        }
    }

    porCancelar?.let { m ->
        val pedido = m.estado == EstadoMarcacao.PEDIDA
        AlertDialog(
            onDismissRequest = { porCancelar = null },
            title = { Text(if (pedido) "Recusar o pedido?" else "Cancelar a marcação?") },
            text = { Text("${estado.nomeDoAluno(m.alunoId)} - ${dataEHora(m.inicio)}. O horário fica livre.") },
            confirmButton = {
                TextButton(onClick = { instrutorVm.cancelar(m); porCancelar = null }) {
                    Text(if (pedido) "Recusar" else "Cancelar marcação", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { porCancelar = null }) { Text("Voltar") } },
        )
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
                                icon = {
                                    val pedidos = estado.pedidosPorResponder.size
                                    if (s.rota == RotasInstrutor.AGENDA && pedidos > 0) {
                                        // Número de pedidos por responder, visível em qualquer separador.
                                        BadgedBox(
                                            badge = { Badge(containerColor = Ambar) { Text("$pedidos") } },
                                            modifier = Modifier.semantics {
                                                contentDescription = "$pedidos pedidos por responder"
                                            },
                                        ) {
                                            Icon(painterResource(s.icone), contentDescription = null)
                                        }
                                    } else {
                                        Icon(painterResource(s.icone), contentDescription = null)
                                    }
                                },
                                label = { Text(s.nome) },
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = RotasInstrutor.AGENDA, modifier = Modifier.padding(padding)) {
            composable(RotasInstrutor.AGENDA) {
                AgendaScreen(
                    estado,
                    aoMarcar = { inicio -> nav.navigate(RotasInstrutor.marcar(inicio = inicio)) },
                    aoAbrirFicha = { nav.navigate(RotasInstrutor.ficha(it)) },
                    aoRegistar = { m -> nav.navigate(RotasInstrutor.registar(m.alunoId, m)) },
                    aoAceitar = instrutorVm::aceitar,
                    aoCancelar = { porCancelar = it },
                )
            }
            composable(
                RotasInstrutor.MARCAR,
                arguments = listOf(
                    navArgument("aluno") { type = NavType.StringType; defaultValue = "" },
                    navArgument("inicio") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entrada ->
                MarcarAulaScreen(
                    estado,
                    alunoInicial = entrada.arguments?.getString("aluno")?.takeIf { it.isNotBlank() },
                    inicioInicial = entrada.arguments?.getLong("inicio")?.takeIf { it > 0 },
                    aoMarcar = instrutorVm::marcar,
                    aoVoltar = { nav.popBackStack() },
                )
            }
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
                    aoMarcar = { nav.navigate(RotasInstrutor.marcar(alunoId = alunoId)) },
                )
            }
            composable(
                RotasInstrutor.REGISTAR,
                arguments = listOf(
                    navArgument("alunoId") { type = NavType.StringType },
                    navArgument("marcacao") { type = NavType.StringType; defaultValue = "" },
                    navArgument("inicio") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entrada ->
                val alunoId = entrada.arguments?.getString("alunoId").orEmpty()
                RegistarAulaScreen(
                    item = estado.aluno(alunoId),
                    ocupados = estado.ocupados,
                    aoVoltar = { nav.popBackStack() },
                    aoGuardar = { nav.popBackStack() },
                    aoMarcarProxima = { inicio -> instrutorVm.marcar(alunoId, inicio) },
                )
            }
        }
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
