package pt.cadernetadigital.app.model

/**
 * Resumo de um aluno (documento `resumos/{alunoId}`). Não tem notas.
 * É o que a secretaria vê, em vez das aulas.
 */
data class ResumoAluno(
    val alunoId: String,
    val instrutorId: String,
    val aulas: Int,
    val ultimaAula: Long,
    val ultimaAulaId: String,
    val pronto: Boolean,
    val competenciasProntas: Int,
)

/**
 * Somas e contagens de notas por competência de um instrutor (documento `estatisticas/{instrutorId}`).
 * As chaves dos mapas são os IDs das competências em texto ("1" a "12"), como no Firestore.
 * Não identifica nenhum aluno.
 */
data class EstatisticasInstrutor(
    val instrutorId: String,
    val aulas: Int = 0,
    val soma: Map<String, Long> = emptyMap(),
    val contagem: Map<String, Long> = emptyMap(),
    val ultimaAulaId: String = "",
) {
    /** Média de uma competência, ou null se nunca foi avaliada. */
    fun media(competenciaId: Int): Double? {
        val n = contagem[competenciaId.toString()] ?: 0L
        if (n == 0L) return null
        return (soma[competenciaId.toString()] ?: 0L).toDouble() / n
    }
}

/**
 * Novo resumo depois de gravar [aula] (função pura).
 * @param anterior resumo que está no Firestore, ou null se for a primeira aula.
 * @param aulasDoAluno todas as aulas do aluno, incluindo [aula], para a regra "pronto para exame".
 * @param definicoes regras da escola.
 */
fun novoResumo(
    anterior: ResumoAluno?,
    aula: Aula,
    aulasDoAluno: List<Aula>,
    definicoes: DefinicoesEscola = DefinicoesEscola(),
): ResumoAluno {
    val prontidao = avaliarProntidao(aulasDoAluno, definicoes)
    return ResumoAluno(
        alunoId = aula.alunoId,
        instrutorId = aula.instrutorId,
        aulas = (anterior?.aulas ?: 0) + aula.numeroAulas,
        ultimaAula = maxOf(anterior?.ultimaAula ?: 0L, aula.data),
        ultimaAulaId = aula.id,
        pronto = prontidao.pronto,
        competenciasProntas = prontidao.competenciasProntas,
    )
}

/** Soma as notas de [aula] às estatísticas do instrutor (função pura). Notas fora de 1 a 5 não contam. */
fun somarEstatisticas(anterior: EstatisticasInstrutor?, aula: Aula): EstatisticasInstrutor {
    val base = anterior ?: EstatisticasInstrutor(instrutorId = aula.instrutorId)
    val soma = base.soma.toMutableMap()
    val contagem = base.contagem.toMutableMap()
    for ((competenciaId, nota) in aula.avaliacoes) {
        if (nota !in 1..5) continue
        val chave = competenciaId.toString()
        soma[chave] = (soma[chave] ?: 0L) + nota
        contagem[chave] = (contagem[chave] ?: 0L) + 1
    }
    return base.copy(
        aulas = base.aulas + aula.numeroAulas,
        soma = soma,
        contagem = contagem,
        ultimaAulaId = aula.id,
    )
}
