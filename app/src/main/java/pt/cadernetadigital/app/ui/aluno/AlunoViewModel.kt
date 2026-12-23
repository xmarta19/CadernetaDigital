package pt.cadernetadigital.app.ui.aluno

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.CopiaLocal
import pt.cadernetadigital.app.data.HorarioOcupadoException
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Aviso
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.HorarioEscola
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.ResultadoExame
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.TipoAviso
import pt.cadernetadigital.app.model.TipoExame
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao
import pt.cadernetadigital.app.model.blocosSeguidos
import pt.cadernetadigital.app.model.grupoSeguido
import pt.cadernetadigital.app.model.semPropostasCaducadas
import pt.cadernetadigital.app.ui.esperarMudanca
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

data class AlunoEstado(
    val aluno: Utilizador? = null,
    val aCarregar: Boolean = true,
    /** Aulas do aluno, da mais antiga para a mais recente. */
    val aulas: List<Aula> = emptyList(),
    val prontidao: Prontidao = avaliarProntidao(emptyList()),
    /** Marcações e pedidos do aluno. */
    val marcacoes: List<Marcacao> = emptyList(),
    /** Blocos ocupados na agenda do instrutor (sem saber de quem são). */
    val ocupados: Set<Long> = emptySet(),
    /** Exames do aluno (código e prático), do mais antigo para o mais recente. */
    val exames: List<Exame> = emptyList(),
    /** Teóricas de hoje em diante (qualquer aluno pode ir). */
    val proximasTeoricas: List<Teorica> = emptyList(),
    /** Teóricas a que o aluno foi. */
    val minhasTeoricas: List<Teorica> = emptyList(),
    /** Aulas que o instrutor ou a secretaria recusaram ou cancelaram, até o aluno dar Ok. */
    val avisos: List<Aviso> = emptyList(),
    /** Null com os dados em dia. */
    val copiaLocal: CopiaLocal? = null,
    val erro: String? = null,
    val mensagem: String? = null,
    /** Há uma ação na agenda em curso: os botões não aceitam toques. */
    val aGravar: Boolean = false,
) {
    /** Próxima aula marcada (já aceite), se houver. Os blocos de exame não contam. */
    val proximaAula: Marcacao?
        get() = marcacoes.firstOrNull {
            it.estado == EstadoMarcacao.MARCADA && it.exameId == null && it.inicio > System.currentTimeMillis()
        }

    /** Próximo exame (código ou prático) que ainda não acabou. */
    val exameMarcado: Exame?
        get() = exames.firstOrNull { it.resultado == null && it.fim > System.currentTimeMillis() }

    /** Exame prático em que o aluno foi aprovado, se já foi. */
    val aprovado: Exame?
        get() = exames.firstOrNull { it.tipo == TipoExame.PRATICO && it.resultado == ResultadoExame.APROVADO }

    /** Exames de código, do mais antigo para o mais recente. */
    val codigos: List<Exame> get() = exames.filter { it.tipo == TipoExame.CODIGO }

    /** Pedidos à espera de resposta. */
    val pedidos: List<Marcacao>
        get() = marcacoes.filter { it.estado == EstadoMarcacao.PEDIDA && it.inicio > System.currentTimeMillis() }

    /** Propostas do instrutor ou da secretaria por responder, agrupadas (aulas seguidas contam como uma). */
    val propostas: List<List<Marcacao>>
        get() {
            val vistos = mutableSetOf<String>()
            return marcacoes.filter { it.estado == EstadoMarcacao.PROPOSTA }.mapNotNull { m ->
                if (m.id in vistos) null else grupoSeguido(m, marcacoes).also { g -> vistos += g.map { it.id } }
            }
        }
}

/** Dados dos ecrãs do aluno: aulas, "pronto para exame", marcações e horários livres. */
class AlunoViewModel(private val container: AppContainer) : ViewModel() {

