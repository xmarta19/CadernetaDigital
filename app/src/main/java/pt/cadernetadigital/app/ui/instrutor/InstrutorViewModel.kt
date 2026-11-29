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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.local.AlunoEntity
import pt.cadernetadigital.app.data.local.AulaEntity
import pt.cadernetadigital.app.data.sync.SyncWorker
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.Prontidao
import pt.cadernetadigital.app.model.Utilizador
import pt.cadernetadigital.app.model.avaliarProntidao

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
    /** Aulas gravadas no telemóvel que ainda não chegaram ao Firestore. */
    val pendentes: Int = 0,
    /** Aviso quando não foi possível atualizar a partir do Firestore (mostra-se o que está no telemóvel). */
    val aviso: String? = null,
    val modo: String = "B",
) {
    fun aluno(alunoId: String): AlunoComAulas? = alunos.firstOrNull { it.aluno.uid == alunoId }
}

/**
 * Dados partilhados pelos ecrãs do instrutor.
 *
 * Os ecrãs leem sempre do Room (telemóvel), por isso abrem mesmo sem rede.
 * Enquanto a app está aberta, o Firestore é copiado para o Room em tempo real.
 */
class InstrutorViewModel(private val container: AppContainer) : ViewModel() {

    private val instrutor = container.utilizadorAtual()
    private val aviso = MutableStateFlow<String?>(null)

    val estado: StateFlow<InstrutorEstado> = run {
        val uid = instrutor?.uid
        val alunos = if (uid != null) container.alunoDao.observarDoInstrutor(uid) else flowOf(emptyList())
        val aulas = if (uid != null) container.aulaDao.observarDoInstrutor(uid) else flowOf(emptyList())

        combine(alunos, aulas, container.aulaDao.contarPendentes(), aviso, container.modoGravacao) {
                listaAlunos, listaAulas, pendentes, textoAviso, modo ->
            val porAluno = listaAulas.map { it.paraModelo() }.groupBy { it.alunoId }
            InstrutorEstado(
                instrutor = instrutor,
                aCarregar = false,
                alunos = listaAlunos.map { entidade ->
                    val doAluno = porAluno[entidade.uid].orEmpty()
                    AlunoComAulas(entidade.paraModelo(), doAluno, avaliarProntidao(doAluno))
                },
                pendentes = pendentes,
                aviso = textoAviso,
                modo = modo,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstrutorEstado(instrutor = instrutor))
    }

    init {
        if (instrutor != null) {
            espelharAlunos(instrutor.uid)
            espelharAulas(instrutor.uid)
            // Se ficaram aulas pendentes de uma sessão anterior, tenta enviá-las.
            SyncWorker.agendar(container.appContext)
        }
    }

    private fun espelharAlunos(uid: String) = viewModelScope.launch {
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

    private fun espelharAulas(uid: String) = viewModelScope.launch {
        try {
            container.aulasFirestore.aulasDoInstrutor(uid).collect { lista ->
                container.aulaDao.espelhar(uid, lista.map { AulaEntity.deModelo(it, AulaEntity.SINCRONIZADA) })
            }
        } catch (e: Exception) {
            falhou(e)
        }
    }

    private fun falhou(e: Exception) {
        Log.w("Instrutor", "Não foi possível atualizar a partir do Firestore", e)
        aviso.value = if (e is FirebaseFirestoreException &&
            e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        ) "Sem permissão para ler os alunos. Confirma as regras do Firestore."
        else "Sem ligação ao servidor. A mostrar os dados guardados no telemóvel."
    }

    fun mudarModo(modo: String) = container.mudarModoGravacao(modo)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                InstrutorViewModel(app.container)
            }
        }
    }
}
