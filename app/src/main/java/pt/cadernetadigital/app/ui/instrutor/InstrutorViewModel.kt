package pt.cadernetadigital.app.ui.instrutor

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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.HorarioOcupadoException
import pt.cadernetadigital.app.data.local.AlunoEntity
import pt.cadernetadigital.app.data.local.AulaEntity
import pt.cadernetadigital.app.data.local.MarcacaoEntity
import pt.cadernetadigital.app.data.sync.SyncWorker
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.DefinicoesEscola
import pt.cadernetadigital.app.model.EstadoMarcacao
import pt.cadernetadigital.app.model.Exame
import pt.cadernetadigital.app.model.NomeAluno
import pt.cadernetadigital.app.model.Marcacao
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.Teorica
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao
import pt.cadernetadigital.app.model.blocosSeguidos
import pt.cadernetadigital.app.model.grupoSeguido
import kotlin.time.Duration.Companion.seconds

/** Um aluno do instrutor com as suas aulas e o resultado da regra "pronto para exame". */
data class AlunoComAulas(
    val aluno: Utilizador,
    val aulas: List<Aula>,
    val prontidao: Prontidao,
)

data class InstrutorEstado(
    val instrutor: Utilizador? = null,
    val aCarregar: Boolean = true,
    val alunos: List<AlunoComAulas> = emptyList(),
    /** Marcações da agenda do instrutor (inclui pedidos dos alunos). */
    val marcacoes: List<Marcacao> = emptyList(),
    /** Exames práticos dos alunos acompanhados pelo instrutor. Só com rede. */
    val exames: List<Exame> = emptyList(),
    /** Aulas teóricas dadas pelo instrutor. Só com rede. */
    val teoricas: List<Teorica> = emptyList(),
    /** Todos os alunos da escola (só o nome), para as presenças nas teóricas. */
    val nomes: List<NomeAluno> = emptyList(),
    /** Aulas gravadas no telemóvel que ainda não chegaram ao Firestore. */
    val pendentes: Int = 0,
    /** Aviso quando não foi possível atualizar a partir do Firestore (mostra-se o que está no telemóvel). */
    val aviso: String? = null,
    /** Mensagem curta depois de uma ação na agenda (marcar, aceitar, cancelar). */
    val mensagem: String? = null,
    val modo: String = "B",
) {
    fun aluno(alunoId: String): AlunoComAulas? = alunos.firstOrNull { it.aluno.uid == alunoId }

    fun nomeDoAluno(alunoId: String): String = aluno(alunoId)?.aluno?.nome ?: "Aluno"

    /** Pedidos dos alunos ainda por responder, do mais próximo para o mais distante. */
    val pedidosPorResponder: List<Marcacao>
        get() = marcacoes.filter { it.estado == EstadoMarcacao.PEDIDA && it.inicio > System.currentTimeMillis() }

    /** Pedidos agrupados: aulas seguidas contam como um pedido. */
    val gruposDePedidos: List<List<Marcacao>>
        get() {
            val vistos = mutableSetOf<String>()
            return pedidosPorResponder.sortedBy { it.inicio }.mapNotNull { m ->
                if (m.id in vistos) null else grupoSeguido(m, marcacoes).also { g -> vistos += g.map { it.id } }
            }
        }

    /** Blocos ocupados na agenda (marcados, pedidos, já realizados ou teóricas). */
    val ocupados: Set<Long> get() = marcacoes.map { it.inicio }.toSet() + teoricas.flatMap { it.blocosOcupados }

    /** Teórica que ocupa o bloco que começa em [inicio], se houver. */
    fun teoricaNoBloco(inicio: Long): Teorica? = teoricas.firstOrNull { inicio in it.blocosOcupados }

    /**
     * Uma marcação conta como registada se já está REALIZADA ou se há uma aula (mesmo pendente) com ela.
     * Em aulas seguidas, o registo fica na primeira do grupo e vale para todas.
     */
    fun registada(m: Marcacao): Boolean {
        if (m.estado == EstadoMarcacao.REALIZADA) return true
        val grupo = grupoSeguido(m, marcacoes)
        val posicao = grupo.indexOfFirst { it.id == m.id }
        return alunos.any { a -> a.aulas.any { it.marcacaoId == grupo.first().id && posicao < it.numeroAulas } }
    }
}