    private val aluno = container.utilizadorAtual()
    private val mensagem = MutableStateFlow<String?>(null)
    private val aGravar = MutableStateFlow(false)

    val estado: StateFlow<AlunoEstado> = run {
        val uid = aluno?.uid
        val instrutorId = aluno?.instrutorId
        val aulas = uid?.let { container.aulasFirestore.aulasDoAluno(it) } ?: flowOf(emptyList())
        // As marcações não impedem o resto do ecrã: se falharem, ficam vazias.
        // As propostas caducadas saem à hora do prazo: a hora fica livre.
        val marcacoes = (uid?.let { container.marcacoesFirestore.doAluno(it) } ?: flowOf(emptyList()))
            .semPropostasCaducadas()
            .catch { e -> Log.w("Aluno", "Marcações", e); emit(emptyList()) }
            .onStart { emit(emptyList()) }
        val ocupados = (instrutorId?.let { container.marcacoesFirestore.ocupadosDoInstrutor(it) } ?: flowOf(emptySet()))
            .catch { e -> Log.w("Aluno", "Ocupação", e); emit(emptySet()) }
            .onStart { emit(emptySet()) }
        val exames = (uid?.let { container.examesFirestore.doAluno(it) } ?: flowOf(emptyList()))
            .catch { e -> Log.w("Aluno", "Exames", e); emit(emptyList()) }
            .onStart { emit(emptyList()) }
        val hoje = LocalDate.now(HorarioEscola.ZONA).atStartOfDay(HorarioEscola.ZONA).toInstant().toEpochMilli()
        val proximas = (if (uid != null) container.teoricasFirestore.aPartirDe(hoje) else flowOf(emptyList()))
            .catch { e -> Log.w("Aluno", "Teóricas", e); emit(emptyList()) }
            .onStart { emit(emptyList()) }
        val minhas = (uid?.let { container.teoricasFirestore.doAluno(it) } ?: flowOf(emptyList()))
            .catch { e -> Log.w("Aluno", "Presenças", e); emit(emptyList()) }
            .onStart { emit(emptyList()) }
        val avisos = (uid?.let { container.marcacoesFirestore.avisosDoAluno(it) } ?: flowOf(emptyList()))
            .map { lista -> lista.filter { it.tipo != TipoAviso.PROPOSTA_RECUSADA && it.inicio > System.currentTimeMillis() } }
            .catch { e -> Log.w("Aluno", "Avisos", e); emit(emptyList()) }
            .onStart { emit(emptyList()) }
        val extras = combine(exames, proximas, minhas, avisos, ::ExtrasAluno)

        val principal = combine(aulas, container.definicoes, container.copiaLocal) { lista, definicoes, copia ->
            AlunoEstado(
                aluno, aCarregar = false, aulas = lista, prontidao = avaliarProntidao(lista, definicoes), copiaLocal = copia,
                erro = if (copia != null && copia.atualizadaEm == null) SEM_COPIA else null,
            )
        }
            .catch { e ->
                Log.w("Aluno", "Não foi possível ler as aulas", e)
                val texto = if (e is FirebaseFirestoreException &&
                    e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) "Sem permissão para ler as tuas aulas."
                else SEM_COPIA
                emit(AlunoEstado(aluno, aCarregar = false, erro = texto))
            }

        combine(principal, marcacoes, ocupados, extras, combine(mensagem, aGravar, ::Pair)) { base, m, o, (e, p, t, a), (texto, gravar) ->
            base.copy(marcacoes = m, ocupados = o, exames = e, proximasTeoricas = p, minhasTeoricas = t, avisos = a, mensagem = texto, aGravar = gravar)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlunoEstado(aluno))
    }

    init {
        if (aluno != null) container.ouvirDefinicoes()
    }

    fun limparMensagem() {
        mensagem.value = null
    }

