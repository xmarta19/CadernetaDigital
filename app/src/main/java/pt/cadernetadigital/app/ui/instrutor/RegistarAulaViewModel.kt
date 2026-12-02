package pt.cadernetadigital.app.ui.instrutor

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.RedeFracaException
import pt.cadernetadigital.app.data.SemRedeException
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.validarAula
import java.util.UUID

data class RegistoEstado(
    val duracaoMin: Int? = 60,
    /** competenciaId -> nota. Só as competências tocadas. */
    val notas: Map<Int, Int> = emptyMap(),
    val observacoes: String = "",
    val aGuardar: Boolean = false,
    val erro: String? = null,
    val guardada: Boolean = false,
)

/**
 * Registo de uma aula pelo instrutor.
 *
 * O ID da aula (UUID) é criado quando o ecrã abre e não muda. Se a gravação falhar e o instrutor
 * carregar outra vez em Guardar, é a mesma aula: nunca fica duplicada.
 */
class RegistarAulaViewModel(
    private val alunoId: String,
    /** Marcação de onde a aula veio (agenda), ou null se foi registada a partir da ficha. */
    private val marcacaoId: String?,
    inicioMarcado: Long?,
    private val container: AppContainer,
) : ViewModel() {

    private val aulaId = UUID.randomUUID().toString()

    // Vinda da agenda, a aula fica com a hora marcada. Senão, com a hora em que o ecrã abriu.
    private val inicioAula = inicioMarcado ?: System.currentTimeMillis()

    // Para medir o tempo de registo (meta: menos de 30 segundos).
    private val abertoEm = SystemClock.elapsedRealtime()

    // Começa com 60 minutos, ou com a primeira duração rápida da escola se 60 não for uma delas.
    private val _estado = MutableStateFlow(
        RegistoEstado(duracaoMin = container.definicoes.value.duracoes.let { if (60 in it) 60 else it.first() }),
    )
    val estado: StateFlow<RegistoEstado> = _estado.asStateFlow()

    val inicio: Long get() = inicioAula
    val modo: String get() = container.lessonRepository.modo

    fun escolherDuracao(min: Int) = _estado.update { it.copy(duracaoMin = min, erro = null) }

    /** Tocar na nota escolhida outra vez tira a avaliação dessa competência. */
    fun darNota(competenciaId: Int, nota: Int) = _estado.update {
        val novas = if (it.notas[competenciaId] == nota) it.notas - competenciaId else it.notas + (competenciaId to nota)
        it.copy(notas = novas, erro = null)
    }

    fun mudarObservacoes(texto: String) = _estado.update { it.copy(observacoes = texto.take(1000)) }

    fun guardar(aulasDoAluno: List<Aula>) {
        val atual = _estado.value
        if (atual.aGuardar || atual.guardada) return
        validarAula(atual.duracaoMin, atual.notas)?.let { erro ->
            _estado.update { it.copy(erro = erro) }
            return
        }
        if (inicioAula > System.currentTimeMillis() + MARGEM_RELOGIO_MS) {
            _estado.update { it.copy(erro = "Esta aula ainda não começou. Regista-a depois da hora marcada.") }
            return
        }
        val instrutor = container.utilizadorAtual() ?: return

        val aula = Aula(
            id = aulaId,
            alunoId = alunoId,
            instrutorId = instrutor.uid,
            data = inicioAula,
            duracaoMin = atual.duracaoMin!!,
            avaliacoes = atual.notas,
            observacoes = atual.observacoes.trim(),
            criadoEm = System.currentTimeMillis(),
            marcacaoId = marcacaoId,
        )

        _estado.update { it.copy(aGuardar = true, erro = null) }
        viewModelScope.launch {
            try {
                container.lessonRepository.guardar(aula, aulasDoAluno)
                val ms = SystemClock.elapsedRealtime() - abertoEm
                Log.i(TAG_TEMPO, "modo=$modo tempo=${ms}ms competencias=${aula.avaliacoes.size} aula=$aulaId")
                _estado.update { it.copy(aGuardar = false, guardada = true) }
            } catch (e: Exception) {
                Log.w(TAG, "Não guardou a aula $aulaId", e)
                _estado.update { it.copy(aGuardar = false, erro = mensagemDeErro(e)) }
            }
        }
    }

    private fun mensagemDeErro(e: Exception): String = when (e) {
        is SemRedeException -> "Sem internet. A aula não foi guardada."
        is RedeFracaException -> "A rede está fraca e o servidor não confirmou. Tenta outra vez (não fica duplicada)."
        is FirebaseFirestoreException ->
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "Sem permissão para guardar esta aula."
            else "Não foi possível guardar a aula. Tenta outra vez."
        else -> "Não foi possível guardar a aula. Tenta outra vez."
    }

    companion object {
        private const val TAG = "RegistarAula"
        const val TAG_TEMPO = "TempoRegisto"

        /** Folga para relógios de telemóvel um pouco adiantados (as regras do Firestore usam a mesma). */
        private const val MARGEM_RELOGIO_MS = 10 * 60 * 1000L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                val args = createSavedStateHandle()
                val alunoId = checkNotNull(args.get<String>("alunoId"))
                val marcacaoId = args.get<String>("marcacao")?.takeIf { it.isNotBlank() }
                val inicio = args.get<Long>("inicio")?.takeIf { it > 0 }
                RegistarAulaViewModel(alunoId, marcacaoId, inicio, app.container)
            }
        }
    }
}
