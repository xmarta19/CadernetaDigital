package pt.cadernetadigital.app.model

enum class ResultadoExame { APROVADO, REPROVADO }

/**
 * Um exame prático (documento `exames/{id}`). A secretaria marca-o no painel e regista o resultado.
 * Ocupa [blocos] horas seguidas na agenda do instrutor do aluno.
 */
data class Exame(
    val id: String,
    val alunoId: String,
    val instrutorId: String,
    val inicio: Long,
    val blocos: Int,
    val resultado: ResultadoExame? = null,
) {
    val fim: Long get() = inicio + blocos * HorarioEscola.DURACAO_BLOCO_MIN * 60_000L
}

/** Número da tentativa: quantos exames o aluno tem até este, incluído. */
fun tentativa(e: Exame, todos: List<Exame>): Int = todos.count { it.alunoId == e.alunoId && it.inicio <= e.inicio }