    /** Pede uma aula (ou [quantas] aulas seguidas) ao seu instrutor. Fica PEDIDA até ser aceite. */
    fun pedir(inicio: Long, quantas: Int, depois: (Boolean) -> Unit) {
        val a = aluno ?: return
        val instrutorId = a.instrutorId ?: run {
            mensagem.value = "Ainda não tens instrutor. Fala com a escola."
            depois(false)
            return
        }
        acaoComRede("Pedido enviado. O instrutor ou a secretaria vão confirmar.", depois) {
            val agora = System.currentTimeMillis()
            container.marcacoesFirestore.criar(
                blocosSeguidos(inicio, quantas).map { i ->
                    Marcacao(a.uid, instrutorId, i, EstadoMarcacao.PEDIDA, criadaPor = a.uid, criadoEm = agora)
                },
            )
        }
    }

    fun cancelarPedido(m: Marcacao) =
        acaoComRede("Pedido cancelado", {}) {
            container.marcacoesFirestore.apagar(grupoSeguido(m, estado.value.marcacoes).map { it.id })
        }

    /** Aceita a proposta (e as aulas seguidas do mesmo grupo): passa a aula marcada. */
    fun aceitarProposta(m: Marcacao) =
        acaoComRede("Aula marcada", {}) {
            container.marcacoesFirestore.aceitarProposta(grupoSeguido(m, estado.value.marcacoes).map { it.id })
        }

    /** Recusa a proposta: a hora fica livre e o instrutor e a secretaria ficam com um aviso. */
    fun recusarProposta(m: Marcacao) =
        acaoComRede("Proposta recusada", {}) {
            val grupo = grupoSeguido(m, estado.value.marcacoes)
            val aviso = Aviso.deSaida(grupo, aluno?.uid.orEmpty(), System.currentTimeMillis(), peloAluno = true)
            container.marcacoesFirestore.apagar(grupo.map { it.id }, aviso)
        }

    /** Ok num aviso: sai do ecrã, com os repetidos da mesma aula. */
    fun fecharAviso(a: Aviso) =
        acaoComRede("", {}) {
            estado.value.avisos.filter { it.tipo == a.tipo && it.inicio == a.inicio }
                .forEach { container.marcacoesFirestore.apagarAviso(it.id) }
        }

    /** Uma ação de cada vez: um segundo toque com outra em curso não faz nada. */
    private fun acaoComRede(sucesso: String, depois: (Boolean) -> Unit, acao: suspend () -> Unit) {
        if (aGravar.value) {
            depois(false)
            return
        }
        if (!container.rede.temInternet()) {
            mensagem.value = "Sem internet. Tenta outra vez quando tiveres rede."
            depois(false)
            return
        }
        aGravar.value = true
        val antes = estado.value.run { marcacoes to avisos }
        viewModelScope.launch {
            try {
                val ok = try {
                    if (withTimeoutOrNull(10.seconds) { acao() } == null) {
                        // Pode ter chegado ao servidor sem a resposta ter voltado.
                        mensagem.value = "O servidor não respondeu. Vê na agenda se ficou feito."
                        depois(false)
                        return@launch
                    }
                    true
                } catch (e: Exception) {
                    Log.w("Aluno", "Ação falhou", e)
                    if (generateSequence<Throwable>(e) { it.cause }.any { it is HorarioOcupadoException }) {
                        mensagem.value = "Esse horário acabou de ficar ocupado. Escolhe outro."
                        depois(false)
                        return@launch
                    }
                    false
                }
                mensagem.value = if (ok) sucesso else "Não foi possível concluir. Tenta outra vez."
                depois(ok)
                if (ok) estado.map { it.marcacoes to it.avisos }.esperarMudanca(antes)
            } finally {
                aGravar.value = false
            }
        }
    }

    companion object {
        private const val SEM_COPIA = "Sem ligação. Liga a internet para veres as tuas aulas."

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                AlunoViewModel(app.container)
            }
        }
    }
}

private data class ExtrasAluno(
    val exames: List<Exame>,
    val proximas: List<Teorica>,
    val minhas: List<Teorica>,
    val avisos: List<Aviso>,
)
