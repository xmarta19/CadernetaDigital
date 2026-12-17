package pt.cadernetadigital.app.ui.aluno

import android.content.Context
import android.widget.Toast
import pt.cadernetadigital.app.ui.ficha.BotaoFicha
import pt.cadernetadigital.app.ui.ficha.FichaPdf
import pt.cadernetadigital.app.ui.ficha.conteudoFichaAluno
import pt.cadernetadigital.app.model.contarTeoricas
import java.io.File
import pt.cadernetadigital.app.ui.theme.FormaBotao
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import pt.cadernetadigital.app.ui.componentes.LocalDefinicoes
import pt.cadernetadigital.app.ui.componentes.EcraComSeparadores
import pt.cadernetadigital.app.ui.navigation.abrir
import pt.cadernetadigital.app.ui.navigation.voltarDe
import pt.cadernetadigital.app.ui.componentes.Separador
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

private object RotasAluno {
    /** Os três separadores (Início, Agenda, Progresso), lado a lado. */
    const val PRINCIPAL = "principal"
    const val PERFIL = "perfil"
    const val PEDIR = "pedir"
    const val COMPETENCIA = "competencia/{id}"

    fun competencia(id: Int) = "competencia/$id"
}

private val SEPARADORES = listOf(
    Separador("Início", R.drawable.ic_inicio),
    Separador("Agenda", R.drawable.ic_agenda),
    Separador("Progresso", R.drawable.ic_progresso),
)

/** Parte da app do aluno: barra de separadores em baixo e os seus ecrãs. */
@Composable
fun AlunoApp(aoSair: () -> Unit) {
    val nav = rememberNavController()
    val vm: AlunoViewModel = viewModel(factory = AlunoViewModel.Factory)
    val estado by vm.estado.collectAsStateWithLifecycle()
    // Fica aqui (fora do NavHost) para o separador aberto se manter ao ir a outro ecrã e voltar.
    val paginas = rememberPagerState { SEPARADORES.size }
    val escopo = rememberCoroutineScope()
    val contexto = LocalContext.current

    // Mensagens curtas depois de pedir ou cancelar uma aula.
    LaunchedEffect(estado.mensagem) {
        estado.mensagem?.let {
            if (it.isNotEmpty()) Toast.makeText(contexto, it, Toast.LENGTH_LONG).show()
            vm.limparMensagem()
        }
    }

    LigarNotificacoes(estado.marcacoes, estado.avisos, estado.exames) {
        nav.popBackStack(RotasAluno.PRINCIPAL, inclusive = false)
        escopo.launch { paginas.scrollToPage(0) }
    }

    Scaffold(contentWindowInsets = WindowInsets(0)) { padding ->
        val definicoes = LocalDefinicoes.current
        Column(Modifier.padding(padding)) {
            LinhaSemLigacao(estado.copiaLocal)
            NavHost(nav, startDestination = RotasAluno.PRINCIPAL, modifier = Modifier.weight(1f)) {
                composable(RotasAluno.PRINCIPAL) {
                    EcraComSeparadores(SEPARADORES, paginas) { indice ->
                        when (indice) {
                            0 -> AlunoInicioScreen(
                                estado,
                                aoAbrirProgresso = { escopo.launch { paginas.animateScrollToPage(2) } },
                                aoAbrirPerfil = { nav.abrir(RotasAluno.PERFIL) },
                                aoAbrirAgenda = { escopo.launch { paginas.animateScrollToPage(1) } },
                                aoAceitarProposta = vm::aceitarProposta,
                                aoRecusarProposta = vm::recusarProposta,
                                aoPedir = { nav.abrir(RotasAluno.PEDIR) },
                                aoFecharAviso = vm::fecharAviso,
                            )
                            1 -> AlunoAgendaScreen(
                                estado,
                                aoPedir = { nav.abrir(RotasAluno.PEDIR) },
                                aoCancelarPedido = vm::cancelarPedido,
                                aoAceitarProposta = vm::aceitarProposta,
                                aoRecusarProposta = vm::recusarProposta,
                            )
                            else -> AlunoProgressoScreen(estado, aoAbrirCompetencia = { nav.abrir(RotasAluno.competencia(it)) })
                        }
                    }
                }
                composable(RotasAluno.PEDIR) { entrada ->
                    PedirAulaScreen(estado, aoPedir = vm::pedir, aoVoltar = { nav.voltarDe(entrada) })
                }
                composable(
                    RotasAluno.COMPETENCIA,
                    arguments = listOf(navArgument("id") { type = NavType.IntType }),
                ) { entrada ->
                    AlunoCompetenciaScreen(
                        estado,
                        competenciaId = entrada.arguments?.getInt("id") ?: 0,
                        aoVoltar = { nav.voltarDe(entrada) },
                    )
                }
                composable(RotasAluno.PERFIL) { entrada ->
                    PerfilScreen(
                        estado.aluno?.nome.orEmpty(),
                        aoVoltar = { nav.voltarDe(entrada) },
                        aoSair = aoSair,
                        gerarFicha = { ctx ->
                            val aluno = checkNotNull(estado.aluno) { "Sem aluno" }
                            check(estado.erro == null) { "Sem dados" }
                            val blocos = conteudoFichaAluno(
                                aluno, definicoes.nome, estado.aulas, estado.prontidao, System.currentTimeMillis(), estado.exames,
                                contarTeoricas(estado.minhasTeoricas, definicoes.teoricasPorHora), definicoes.minTeoricas,
                                dadosDe = estado.copiaLocal?.atualizadaEm,
                            )
                            FichaPdf.gerar(ctx, blocos, "ficha-aluno.pdf")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PerfilScreen(nome: String, aoVoltar: () -> Unit, aoSair: () -> Unit, gerarFicha: (Context) -> File) {
    Column(Modifier.fillMaxSize()) {
        BarraTopo("Perfil", aoVoltar = aoVoltar)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
            BotaoFicha(gerarFicha)
            CartaoNotificacoes(instrutor = false)
            OutlinedButton(shape = FormaBotao, onClick = aoSair, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Terminar sessão")
            }
        }
    }
}
