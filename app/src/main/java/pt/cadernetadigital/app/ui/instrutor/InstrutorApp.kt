package pt.cadernetadigital.app.ui.instrutor

import pt.cadernetadigital.app.ui.theme.FormaBotao
import android.content.Context
import android.widget.Toast
import pt.cadernetadigital.app.ui.ficha.AlunoNaFicha
import pt.cadernetadigital.app.ui.ficha.BotaoFicha
import pt.cadernetadigital.app.ui.ficha.FichaPdf
import pt.cadernetadigital.app.ui.ficha.conteudoFichaInstrutor
import java.io.File
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.ui.horarioDasAulas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import pt.cadernetadigital.app.ui.theme.LaranjaTexto
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pt.cadernetadigital.app.R
import pt.cadernetadigital.app.ui.componentes.Avatar
import pt.cadernetadigital.app.ui.componentes.BarraTopo
import pt.cadernetadigital.app.ui.componentes.Cartao
import pt.cadernetadigital.app.ui.componentes.CartaoNotificacoes
import pt.cadernetadigital.app.ui.componentes.LigarNotificacoes
import pt.cadernetadigital.app.ui.componentes.LinhaSemLigacao
import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.ui.componentes.EcraComSeparadores
import pt.cadernetadigital.app.ui.navigation.abrir
import pt.cadernetadigital.app.ui.navigation.voltarDe
import pt.cadernetadigital.app.ui.componentes.Separador
import androidx.compose.foundation.pager.rememberPagerState

private object RotasInstrutor {
    /** Os três separadores (Agenda, Alunos, Definições), lado a lado. */
    const val PRINCIPAL = "principal"
    const val FICHA = "ficha/{alunoId}"
    const val REGISTAR = "registar/{alunoId}?marcacao={marcacao}&inicio={inicio}&aulas={aulas}"
    const val MARCAR = "marcar?aluno={aluno}&inicio={inicio}&proposta={proposta}"
    const val TEORICA = "teorica/{id}"

    fun teorica(id: String) = "teorica/$id"

    fun ficha(alunoId: String) = "ficha/$alunoId"
    /** [aulas]: quantas aulas seguidas estão marcadas a partir de [marcacao] (contam todas num só registo). */
    fun registar(alunoId: String, marcacao: Marcacao? = null, aulas: Int = 1) =
        if (marcacao == null) "registar/$alunoId"
        else "registar/$alunoId?marcacao=${marcacao.id}&inicio=${marcacao.inicio}&aulas=$aulas"
    fun marcar(alunoId: String? = null, inicio: Long? = null, proposta: Boolean = false) =
        "marcar?aluno=${alunoId.orEmpty()}&inicio=${inicio ?: 0L}&proposta=$proposta"
}