private data class Dados(val alunos: List<AlunoEntity>, val aulas: List<AulaEntity>, val marcacoes: List<MarcacaoEntity>)

private data class Extras(
    val dados: Dados,
    val definicoes: DefinicoesEscola,
    val exames: List<Exame>,
    val teoricas: List<Teorica>,
    val nomes: List<NomeAluno>,
)

/**
 * Dados partilhados pelos ecrãs do instrutor.
 *
 * Os ecrãs leem sempre do Room (telemóvel), por isso abrem mesmo sem rede.
 * Enquanto a app está aberta, o Firestore é copiado para o Room em tempo real.
 */
class InstrutorViewModel(private val container: AppContainer) : ViewModel() {

    private val instrutor = container.utilizadorAtual()
    private val aviso = MutableStateFlow<String?>(null)
    private val mensagem = MutableStateFlow<String?>(null)
    private val exames = MutableStateFlow<List<Exame>>(emptyList())
    private val teoricas = MutableStateFlow<List<Teorica>>(emptyList())
    private val nomes = MutableStateFlow<List<NomeAluno>>(emptyList())

    val estado: StateFlow<InstrutorEstado> = run {
        val uid = instrutor?.uid
        val dados = if (uid == null) flowOf(Dados(emptyList(), emptyList(), emptyList())) else combine(
            container.alunoDao.observarDoInstrutor(uid),
            container.aulaDao.observarDoInstrutor(uid),
            container.marcacaoDao.observarDoInstrutor(uid),
            ::Dados,
        )

        val dadosEDefinicoes = combine(dados, container.definicoes, exames, teoricas, nomes) { d, def, e, t, n ->
            Extras(d, def, e, t, n)
        }
        combine(dadosEDefinicoes, container.aulaDao.contarPendentes(), aviso, mensagem, container.modoGravacao) {
                (d, definicoes, listaExames, listaTeoricas, listaNomes), pendentes, textoAviso, textoMensagem, modo ->
            val porAluno = d.aulas.map { it.paraModelo() }.groupBy { it.alunoId }
            InstrutorEstado(
                instrutor = instrutor,
                aCarregar = false,
                alunos = d.alunos.map { entidade ->
                    val doAluno = porAluno[entidade.uid].orEmpty()
                    AlunoComAulas(entidade.paraModelo(), doAluno, avaliarProntidao(doAluno, definicoes))
                },
                marcacoes = d.marcacoes.map { it.paraModelo() },
                exames = listaExames,
                teoricas = listaTeoricas,
                nomes = listaNomes,
                pendentes = pendentes,
                aviso = textoAviso,
                mensagem = textoMensagem,
                modo = modo,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstrutorEstado(instrutor = instrutor))
    }

    init {
        if (instrutor != null) {
            container.ouvirDefinicoes()
            espelhar(instrutor.uid)
            // Se ficaram aulas pendentes de uma sessão anterior, tenta enviá-las.
            SyncWorker.agendar(container.appContext)
        }
    }

    private fun espelhar(uid: String) {
        viewModelScope.launch {
            try {
                container.userRepository.alunosDoInstrutor(uid).collect { lista ->
                    container.alunoDao.substituirDoInstrutor(
                        uid,
                        lista.map { AlunoEntity(uid = it.uid, nome = it.nome, instrutorId = uid) },
                    )
                    aviso.value = null
                }
            } catch (e: Exception) {
                falhou(e)
            }
        }
        viewModelScope.launch {
            try {
                container.aulasFirestore.aulasDoInstrutor(uid).collect { lista ->
                    container.aulaDao.espelhar(uid, lista.map { AulaEntity.deModelo(it, AulaEntity.SINCRONIZADA) })
                }
            } catch (e: Exception) {
                falhou(e)
            }
        }
        viewModelScope.launch {
            try {
                container.marcacoesFirestore.doInstrutor(uid).collect { lista ->
                    container.marcacaoDao.substituirDoInstrutor(uid, lista.map(MarcacaoEntity::deModelo))
                }
            } catch (e: Exception) {
                falhou(e)
            }
        }
        viewModelScope.launch {
            try {
                // Os práticos que acompanha e os códigos de toda a escola. Se os códigos falharem, ficam os práticos.
                val daEscola = container.examesFirestore.codigos()
                    .onStart { emit(emptyList()) }
                    .catch { e -> Log.w("Instrutor", "Códigos", e); emit(emptyList()) }
                combine(container.examesFirestore.doInstrutor(uid), daEscola) { meus, codigos ->
                    (meus + codigos).distinctBy { it.id }.sortedBy { it.inicio }
                }.collect { exames.value = it }
            } catch (e: Exception) {
                Log.w("Instrutor", "Exames", e)
            }
        }
        viewModelScope.launch {
            try {
                container.teoricasFirestore.doInstrutor(uid).collect { teoricas.value = it }
            } catch (e: Exception) {
                Log.w("Instrutor", "Teóricas", e)
            }
        }
        viewModelScope.launch {
            try {
                container.teoricasFirestore.nomesDosAlunos().collect { nomes.value = it }
            } catch (e: Exception) {
                Log.w("Instrutor", "Nomes", e)
            }
        }
    }

    private fun falhou(e: Exception) {
        Log.w("Instrutor", "Não foi possível atualizar a partir do Firestore", e)
        aviso.value = if (e is FirebaseFirestoreException &&
            e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        ) "Sem permissão para ler os dados. Pede à escola para confirmar o teu acesso."
        else "Sem ligação ao servidor. A mostrar os dados guardados no telemóvel."
    }

    fun mudarModo(modo: String) = container.mudarModoGravacao(modo)

    fun limparMensagem() {
        mensagem.value = null
    }

    /** Marca uma aula (ou [quantas] aulas seguidas) na agenda do instrutor. As marcações precisam de rede. */
    fun marcar(alunoId: String, inicio: Long, quantas: Int = 1, depois: (Boolean) -> Unit = {}) {
        val uid = instrutor?.uid ?: return
        val agora = System.currentTimeMillis()
        acaoComRede(sucesso = if (quantas == 1) "Aula marcada" else "$quantas aulas seguidas marcadas", depois = depois) {
            container.marcacoesFirestore.criar(
                blocosSeguidos(inicio, quantas).map { i ->
                    Marcacao(alunoId, uid, i, EstadoMarcacao.MARCADA, criadaPor = uid, criadoEm = agora)
                },
            )
        }
    }

    /** Aceita o pedido e, se forem aulas seguidas, os pedidos dos blocos a seguir. */
    fun aceitar(m: Marcacao) = acaoComRede("Pedido aceite") {
        container.marcacoesFirestore.aceitar(grupoSeguido(m, estado.value.marcacoes).map { it.id })
    }

    /** Cancela (ou recusa) a marcação e, se forem aulas seguidas, as do mesmo grupo. */
    fun cancelar(m: Marcacao) = acaoComRede(
        if (m.estado == EstadoMarcacao.PEDIDA) "Pedido recusado" else "Marcação cancelada",
    ) { container.marcacoesFirestore.apagar(grupoSeguido(m, estado.value.marcacoes).map { it.id }) }

    /** Guarda as mudanças nas presenças e o sumário de uma teórica. [total] é só para a mensagem. */
    fun guardarTeorica(
        id: String,
        adicionar: List<String>,
        remover: List<String>,
        total: Int,
        sumario: String,
        depois: (Boolean) -> Unit,
    ) = acaoComRede(
        if (total == 1) "1 presença guardada" else "$total presenças guardadas",
        depois,
        semRede = "Sem internet. As presenças precisam de rede.",
    ) { container.teoricasFirestore.guardar(id, adicionar, remover, sumario) }

    private fun acaoComRede(
        sucesso: String,
        depois: (Boolean) -> Unit = {},
        semRede: String = "Sem internet. As marcações precisam de rede.",
        acao: suspend () -> Unit,
    ) {
        if (!container.rede.temInternet()) {
            mensagem.value = semRede
            depois(false)
            return
        }
        viewModelScope.launch {
            val ok = try {
                withTimeoutOrNull(10.seconds) { acao() } != null
            } catch (e: Exception) {
                Log.w("Agenda", "Ação falhou", e)
                if (generateSequence<Throwable>(e) { it.cause }.any { it is HorarioOcupadoException }) {
                    mensagem.value = "Esse horário já está ocupado. Escolhe outro."
                    depois(false)
                    return@launch
                }
                false
            }
            mensagem.value = if (ok) sucesso else "Não foi possível concluir. Tenta outra vez."
            depois(ok)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                InstrutorViewModel(app.container)
            }
        }
    }
}
