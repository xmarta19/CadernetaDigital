package pt.cadernetadigital.app.model

/** Aulas teóricas para ir ao exame de código, se a escola não definir outro número. */
const val MIN_TEORICAS = 28

/**
 * Uma aula teórica (documento `teoricas/{instrutorId_inicio}`). A secretaria marca-a no painel com o tema;
 * o instrutor que a dá marca as presenças e escreve o sumário. Qualquer aluno pode ir.
 */
data class Teorica(
    val id: String,
    val instrutorId: String,
    val inicio: Long,
    val blocos: Int,
    val tema: String,
    val sumario: String = "",
    val presencas: List<String> = emptyList(),
) {
    val fim: Long get() = inicio + blocos * HorarioEscola.DURACAO_BLOCO_MIN * 60_000L

    /** Inícios dos blocos de 1 hora que a teórica ocupa. */
    val blocosOcupados: List<Long> get() = blocosSeguidos(inicio, blocos)
}

/** Quantas aulas valem estas teóricas: uma cada, ou uma por hora se a escola assim definir. */
fun contarTeoricas(teoricas: List<Teorica>, porHora: Boolean): Int = if (porHora) teoricas.sumOf { it.blocos } else teoricas.size

/** Um aluno da escola, só com o nome (documento `nomes/{uid}`), para as presenças. */
data class NomeAluno(val uid: String, val nome: String, val ativo: Boolean = true)