/** Parte da app do instrutor: barra de separadores em baixo e os seus ecrãs. */
@Composable
fun InstrutorApp(aoSair: () -> Unit) {
    val nav = rememberNavController()
    val instrutorVm: InstrutorViewModel = viewModel(factory = InstrutorViewModel.Factory)
    val estado by instrutorVm.estado.collectAsStateWithLifecycle()
    // Fica aqui (fora do NavHost) para o separador aberto se manter ao ir à ficha ou ao registo e voltar.
    val paginas = rememberPagerState { 3 }
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var porCancelar by remember { mutableStateOf<Marcacao?>(null) }
    var verRecusados by rememberSaveable { mutableStateOf(false) }

    // Mensagens curtas depois das ações na agenda ("Aula marcada", "Sem internet"...).
    LaunchedEffect(estado.mensagem) {
        estado.mensagem?.let {
            if (it.isNotEmpty()) Toast.makeText(contexto, it, Toast.LENGTH_SHORT).show()
            instrutorVm.limparMensagem()
        }
    }

    // Se entretanto saiu da agenda, já não há nada a cancelar.
    porCancelar?.takeIf { it in estado.marcacoes }?.let { m ->
        val grupo = grupoSeguido(m, estado.marcacoes)
        val pedido = m.estado == EstadoMarcacao.PEDIDA
        val proposta = m.estado == EstadoMarcacao.PROPOSTA
        AlertDialog(
            onDismissRequest = { porCancelar = null },
            title = {
                Text(
                    when {
                        pedido -> "Recusar o pedido?"
                        proposta -> "Cancelar a proposta?"
                        else -> "Cancelar a marcação?"
                    },
                )
            },
            text = { Text("${estado.nomeDoAluno(m.alunoId)} - ${horarioDasAulas(grupo.first().inicio, grupo.size)}. O horário fica livre.") },
            confirmButton = {
                TextButton(onClick = { instrutorVm.cancelar(m); porCancelar = null }, enabled = !estado.aGravar) {
                    Text(
                        when {
                            pedido -> "Recusar"
                            proposta -> "Cancelar proposta"
                            else -> "Cancelar marcação"
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = { TextButton(onClick = { porCancelar = null }) { Text("Voltar") } },
        )
    }

    if (verRecusados && !estado.aCarregar) {
        JanelaRecusados(
            estado,
            aoRepetir = instrutorVm::repetirRecusado,
            aoApagar = instrutorVm::apagarRecusado,
            aoFechar = { verRecusados = false },
        )
    }

    LigarNotificacoes(estado.marcacoes, estado.respostas, estado.teoricas) {
        nav.popBackStack(RotasInstrutor.PRINCIPAL, inclusive = false)
        escopo.launch { paginas.scrollToPage(0) }
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { padding ->
        val definicoes = LocalDefinicoes.current
        Column(Modifier.padding(padding)) {
            LinhaSemLigacao(estado.copiaLocal)
            NavHost(nav, startDestination = RotasInstrutor.PRINCIPAL, modifier = Modifier.weight(1f)) {
                composable(RotasInstrutor.PRINCIPAL) {
                    EcraComSeparadores(
                        separadores = listOf(
                            Separador("Agenda", R.drawable.ic_agenda, avisos = estado.gruposDePedidos.size),
                            Separador("Alunos", R.drawable.ic_alunos),
                            Separador("Definições", R.drawable.ic_definicoes),
                        ),
                        estadoPaginas = paginas,
                    ) { indice ->
                        when (indice) {
                            0 -> AgendaScreen(
                                estado,
                                aoMarcar = { inicio -> nav.abrir(RotasInstrutor.marcar(inicio = inicio)) },
                                aoAbrirFicha = { nav.abrir(RotasInstrutor.ficha(it)) },
                                aoRegistar = { m ->
                                    // Aulas seguidas: um só registo, a começar na primeira do grupo.
                                    val grupo = grupoSeguido(m, estado.marcacoes)
                                    nav.abrir(RotasInstrutor.registar(m.alunoId, grupo.first(), grupo.size))
                                },
                                aoAceitar = instrutorVm::aceitar,
                                aoCancelar = { porCancelar = it },
                                aoAbrirTeorica = { nav.abrir(RotasInstrutor.teorica(it)) },
                                aoProporOutra = { r -> nav.abrir(RotasInstrutor.marcar(r.alunoId, proposta = true)) },
                                aoFecharResposta = instrutorVm::fecharResposta,
                                aoVerRecusados = { verRecusados = true },
                            )
                            1 -> AlunosScreen(estado, aoAbrirAluno = { nav.abrir(RotasInstrutor.ficha(it)) }, aoVerRecusados = { verRecusados = true })
                            else -> DefinicoesScreen(
                                estado = estado,
                                aoSair = aoSair,
                                gerarFicha = { ctx ->
                                    val instrutor = checkNotNull(estado.instrutor) { "Sem instrutor" }
                                    check(estado.copiaLocal == null || estado.copiaLocal?.atualizadaEm != null) { "Sem dados" }
                                    val blocos = conteudoFichaInstrutor(
                                        instrutor,
                                        estado.alunos.map { AlunoNaFicha(it.aluno.uid, it.aulas) },
                                        System.currentTimeMillis(),
                                        estado.exames,
                                        estado.teoricas,
                                        definicoes.teoricasPorHora,
                                        dadosDe = estado.copiaLocal?.atualizadaEm,
                                    )
                                    FichaPdf.gerar(ctx, blocos, "ficha-instrutor.pdf")
                                },
                            )
                        }
                    }
                }
                composable(
                    RotasInstrutor.MARCAR,
                    arguments = listOf(
                        navArgument("aluno") { type = NavType.StringType; defaultValue = "" },
                        navArgument("inicio") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("proposta") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entrada ->
                    MarcarAulaScreen(
                        estado,
                        alunoInicial = entrada.arguments?.getString("aluno")?.takeIf { it.isNotBlank() },
                        inicioInicial = entrada.arguments?.getLong("inicio")?.takeIf { it > 0 },
                        propostaInicial = entrada.arguments?.getBoolean("proposta") == true,
                        aoMarcar = instrutorVm::marcar,
                        aoVoltar = { nav.voltarDe(entrada) },
                    )
                }
                composable(
                    RotasInstrutor.TEORICA,
                    arguments = listOf(navArgument("id") { type = NavType.StringType }),
                ) { entrada ->
                    val id = entrada.arguments?.getString("id").orEmpty()
                    TeoricaScreen(
                        estado,
                        teoricaId = id,
                        aoVoltar = { nav.voltarDe(entrada) },
                        aoGuardar = { mudancas, total ->
                            instrutorVm.guardarTeorica(id, mudancas, total) { nav.voltarDe(entrada) }
                        },
                    )
                }
                composable(
                    RotasInstrutor.FICHA,
                    arguments = listOf(navArgument("alunoId") { type = NavType.StringType }),
                ) { entrada ->
                    val alunoId = entrada.arguments?.getString("alunoId").orEmpty()
                    FichaAlunoScreen(
                        item = estado.aluno(alunoId),
                        aoVoltar = { nav.voltarDe(entrada) },
                        aoRegistar = { nav.abrir(RotasInstrutor.registar(alunoId)) },
                        aoMarcar = { nav.abrir(RotasInstrutor.marcar(alunoId = alunoId)) },
                    )
                }
                composable(
                    RotasInstrutor.REGISTAR,
                    arguments = listOf(
                        navArgument("alunoId") { type = NavType.StringType },
                        navArgument("marcacao") { type = NavType.StringType; defaultValue = "" },
                        navArgument("inicio") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("aulas") { type = NavType.IntType; defaultValue = 1 },
                    ),
                ) { entrada ->
                    val alunoId = entrada.arguments?.getString("alunoId").orEmpty()
                    RegistarAulaScreen(
                        item = estado.aluno(alunoId),
                        ocupados = estado.ocupados,
                        aoVoltar = { nav.voltarDe(entrada) },
                        aoGuardar = { nav.voltarDe(entrada) },
                        semLigacao = estado.copiaLocal != null,
                        aoMarcarProxima = { inicio -> instrutorVm.marcar(alunoId, inicio) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DefinicoesScreen(
    estado: InstrutorEstado,
    aoSair: () -> Unit,
    gerarFicha: (Context) -> File,
) {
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
            BotaoFicha(gerarFicha)
            CartaoNotificacoes(instrutor = true)

            // As aulas pendentes só se enviam com a sessão deste instrutor: por isso não deixa sair.
            if (estado.pendentes > 0) {
                Text(
                    "Há aulas por sincronizar. Liga a internet e espera que sejam enviadas antes de terminar a sessão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LaranjaTexto,
                )
            }
            OutlinedButton(
                shape = FormaBotao,
                onClick = aoSair,
                enabled = estado.pendentes == 0,
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text("Terminar sessão")
            }
        }
    }
}
