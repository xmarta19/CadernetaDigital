package pt.cadernetadigital.app.ui.instrutor

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.cadernetadigital.app.AppContainer
import pt.cadernetadigital.app.CadernetaApp
import pt.cadernetadigital.app.data.local.avaliacoesParaTexto
import pt.cadernetadigital.app.data.local.textoParaAvaliacoes
import pt.cadernetadigital.app.model.Aula
import pt.cadernetadigital.app.model.aindaNaoComecou
import pt.cadernetadigital.app.model.validarAula
import java.util.UUID

data class RegistoEstado(
    /** Quantas aulas seguidas foram (1 a 3). A duração é este número vezes a duração de uma aula. */
    val numeroAulas: Int = 1,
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
 *
 * Se o Android fechar a app em segundo plano, o registo volta como estava, com o mesmo ID e a mesma hora.
 */
class RegistarAulaViewModel(
    private val alunoId: String,
    /** Marcação de onde a aula veio (agenda), ou null se foi registada a partir da ficha. */
    private val marcacaoId: String?,
    inicioMarcado: Long?,
    /** Aulas seguidas marcadas na agenda (1 se não veio da agenda). */
    aulasMarcadas: Int,
    private val container: AppContainer,
    handle: SavedStateHandle,
) : ViewModel() {

    private val guardado: Bundle? = handle[REGISTO]

    private val aulaId = guardado?.getString("aulaId") ?: UUID.randomUUID().toString()

    // Vinda da agenda, a aula fica com a hora marcada. Senão, com a hora em que o ecrã abriu.
    private val inicioAula = guardado?.getLong("inicio") ?: inicioMarcado ?: System.currentTimeMillis()

    // Para medir o tempo de registo (meta: menos de 30 segundos).
    private val abertoEm = SystemClock.elapsedRealtime()

    // Começa com as aulas marcadas na agenda, até ao máximo da escola.
    private val _estado = MutableStateFlow(
        if (guardado == null) RegistoEstado(numeroAulas = aulasMarcadas.coerceIn(1, container.definicoes.value.maxSeguidas))
        else RegistoEstado(
            numeroAulas = guardado.getInt("numeroAulas"),
            notas = textoParaAvaliacoes(guardado.getString("notas").orEmpty()),
            observacoes = guardado.getString("observacoes").orEmpty(),
            guardada = guardado.getBoolean("guardada"),
        ),
    )
    val estado: StateFlow<RegistoEstado> = _estado.asStateFlow()

    init {
        handle.setSavedStateProvider(REGISTO) {
            val e = _estado.value
            Bundle().apply {
                putString("aulaId", aulaId)
                putLong("inicio", inicioAula)
                putInt("numeroAulas", e.numeroAulas)
                putString("notas", avaliacoesParaTexto(e.notas))
                putString("observacoes", e.observacoes)
                putBoolean("guardada", e.guardada)
            }
        }
    }

    val inicio: Long get() = inicioAula

    fun escolherAulas(n: Int) = _estado.update { it.copy(numeroAulas = n, erro = null) }

    /** Tocar na nota escolhida outra vez tira a avaliação dessa competência. */
    fun darNota(competenciaId: Int, nota: Int) = _estado.update {
        val novas = if (it.notas[competenciaId] == nota) it.notas - competenciaId else it.notas + (competenciaId to nota)
        it.copy(notas = novas, erro = null)
    }

    fun mudarObservacoes(texto: String) = _estado.update { it.copy(observacoes = texto.take(1000)) }

    fun guardar() {
        val atual = _estado.value
        if (atual.aGuardar || atual.guardada) return
        val definicoes = container.definicoes.value
        validarAula(atual.numeroAulas, atual.notas, definicoes.maxSeguidas)?.let { erro ->
            _estado.update { it.copy(erro = erro) }
            return
        }
        if (aindaNaoComecou(inicioAula, System.currentTimeMillis())) {
            _estado.update { it.copy(erro = "Esta aula ainda não começou. Regista-a depois da hora marcada.") }
            return
        }
        val instrutor = container.utilizadorAtual() ?: return

        val aula = Aula(
            id = aulaId,
            alunoId = alunoId,
            instrutorId = instrutor.uid,
            data = inicioAula,
            duracaoMin = atual.numeroAulas * definicoes.duracaoAula,
            numeroAulas = atual.numeroAulas,
            avaliacoes = atual.notas,
            observacoes = atual.observacoes.trim(),
            criadoEm = System.currentTimeMillis(),
            marcacaoId = marcacaoId,
        )

        _estado.update { it.copy(aGuardar = true, erro = null) }
        viewModelScope.launch {
            try {
                container.registos.guardarAula(aula)
                val ms = SystemClock.elapsedRealtime() - abertoEm
                Log.i(TAG_TEMPO, "tempo=${ms}ms competencias=${aula.avaliacoes.size} aula=$aulaId")
                _estado.update { it.copy(aGuardar = false, guardada = true) }
            } catch (e: Exception) {
                Log.w(TAG, "Não guardou a aula $aulaId", e)
                _estado.update { it.copy(aGuardar = false, erro = "Não foi possível guardar a aula. Tenta outra vez.") }
            }
        }
    }

    companion object {
        private const val TAG = "RegistarAula"
        const val TAG_TEMPO = "TempoRegisto"

        private const val REGISTO = "registo"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CadernetaApp
                val args = createSavedStateHandle()
                val alunoId = checkNotNull(args.get<String>("alunoId"))
                val marcacaoId = args.get<String>("marcacao")?.takeIf { it.isNotBlank() }
                val inicio = args.get<Long>("inicio")?.takeIf { it > 0 }
                val aulas = args.get<Int>("aulas") ?: 1
                RegistarAulaViewModel(alunoId, marcacaoId, inicio, aulas, app.container, args)
            }
        }
    }
}
