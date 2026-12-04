package pt.cadernetadigital.app.model

enum class EstadoMarcacao { PEDIDA, MARCADA, REALIZADA }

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
) {
    val id: String get() = idMarcacao(instrutorId, inicio)

    companion object {
        /**
         * O ID depende só do instrutor e da hora de início. Duas marcações para o mesmo bloco
         * têm o mesmo ID, e as regras do Firestore só deixam criar se o documento não existir.
         */
        fun idMarcacao(instrutorId: String, inicio: Long): String = "${instrutorId}_$inicio"
    }
}

/** Um bloco da agenda, em milissegundos. */
private const val BLOCO_MS = HorarioEscola.DURACAO_BLOCO_MIN * 60_000L

/**
 * Aulas seguidas: as marcações do mesmo aluno, instrutor, estado e exame em blocos encostados a [m],
 * por ordem (a própria [m] incluída). Uma marcação sozinha devolve só ela (função pura, com testes).
 */
fun grupoSeguido(m: Marcacao, todas: List<Marcacao>): List<Marcacao> {
    val porInicio = todas
        .filter { it.alunoId == m.alunoId && it.instrutorId == m.instrutorId && it.estado == m.estado && it.exameId == m.exameId }
        .associateBy { it.inicio }
    var primeiro = m.inicio
    while (porInicio.containsKey(primeiro - BLOCO_MS)) primeiro -= BLOCO_MS
    return generateSequence(primeiro) { it + BLOCO_MS }
        .takeWhile { porInicio.containsKey(it) }
        .map { porInicio.getValue(it) }
        .toList()
}

/** Inícios dos [quantas] blocos seguidos a partir de [inicio]. */
fun blocosSeguidos(inicio: Long, quantas: Int): List<Long> = (0 until quantas).map { inicio + it * BLOCO_MS }
