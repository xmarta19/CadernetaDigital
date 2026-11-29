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
