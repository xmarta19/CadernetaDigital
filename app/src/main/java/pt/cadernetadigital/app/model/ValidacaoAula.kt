package pt.cadernetadigital.app.model

/** Durações possíveis de uma aula, em minutos. */
val DURACOES_AULA = listOf(45, 60, 90)

/**
 * Valida uma aula antes de a gravar (função pura, com testes).
 * Devolve a mensagem de erro, ou null se estiver tudo bem.
 */
fun validarAula(duracaoMin: Int?, avaliacoes: Map<Int, Int>): String? = when {
    duracaoMin == null -> "Escolhe a duração da aula."
    duracaoMin !in DURACOES_AULA -> "Duração inválida."
    avaliacoes.isEmpty() -> "Avalia pelo menos uma competência."
    avaliacoes.keys.any { Competencias.porId(it) == null } -> "Há uma competência que não existe."
    avaliacoes.values.any { it !in 1..5 } -> "As notas vão de 1 a 5."
    else -> null
}
