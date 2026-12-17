package pt.cadernetadigital.app.model

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest

/**
 * PEDIDA: o aluno pediu e o instrutor ou a secretaria aceitam.
 * PROPOSTA: o instrutor ou a secretaria propuseram e o aluno aceita, até [Marcacao.expiraEm].
 */
enum class EstadoMarcacao { PEDIDA, PROPOSTA, MARCADA, REALIZADA }

/** Horas que o aluno tem, por omissão, para aceitar uma proposta. */
const val PRAZO_PROPOSTA = 24

/**
 * Uma aula marcada na agenda de um instrutor (documento `marcacoes/{id}`).
 * Ocupa sempre um bloco de 1 hora do horário da escola.
 */
data class Marcacao(
    val alunoId: String,
    val instrutorId: String,
    val inicio: Long,
    val estado: EstadoMarcacao,
    val criadaPor: String,
    val criadoEm: Long,
    val duracaoMin: Int = HorarioEscola.DURACAO_BLOCO_MIN,
    val lessonId: String? = null,
    /** Bloco de um exame prático (`exames/{exameId}`). Não se regista nem se cancela na app. */
    val exameId: String? = null,
    /** Até quando o aluno pode aceitar uma proposta. Depois disso o bloco fica livre. */
    val expiraEm: Long? = null,
) {
    val id: String get() = idMarcacao(instrutorId, inicio)

    /** Proposta a que o aluno não respondeu a tempo: deixa de contar e o bloco fica livre. */
    fun caducou(agora: Long): Boolean = estado == EstadoMarcacao.PROPOSTA && (expiraEm ?: 0L) <= agora

    companion object {
        /**
         * O ID depende só do instrutor e da hora de início. Duas marcações para o mesmo bloco
         * têm o mesmo ID, e as regras do Firestore só deixam criar se o documento não existir.
         */
        fun idMarcacao(instrutorId: String, inicio: Long): String = "${instrutorId}_$inicio"

        /** Prazo de uma proposta feita [agora]: [prazoHoras] horas, mas nunca depois do início da aula. */
        fun expiraEm(agora: Long, inicio: Long, prazoHoras: Int): Long = minOf(inicio, agora + prazoHoras * 3_600_000L)
    }
}

/** Um bloco da agenda, em milissegundos. */
private const val BLOCO_MS = HorarioEscola.DURACAO_BLOCO_MIN * 60_000L

/** Um registo ou um aviso conta até 3 aulas (o limite das regras do Firestore). */
private const val MAX_GRUPO = 3

/**
 * Aulas seguidas: as marcações do mesmo aluno, instrutor, estado e exame em blocos encostados a [m],
 * por ordem (a própria [m] incluída). Uma marcação sozinha devolve só ela (função pura, com testes).
 * Duas propostas só ficam juntas se tiverem o mesmo prazo, ou seja, se foram feitas de uma vez.
 * Mais de 3 seguidas dividem-se em grupos de 3.
 */
fun grupoSeguido(m: Marcacao, todas: List<Marcacao>): List<Marcacao> {
    val porInicio = todas
        .filter { it.alunoId == m.alunoId && it.instrutorId == m.instrutorId && it.estado == m.estado && it.exameId == m.exameId && it.expiraEm == m.expiraEm }
        .associateBy { it.inicio }
    var primeiro = m.inicio
    while (porInicio.containsKey(primeiro - BLOCO_MS)) primeiro -= BLOCO_MS
    return generateSequence(primeiro) { it + BLOCO_MS }
        .takeWhile { porInicio.containsKey(it) }
        .map { porInicio.getValue(it) }
        .chunked(MAX_GRUPO)
        .first { g -> g.any { it.inicio == m.inicio } }
}

/** Inícios dos [quantas] blocos seguidos a partir de [inicio]. */
fun blocosSeguidos(inicio: Long, quantas: Int): List<Long> = (0 until quantas).map { inicio + it * BLOCO_MS }

/**
 * A lista sem os itens que já caducaram, emitida outra vez à hora a que caduca o próximo.
 * [expira] dá o prazo de cada item, ou null se não caduca.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<List<T>>.semCaducados(relogio: () -> Long = System::currentTimeMillis, expira: (T) -> Long?): Flow<List<T>> =
    transformLatest { lista ->
        var atual = lista
        while (true) {
            val agora = relogio()
            atual = atual.filter { expira(it)?.let { prazo -> prazo > agora } ?: true }
            emit(atual)
            val proximo = atual.mapNotNull(expira).minOrNull() ?: break
            delay((proximo - agora).milliseconds)
        }
    }

/** As marcações sem as propostas caducadas, sempre atualizadas. */
fun Flow<List<Marcacao>>.semPropostasCaducadas(relogio: () -> Long = System::currentTimeMillis): Flow<List<Marcacao>> =
    semCaducados(relogio) { m -> if (m.estado == EstadoMarcacao.PROPOSTA) m.expiraEm ?: 0L else null }
