package pt.cadernetadigital.app.ui.instrutor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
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
    val erro: String? = null,
) {
    fun aluno(alunoId: String): AlunoComAulas? = alunos.firstOrNull { it.aluno.uid == alunoId }
}

/**
 * Dados partilhados pelos ecrãs do instrutor (lista de alunos e ficha do aluno).
 * Ouve os alunos e as aulas do instrutor em tempo real.
 */
class InstrutorViewModel(private val container: AppContainer) : ViewModel() {

    private val instrutor = container.utilizadorAtual()

    val estado: StateFlow<InstrutorEstado> = run {
        val uid = instrutor?.uid
        val alunos = if (uid != null) container.userRepository.alunosDoInstrutor(uid) else flowOf(emptyList())
        val aulas = if (uid != null) container.aulasFirestore.aulasDoInstrutor(uid) else flowOf(emptyList())

        combine(alunos, aulas) { listaAlunos, listaAulas ->
            val porAluno = listaAulas.groupBy { it.alunoId }
            InstrutorEstado(
                instrutor = instrutor,
                aCarregar = false,
                alunos = listaAlunos.map { aluno ->
                    val doAluno = porAluno[aluno.uid].orEmpty()
                    AlunoComAulas(aluno, doAluno, avaliarProntidao(doAluno))
                },
            )
        }
            .catch { e ->
                val mensagem = if (e is FirebaseFirestoreException &&
                    e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) "Sem permissão para ler os alunos. Confirma as regras do Firestore."
                else "Não foi possível carregar os alunos."
                emit(InstrutorEstado(instrutor = instrutor, aCarregar = false, erro = mensagem))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstrutorEstado(instrutor = instrutor))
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
