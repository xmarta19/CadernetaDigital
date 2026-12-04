package pt.cadernetadigital.app.model

enum class ResultadoExame { APROVADO, REPROVADO }

enum class TipoExame { CODIGO, PRATICO }

/**
 * Um exame (documento `exames/{id}`). A secretaria marca-o no painel e regista o resultado.
 * O prático ocupa [blocos] horas seguidas na agenda do instrutor do aluno. O código não ocupa ninguém.
 */
data class Exame(
    val id: String,
    val alunoId: String,
    /** Instrutor que acompanha o prático. Null no código. */
    val instrutorId: String?,
    val inicio: Long,
    val blocos: Int,
    val resultado: ResultadoExame? = null,
    val tipo: TipoExame = TipoExame.PRATICO,
    /** Respostas erradas no código. */
    val erradas: Int? = null,
) {
    val fim: Long get() = inicio + blocos * HorarioEscola.DURACAO_BLOCO_MIN * 60_000L
}

/** Número da tentativa: quantos exames do mesmo tipo o aluno tem até este, incluído. */
fun tentativa(e: Exame, todos: List<Exame>): Int =
    todos.count { it.alunoId == e.alunoId && it.tipo == e.tipo && it.inicio <= e.inicio }
